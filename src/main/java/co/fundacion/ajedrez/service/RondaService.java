package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.Ronda;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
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
     * <ol>
     *   <li>quita a los inscritos ausentes y renumera a los presentes por Elo;</li>
     *   <li>genera TODAS las rondas con las tablas de Berger;</li>
     *   <li>las guarda y pasa el torneo a EN_CURSO (todo en una transacción).</li>
     * </ol>
     */
    public void iniciar(long torneoId) {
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

        // 1) Fuera los ausentes y renumerar: los presentes quedan con números 1..n
        for (Inscrito ausente : ausentes(torneoId)) {
            inscripciones.quitar(torneoId, ausente.jugadorId());
        }
        inscripcionService.renumerar(torneoId);
        List<Inscrito> jugadores = inscripciones.listar(torneoId); // ya ordenados por número de salida

        // 2) Tablas de Berger con números de salida → 3) convertir números en ids reales
        boolean doble = t.sistema() == SistemaJuego.DOBLE_ROUND_ROBIN;
        List<RondaNueva> nuevas = new ArrayList<>();
        for (RondaGenerada rg : TablasBerger.generar(jugadores.size(), doble)) {
            List<PartidaNueva> partidas = new ArrayList<>();
            for (Emparejamiento e : rg.mesas()) {
                long blancas = jugadores.get(e.blancas() - 1).jugadorId();
                Long negras = e.esBye() ? null : jugadores.get(e.negras() - 1).jugadorId();
                Resultado resultado = e.esBye() ? Resultado.BYE : null; // el bye ya tiene resultado
                partidas.add(new PartidaNueva(e.mesa(), blancas, negras, resultado));
            }
            nuevas.add(new RondaNueva(rg.numero(), partidas));
        }
        rondas.guardarInicio(torneoId, nuevas);
    }

    public List<Ronda> listarRondas(long torneoId) {
        return rondas.listarRondas(torneoId);
    }

    public List<Partida> listarPartidas(long torneoId) {
        return rondas.listarPartidas(torneoId);
    }
}