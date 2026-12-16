package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.elo.AjusteElo;
import co.fundacion.ajedrez.domain.elo.CambioElo;
import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.elo.EloTorneo;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.repository.EloRepository;
import co.fundacion.ajedrez.repository.EloRepository.RegistroElo;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.repository.TorneoRepository;
import co.fundacion.ajedrez.domain.model.Categoria;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.Rating;
import co.fundacion.ajedrez.domain.model.Sexo;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Cálculo y aplicación del Elo de los torneos, e historial de cada jugador. */
public class EloService {

    private final TorneoRepository torneos;
    private final InscripcionRepository inscripciones;
    private final RondaRepository rondas;
    private final JugadorRepository jugadores;
    private final EloRepository elo;
    private final Supplier<EloConfig> config;

    /** Con reglas fijas (lo usan los tests). */
    public EloService(TorneoRepository torneos, InscripcionRepository inscripciones, RondaRepository rondas,
                      JugadorRepository jugadores, EloRepository elo, EloConfig config) {
        this(torneos, inscripciones, rondas, jugadores, elo, () -> config);
    }

    /** Con reglas que se leen de Configuración cada vez que se calcula. */
    public EloService(TorneoRepository torneos, InscripcionRepository inscripciones, RondaRepository rondas,
                      JugadorRepository jugadores, EloRepository elo, Supplier<EloConfig> config) {
        this.torneos = torneos;
        this.inscripciones = inscripciones;
        this.rondas = rondas;
        this.jugadores = jugadores;
        this.elo = elo;
        this.config = config;
    }

    /**
     * Cómo quedaría el Elo de cada jugador con los resultados que hay hasta ahora.
     * No guarda nada: sirve para mostrarlo antes de aplicar.
     */
    public List<CambioElo> vistaPrevia(long torneoId) {
        Torneo t = torneo(torneoId);
        if (t.estado() == EstadoTorneo.BORRADOR) {
            throw new ValidacionException(List.of("El torneo aún no ha empezado."));
        }
        Map<Long, Integer> eloAlInicio = new LinkedHashMap<>();
        for (Inscrito i : inscripciones.listar(torneoId)) { // por número de salida
            eloAlInicio.put(i.jugadorId(), i.eloAlInscribir());
        }
        return EloTorneo.calcular(eloAlInicio, rondas.listarPartidas(torneoId), config.get());
    }

    /**
     * Aplica el Elo de un torneo terminado: actualiza el Elo de cada jugador y guarda su historial.
     * Solo una vez, y solo si el torneo es valedero para Elo.
     *
     * <p>El cambio (por ejemplo +26) se suma al Elo que el jugador tiene HOY, no al que tenía al
     * empezar: así no se pierde lo que haya ganado en otro torneo aplicado mientras tanto.
     *
     * @return los cambios aplicados (solo de quienes jugaron al menos una partida)
     */
    public List<CambioElo> aplicar(long torneoId) {
        Torneo t = torneo(torneoId);
        if (t.estado() == EstadoTorneo.ELO_APLICADO) {
            throw new ValidacionException(List.of("El Elo de este torneo ya se aplicó."));
        }
        if (t.estado() != EstadoTorneo.FINALIZADO) {
            throw new ValidacionException(List.of("Primero hay que terminar el torneo (cerrar todas sus rondas)."));
        }
        if (!t.valederoElo()) {
            throw new ValidacionException(List.of("Este torneo no es valedero para Elo."));
        }
        List<CambioElo> aplicados = new ArrayList<>();
        for (CambioElo c : vistaPrevia(torneoId)) {
            if (c.partidas() == 0) {
                continue; // solo byes o incomparecencias: su Elo no cambia
            }
            Integer hoy = jugadores.buscarPorId(c.jugadorId()).map(j -> j.elo(t.modalidad())).orElse(null);
            int actual = hoy == null ? c.eloAntes() : hoy;
            int nuevo = Math.max(config.get().piso(), actual + c.variacion());
            aplicados.add(new CambioElo(c.jugadorId(), actual, c.k(), c.partidas(), c.puntos(), c.esperado(), nuevo));
        }
        elo.aplicar(torneoId, t.modalidad(), t.fechaFin() != null ? t.fechaFin() : t.fechaInicio(), aplicados);
        return aplicados;
    }

