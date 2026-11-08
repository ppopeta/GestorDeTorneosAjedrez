package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.Ronda;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.domain.pairing.Emparejamiento;
import co.fundacion.ajedrez.domain.pairing.RondaGenerada;
import co.fundacion.ajedrez.domain.pairing.TablasBerger;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.repository.RondaRepository.PartidaNueva;
import co.fundacion.ajedrez.repository.RondaRepository.RondaNueva;
import co.fundacion.ajedrez.repository.TorneoRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Iniciar el torneo (generar rondas) y consultar rondas y partidas. */
public class RondaService {

    public static final int MINIMO_JUGADORES = 2;

    private final TorneoRepository torneos;
    private final InscripcionRepository inscripciones;
    private final InscripcionService inscripcionService;
    private final RondaRepository rondas;

    public RondaService(TorneoRepository torneos, InscripcionRepository inscripciones,
                        InscripcionService inscripcionService, RondaRepository rondas) {
        this.torneos = torneos;
        this.inscripciones = inscripciones;
        this.inscripcionService = inscripcionService;
        this.rondas = rondas;
    }

    /** Inscritos que NO marcaron asistencia: al iniciar se sacarán del torneo. */
    public List<Inscrito> ausentes(long torneoId) {
        return inscripciones.listar(torneoId).stream().filter(i -> !i.presente()).toList();
    }

    /**
     * Inicia un torneo round robin:
     *   1. quita a los inscritos ausentes y renumera a los presentes por Elo;
     *   2. genera TODAS las rondas con las tablas de Berger;
     *   3. las guarda y pasa el torneo a EN_CURSO (todo en una transacción).
     */
    public void iniciar(long torneoId) {
        iniciar(torneoId, false, new Random());
    }

    /** @param sortear true = números de salida por sorteo; false = por Elo (de mayor a menor) */
    public void iniciar(long torneoId, boolean sortear) {
        iniciar(torneoId, sortear, new Random());
    }

    /** Versión con el {@link Random} explícito, para poder probar el sorteo con una semilla fija. */
    void iniciar(long torneoId, boolean sortear, Random azar) {
        Torneo t = torneos.buscarPorId(torneoId)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
        if (t.estado() != EstadoTorneo.BORRADOR) {
            throw new ValidacionException(List.of("El torneo ya fue iniciado."));
        }
        if (!t.sistema().esRoundRobin()) {
            throw new ValidacionException(List.of("Por ahora solo se pueden iniciar torneos round robin; "
                    + "el sistema suizo llega en el sprint 3."));
        }
        long presentes = inscripciones.listar(torneoId).stream().filter(Inscrito::presente).count();
        if (presentes < MINIMO_JUGADORES) {
            throw new ValidacionException(List.of("Se necesitan al menos " + MINIMO_JUGADORES
                    + " jugadores presentes para iniciar (hay " + presentes + ")."));
        }

        // 1) Fuera los ausentes, foto del Elo de HOY y números 1..n (por Elo o por sorteo)
        for (Inscrito ausente : ausentes(torneoId)) {
            inscripciones.quitar(torneoId, ausente.jugadorId());
        }
        inscripcionService.actualizarElos(torneoId);
        if (sortear) {
            inscripcionService.sortearNumeros(torneoId, azar);
        } else {
            inscripcionService.renumerar(torneoId);
        }
        List<Inscrito> jugadores = inscripciones.listar(torneoId); // ya ordenados por número de salida

        // 2) Tablas de Berger (una vuelta) con números de salida → 3) convertir números en ids reales.
        //    En el doble round robin cada mesa juega ida y vuelta en la misma ronda: 2 partidas,
        //    la segunda con los colores invertidos. El bye vale por las dos.
        int partidasPorMesa = t.sistema().partidasPorRonda();
        List<RondaNueva> nuevas = new ArrayList<>();
        for (RondaGenerada rg : TablasBerger.generar(jugadores.size(), false)) {
            List<PartidaNueva> partidas = new ArrayList<>();
            for (Emparejamiento e : rg.mesas()) {
                long blancas = jugadores.get(e.blancas() - 1).jugadorId();
                Long negras = e.esBye() ? null : jugadores.get(e.negras() - 1).jugadorId();
                for (int juego = 1; juego <= partidasPorMesa; juego++) {
                    if (e.esBye()) {
                        partidas.add(new PartidaNueva(e.mesa(), juego, blancas, null, Resultado.BYE));
                    } else if (juego == 1) {
                        partidas.add(new PartidaNueva(e.mesa(), 1, blancas, negras, null));
                    } else {
                        partidas.add(new PartidaNueva(e.mesa(), 2, negras, blancas, null)); // la vuelta
                    }
                }
            }
            nuevas.add(new RondaNueva(rg.numero(), partidas));
        }
        rondas.guardarInicio(torneoId, nuevas);
    }
    // ------------------------------------------------------------- resultados

