package co.fundacion.ajedrez.service;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.repository.TorneoRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Collections;
import java.util.Random;

/** Inscripción de jugadores a un torneo, asistencia (check-in) y números de salida. */
public class InscripcionService {

    private final InscripcionRepository inscripciones;
    private final TorneoRepository torneos;
    private final JugadorRepository jugadores;

    public InscripcionService(InscripcionRepository inscripciones, TorneoRepository torneos,
                              JugadorRepository jugadores) {
        this.inscripciones = inscripciones;
        this.torneos = torneos;
        this.jugadores = jugadores;
    }

    public List<Inscrito> listar(long torneoId) {
        return inscripciones.listar(torneoId);
    }

    /** Jugadores activos que todavía no están en el torneo (para el buscador de "Inscribir"). */
    public List<JugadorConRatings> disponibles(long torneoId) {
        List<JugadorConRatings> lista = new ArrayList<>();
        for (JugadorConRatings jr : jugadores.listar(true)) {
            if (!inscripciones.estaInscrito(torneoId, jr.jugador().id())) {
                lista.add(jr);
            }
        }
        return lista;
    }

    /**
     * Inscribe a un jugador. Se guarda una "foto" de su Elo en la modalidad del torneo,
     * y se renumeran todos los inscritos por Elo.
     */
    public void inscribir(long torneoId, long jugadorId) {
        Torneo t = torneo(torneoId);
        if (t.estado() != EstadoTorneo.BORRADOR) {
            throw new ValidacionException(List.of("Solo se pueden inscribir jugadores antes de iniciar el torneo."));
        }
        JugadorConRatings jr = jugadores.buscarPorId(jugadorId)
                .orElseThrow(() -> new ValidacionException(List.of("El jugador no existe.")));
        if (!jr.jugador().activo()) {
            throw new ValidacionException(List.of(jr.jugador().nombreCompleto() + " está inactivo."));
        }
        if (inscripciones.estaInscrito(torneoId, jugadorId)) {
            throw new ValidacionException(List.of(jr.jugador().nombreCompleto() + " ya está inscrito."));
        }
        inscripciones.inscribir(torneoId, jugadorId, jr.elo(t.modalidad()));
        renumerar(torneoId);
    }

    /**
     * Inscribe a alguien que llega con el torneo (suizo) ya en curso. NO se renumera a nadie: el
     * emparejador usa los números de salida, así que el nuevo recibe el siguiente número libre.
     * Los puntos por las rondas que se perdió los pone {@link RondaService#entrarTarde}.
     */
    void inscribirEnCurso(Torneo t, long jugadorId) {
        JugadorConRatings jr = jugadores.buscarPorId(jugadorId)
                .orElseThrow(() -> new ValidacionException(List.of("El jugador no existe.")));
        if (!jr.jugador().activo()) {
            throw new ValidacionException(List.of(jr.jugador().nombreCompleto() + " está inactivo."));
        }
        if (inscripciones.estaInscrito(t.id(), jugadorId)) {
            throw new ValidacionException(List.of(jr.jugador().nombreCompleto() + " ya está en el torneo."));
        }
        int siguiente = inscripciones.listar(t.id()).stream()
                .map(Inscrito::numeroSalida).filter(n -> n != null).mapToInt(Integer::intValue).max().orElse(0) + 1;
        inscripciones.inscribir(t.id(), jugadorId, jr.elo(t.modalidad()));
        inscripciones.guardarNumeros(t.id(), Map.of(jugadorId, siguiente));
    }

    /** Quita a un jugador del torneo (solo antes de iniciar; después se usará "retirar"). */
    public void quitar(long torneoId, long jugadorId) {
        Torneo t = torneo(torneoId);
        if (t.estado() != EstadoTorneo.BORRADOR) {
            throw new ValidacionException(List.of("Un torneo iniciado no permite quitar jugadores; usa «Retirar»."));
        }
        inscripciones.quitar(torneoId, jugadorId);
        renumerar(torneoId);
    }
    
    public void marcarPresente(long torneoId, long jugadorId, boolean presente) {
        inscripciones.marcarPresente(torneoId, jugadorId, presente);
    }

    /** Marca a todos los inscritos como presentes (o ausentes) de una vez. */
    public void marcarTodos(long torneoId, boolean presente) {
        for (Inscrito i : inscripciones.listar(torneoId)) {
            inscripciones.marcarPresente(torneoId, i.jugadorId(), presente);
        }
    }
    /**
     * Vuelve a leer el Elo actual de cada inscrito en la modalidad del torneo. Se llama al iniciar:
     * si alguien cambió de Elo entre la inscripción y el día del torneo (porque terminó otro torneo
     * o se le corrigió el Elo), los números de salida y el cálculo de Elo usan el valor de HOY.
     */
    public void actualizarElos(long torneoId) {
        Torneo t = torneo(torneoId);
        Map<Long, Integer> elos = new HashMap<>();
        for (Inscrito i : inscripciones.listar(torneoId)) {
            jugadores.buscarPorId(i.jugadorId())
                    .ifPresent(jr -> elos.put(i.jugadorId(), jr.elo(t.modalidad())));
        }
        inscripciones.actualizarElos(torneoId, elos);
    }

    /**
     * Números de salida como en FIDE: 1 al de mayor Elo. Empates de Elo (o sin Elo) se
     * ordenan por apellidos y nombres.
     */
    public void renumerar(long torneoId) {
        List<Inscrito> lista = new ArrayList<>(inscripciones.listar(torneoId));
        lista.sort(ORDEN_SALIDA);
        Map<Long, Integer> numeros = new HashMap<>();
        for (int i = 0; i < lista.size(); i++) {
            numeros.put(lista.get(i).jugadorId(), i + 1);
        }
        inscripciones.guardarNumeros(torneoId, numeros);
    }
    /**
     * Números de salida por sorteo (como en los round robin FIDE): una permutación al azar de 1..n.
     * Recibe el {@link Random} desde fuera para que los tests puedan usar una semilla fija.
     */
    public void sortearNumeros(long torneoId, Random azar) {
        List<Inscrito> lista = new ArrayList<>(inscripciones.listar(torneoId));
        Collections.shuffle(lista, azar);
        Map<Long, Integer> numeros = new HashMap<>();
        for (int i = 0; i < lista.size(); i++) {
            numeros.put(lista.get(i).jugadorId(), i + 1);
        }
        inscripciones.guardarNumeros(torneoId, numeros);
    }
    
    
    static final Comparator<Inscrito> ORDEN_SALIDA = Comparator
            .comparing((Inscrito i) -> i.eloAlInscribir() == null ? 0 : i.eloAlInscribir(), Comparator.reverseOrder())
            .thenComparing(i -> i.jugador().apellidos().toLowerCase(Locale.ROOT))
            .thenComparing(i -> i.jugador().nombres().toLowerCase(Locale.ROOT));

    private Torneo torneo(long id) {
        return torneos.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
    }
}