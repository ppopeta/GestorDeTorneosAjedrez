package co.fundacion.ajedrez.web.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.EloRepository;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.repository.TorneoRepository;
import co.fundacion.ajedrez.service.EloService;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.web.dto.ResumenDto;
import co.fundacion.ajedrez.web.dto.ResumenDto.EnCursoDto;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ResumenApiTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);

    @TempDir
    Path tmp;

    private ResumenApi api;
    private JugadorService jugadores;
    private TorneoService torneos;
    private InscripcionService inscripciones;
    private RondaService rondas;
    private EloService elo;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        JugadorRepository jugadorRepo = new JugadorRepository(db);
        TorneoRepository torneoRepo = new TorneoRepository(db);
        InscripcionRepository inscripcionRepo = new InscripcionRepository(db);
        RondaRepository rondaRepo = new RondaRepository(db);
        jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        torneos = new TorneoService(torneoRepo);
        inscripciones = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        rondas = new RondaService(torneoRepo, inscripcionRepo, inscripciones, rondaRepo);
        elo = new EloService(torneoRepo, inscripcionRepo, rondaRepo, jugadorRepo, new EloRepository(db),
                EloConfig.porDefecto());
        api = new ResumenApi(torneos, inscripciones, rondas, jugadores);
    }

    private long jugador(String nombres, int elo) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.RAPIDO, elo);
        return jugadores.crear(new Jugador(null, nombres, "Paz", null, null, null, null, null, null, true),
                elos, true).id();
    }

    /** Round robin de 4 jugadores (3 rondas de 2 mesas), ya iniciado. */
    private long torneoIniciado(String nombre, LocalDate inicio, List<Long> ids) {
        long t = torneos.crear(new Torneo(null, nombre, "Sede", inicio, null, SistemaJuego.ROUND_ROBIN,
                Modalidad.RAPIDO, "15+10", 0, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN), EstadoTorneo.BORRADOR)).id();
        for (long id : ids) {
            inscripciones.inscribir(t, id);
            inscripciones.marcarPresente(t, id, true);
        }
        rondas.iniciar(t);
        return t;
    }

    @Test
    void sinTorneosTodoEnCeroYNadaEnCurso() {
        jugador("Ana", 1700);

        ResumenDto r = api.resumen(HOY);

        assertEquals(2026, r.anio());
        assertEquals(1, r.jugadoresActivos());
        assertEquals(0, r.torneosDelAnio());
        assertEquals(0, r.partidasElo());
        assertNull(r.enCurso());
    }

    @Test
    void elTorneoEnCursoMuestraLaRondaYCuantosResultadosFaltan() {
        List<Long> ids = List.of(jugador("Ana", 1800), jugador("Beto", 1700), jugador("Caro", 1600),
                jugador("Dani", 1500));
        torneos.crear(new Torneo(null, "Del año pasado", null, LocalDate.of(2025, 5, 1), null,
                SistemaJuego.SUIZO, Modalidad.RAPIDO, null, 5, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(SistemaJuego.SUIZO), EstadoTorneo.BORRADOR));
        long t = torneoIniciado("Abierto de diciembre", LocalDate.of(2026, 12, 5), ids);
        Partida primera = rondas.listarPartidas(t).get(0);
        rondas.registrarResultado(t, primera.id(), Resultado.TABLAS);

        ResumenDto r = api.resumen(HOY);

        assertEquals(1, r.torneosDelAnio()); // el de 2025 no cuenta
        EnCursoDto e = r.enCurso();
        assertEquals("Abierto de diciembre", e.nombre());
        assertEquals(4, e.jugadores());
        assertEquals(3, e.rondas()); // round robin de 4: 3 rondas
        assertEquals(1, e.rondaActual());
        assertEquals(1, e.resultados());
        assertEquals(2, e.partidas());
    }

    @Test
    void lasPartidasEloSeCuentanUnaVezAunqueLasJueguenDos() {
        List<Long> ids = List.of(jugador("Ana", 1800), jugador("Beto", 1700));
        long t = torneoIniciado("Duelo", LocalDate.of(2026, 12, 5), ids);
        Partida unica = rondas.listarPartidas(t).get(0);
        rondas.registrarResultado(t, unica.id(), Resultado.GANAN_BLANCAS);
        rondas.cerrarRonda(t, 1);
        elo.aplicar(t);

        assertEquals(1, api.resumen(HOY).partidasElo());
        assertNull(api.resumen(HOY).enCurso()); // ya no está en curso
    }
}