    /**
     * Registra el resultado de una partida (o lo borra si {@code resultado} es null).
     * Solo en torneos en curso y en rondas que no estén cerradas.
     */
    public void registrarResultado(long torneoId, long partidaId, Resultado resultado) {
        torneoEnCurso(torneoId);
        Partida p = rondas.listarPartidas(torneoId).stream()
                .filter(x -> x.id() == partidaId).findFirst()
                .orElseThrow(() -> new ValidacionException(List.of("La partida no pertenece a este torneo.")));
        if (p.esBye()) {
            throw new ValidacionException(List.of("Un descanso (bye) no lleva resultado."));
        }
        if (resultado == Resultado.BYE) {
            throw new ValidacionException(List.of("«Bye» no es un resultado válido para una partida con rival."));
        }
        Ronda ronda = ronda(torneoId, p.numeroRonda());
        if (ronda.cerrada()) {
            throw new ValidacionException(List.of("La ronda " + ronda.numero() + " ya está cerrada."));
        }
        rondas.actualizarResultado(partidaId, resultado);
    }

    /**
     * Cierra una ronda: exige que todas sus partidas tengan resultado y que las anteriores estén cerradas.
     * Si es la última ronda, el torneo pasa a FINALIZADO.
     *
     * @return true si con esto el torneo terminó
     */
    public boolean cerrarRonda(long torneoId, int numero) {
        torneoEnCurso(torneoId);
        List<Ronda> lista = rondas.listarRondas(torneoId);
        Ronda ronda = ronda(torneoId, numero);
        if (ronda.cerrada()) {
            throw new ValidacionException(List.of("La ronda " + numero + " ya está cerrada."));
        }
        boolean anterioresCerradas = lista.stream().filter(r -> r.numero() < numero).allMatch(Ronda::cerrada);
        if (!anterioresCerradas) {
            throw new ValidacionException(List.of("Primero hay que cerrar las rondas anteriores."));
        }
        long pendientes = rondas.listarPartidas(torneoId).stream()
                .filter(p -> p.numeroRonda() == numero && p.pendiente()).count();
        if (pendientes > 0) {
            throw new ValidacionException(List.of("Faltan " + pendientes + " resultados en la ronda " + numero + "."));
        }
        rondas.cambiarEstadoRonda(ronda.id(), "CERRADA");

        boolean eraLaUltima = lista.stream().allMatch(r -> r.numero() <= numero);
        if (eraLaUltima) {
            torneos.cambiarEstado(torneoId, EstadoTorneo.FINALIZADO);
        }
        return eraLaUltima;
    }

    private Torneo torneoEnCurso(long torneoId) {
        Torneo t = torneos.buscarPorId(torneoId)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
        if (t.estado() != EstadoTorneo.EN_CURSO) {
            throw new ValidacionException(List.of("El torneo no está en curso (estado: " + t.estado() + ")."));
        }
        return t;
    }

    private Ronda ronda(long torneoId, int numero) {
        return rondas.listarRondas(torneoId).stream().filter(r -> r.numero() == numero).findFirst()
                .orElseThrow(() -> new ValidacionException(List.of("No existe la ronda " + numero + ".")));
    }

    // ------------------------------------------------------------- consultas

    public List<Ronda> listarRondas(long torneoId) {
        return rondas.listarRondas(torneoId);
    }

    public List<Partida> listarPartidas(long torneoId) {
        return rondas.listarPartidas(torneoId);
    }
}