    /**
     * Corrige un resultado de un torneo con el Elo ya aplicado: cambia la partida y ajusta SOLO la
     * diferencia en el Elo de los dos jugadores (lo que habría cambiado su Elo con el resultado bueno
     * menos lo que cambió con el malo). El resto de jugadores no se toca, como acordó la fundación.
     *
     * <p>Se calcula con las reglas de Elo de hoy: si se cambiaron en Configuración después de aplicar,
     * la diferencia sale con las nuevas.
     *
     * @param p la partida ya revisada con {@link RondaService#validarCorreccion}
     * @return los ajustes hechos (jugadores cuyo Elo o partidas cambiaron)
     */
    public List<AjusteElo> corregirResultado(long torneoId, Partida p, Resultado nuevo) {
        Torneo t = torneo(torneoId);
        if (t.estado() != EstadoTorneo.ELO_APLICADO) {
            throw new ValidacionException(List.of("El Elo de este torneo todavía no se ha aplicado."));
        }
        List<CambioElo> antes = vistaPrevia(torneoId);
        Map<Long, Integer> eloAlInicio = new LinkedHashMap<>();
        for (Inscrito i : inscripciones.listar(torneoId)) {
            eloAlInicio.put(i.jugadorId(), i.eloAlInscribir());
        }
        List<Partida> corregidas = rondas.listarPartidas(torneoId).stream()
                .map(x -> x.id() == p.id()
                        ? new Partida(x.id(), x.rondaId(), x.numeroRonda(), x.mesa(), x.juego(), x.blancasId(),
                                x.negrasId(), nuevo)
                        : x)
                .toList();
        List<CambioElo> despues = EloTorneo.calcular(eloAlInicio, corregidas, config.get());

        List<AjusteElo> ajustes = new ArrayList<>();
        if (t.valederoElo()) {
            for (CambioElo d : despues) {
                if (d.jugadorId() != p.blancasId() && d.jugadorId() != p.negrasId()) {
                    continue;
                }
                CambioElo a = antes.stream().filter(x -> x.jugadorId() == d.jugadorId()).findFirst().orElseThrow();
                int diferencia = d.variacion() - a.variacion();
                if (diferencia != 0 || d.partidas() != a.partidas() || d.puntos() != a.puntos()) {
                    ajustes.add(new AjusteElo(d.jugadorId(), diferencia, d.partidas() - a.partidas(), d));
                }
            }
        }
        elo.corregir(p.id(), nuevo, torneoId, t.modalidad(), t.fechaFin() != null ? t.fechaFin() : t.fechaInicio(),
                config.get().piso(), ajustes);
        return ajustes;
    }

    /**
     * Ranking de la fundación en una modalidad: jugadores activos con Elo, de mayor a menor.
     * A igualdad de Elo comparten posición y se ordenan por apellidos.
     *
     * @param categoria       null = todas
     * @param sexo            null = todos
     * @param soloConPartidas true = solo quienes ya jugaron partidas valederas en la fundación
     *                        (así no aparece una lista larga de jugadores con el 1600 inicial)
     */
    public List<FilaRanking> ranking(Modalidad modalidad, Categoria categoria, Sexo sexo, boolean soloConPartidas) {
        List<JugadorConRatings> lista = jugadores.listar(true).stream() // ya viene por apellidos
                .filter(j -> j.rating(modalidad).tieneRating())
                .filter(j -> !soloConPartidas || j.rating(modalidad).partidasJugadas() > 0)
                .filter(j -> categoria == null || j.jugador().categoria() == categoria)
                .filter(j -> sexo == null || j.jugador().sexo() == sexo)
                .sorted(Comparator.comparing((JugadorConRatings j) -> j.elo(modalidad)).reversed())
                .toList();

        List<FilaRanking> filas = new ArrayList<>();
        for (int i = 0; i < lista.size(); i++) {
            JugadorConRatings j = lista.get(i);
            Rating r = j.rating(modalidad);
            boolean empataConElAnterior = i > 0 && filas.get(i - 1).elo() == r.elo();
            int posicion = empataConElAnterior ? filas.get(i - 1).posicion() : i + 1;
            filas.add(new FilaRanking(posicion, j.jugador(), r.elo(), r.partidasJugadas(), r.eloMaximo()));
        }
        return filas;
    }

    /** Historial de Elo de un jugador, del más reciente al más antiguo. */
    public List<RegistroElo> historial(long jugadorId) {
        return elo.historial(jugadorId);
    }

    private Torneo torneo(long id) {
        return torneos.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
    }
}