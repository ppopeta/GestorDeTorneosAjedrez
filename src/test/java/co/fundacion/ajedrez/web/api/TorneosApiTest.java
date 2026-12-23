package co.fundacion.ajedrez.web.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import co.fundacion.ajedrez.web.dto.OpcionesTorneoDto;
import co.fundacion.ajedrez.web.dto.TorneoDatosDto;
import co.fundacion.ajedrez.web.dto.TorneoFormDto;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.repository.TorneoRepository;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.ClasificacionDto;
import co.fundacion.ajedrez.web.dto.TorneoResumenDto;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TorneosApiTest {

    @TempDir
    Path tmp;

    private TorneosApi api;
    private TorneoService torneos;
    private InscripcionService inscripciones;
    private JugadorService jugadores;
    private RondaService rondas;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        JugadorRepository jugadorRepo = new JugadorRepository(db);
        TorneoRepository torneoRepo = new TorneoRepository(db);
        InscripcionRepository inscripcionRepo = new InscripcionRepository(db);
        jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        torneos = new TorneoService(torneoRepo);
        inscripciones = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        rondas = new RondaService(torneoRepo, inscripcionRepo, inscripciones, new RondaRepository(db));
        api = new TorneosApi(torneos, inscripciones, rondas);
    }

    private long torneo(String nombre, LocalDate inicio) {
        return torneos.crear(new Torneo(null, nombre, null, inicio, null, SistemaJuego.ROUND_ROBIN,
                Modalidad.RAPIDO, "15+10", 0, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN), EstadoTorneo.BORRADOR)).id();
    }

    private long jugador(String nombres, String apellidos, int elo) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.RAPIDO, elo);
        return jugadores.crear(new Jugador(null, nombres, apellidos, null, null, null, null, null, null, true),
                elos, true).id();
    }

    @Test
    void laListaTraeLoQueMuestraLaPantallaYLosMasRecientesPrimero() {
        long viejo = torneo("Abierto de octubre", LocalDate.of(2026, 10, 4));
        long nuevo = torneo("Abierto de noviembre", LocalDate.of(2026, 11, 1));
        inscripciones.inscribir(nuevo, jugador("Ana", "Paz", 1700));
        inscripciones.inscribir(nuevo, jugador("Beto", "Ríos", 1650));

        List<TorneoResumenDto> lista = api.listar();

        assertEquals(List.of(nuevo, viejo), lista.stream().map(TorneoResumenDto::id).toList());
        TorneoResumenDto t = lista.get(0);
        assertEquals("2026-11-01", t.fechaInicio());
        assertNull(t.fechaFin());
        assertEquals(2, t.jugadores());
        assertEquals("BORRADOR", t.estadoCodigo());
        assertEquals("Borrador", t.estado());
        assertEquals(Modalidad.RAPIDO.toString(), t.modalidad());
    }

    @Test
    void laClasificacionTraeNombresYDesempatesEnElOrdenDelTorneo() {
        long t = torneo("Round robin", LocalDate.of(2026, 12, 12));
        long ana = jugador("Ana", "Paz", 1700);
        long beto = jugador("Beto", "Ríos", 1650);
        for (long id : List.of(ana, beto)) {
            inscripciones.inscribir(t, id);
            inscripciones.marcarPresente(t, id, true);
        }
        rondas.iniciar(t);
        Partida unica = rondas.listarPartidas(t).get(0);
        rondas.registrarResultado(t, unica.id(), Resultado.GANAN_BLANCAS);
        assertEquals(0.0, api.clasificacion(t).filas().get(0).puntos()); // la ronda abierta no cuenta
        rondas.cerrarRonda(t, 1);

        ClasificacionDto c = api.clasificacion(t);

        assertEquals("Round robin", c.torneo());
        assertEquals(List.of("SONNEBORN_BERGER", "ENCUENTRO_DIRECTO", "VICTORIAS"),
                c.desempates().stream().map(ClasificacionDto.DesempateDto::codigo).toList());
        assertEquals("Ana Paz", c.filas().get(0).nombre()); // la de más Elo lleva blancas en la mesa 1
        assertEquals(1.0, c.filas().get(0).puntos());
        assertEquals(1700, c.filas().get(0).elo());
        assertEquals(List.of("SONNEBORN_BERGER", "ENCUENTRO_DIRECTO", "VICTORIAS"),
                List.copyOf(c.filas().get(0).desempates().keySet()));
    }

    @Test
    void unTorneoQueNoExisteEsUnErrorDeValidacion() {
        assertThrows(ValidacionException.class, () -> api.clasificacion(999));
    }
    // ---------------------------------------------------------------- formulario

    private static TorneoFormDto suizo(String nombre, double victoria, double tablas, double derrota) {
        return new TorneoFormDto(nombre, "Sede", "2026-12-12", "", "SUIZO", "RAPIDO", "15+10", 7, true,
                victoria, tablas, derrota, victoria, List.of("BUCHHOLZ_C1", "BUCHHOLZ"));
    }

    @Test
    void lasOpcionesSalenDeLosEnumDeJava() {
        OpcionesTorneoDto o = api.opciones();

        assertEquals(4, o.sistemas().size());
        OpcionesTorneoDto.Opcion rr = o.sistemas().stream().filter(s -> s.codigo().equals("ROUND_ROBIN"))
                .findFirst().orElseThrow();
        assertTrue(rr.roundRobin());
        assertEquals(List.of("SONNEBORN_BERGER", "ENCUENTRO_DIRECTO", "VICTORIAS"), rr.porDefecto());
        assertEquals("Bu-1", o.desempates().get(0).abreviatura());
    }

    @Test
    void crearYLeerDevuelvenLoMismoQueSeEnvio() {
        TorneoDatosDto creado = api.crear(suizo("  Abierto infantil ", 3, 2, 1));

        assertEquals("BORRADOR", creado.estadoCodigo());
        assertTrue(creado.editable());
        TorneoFormDto d = api.datos(creado.id()).datos();
        assertEquals("Abierto infantil", d.nombre());
        assertEquals("2026-12-12", d.fechaInicio());
        assertEquals(null, d.fechaFin()); // "" llega como sin fecha
        assertEquals(3.0, d.victoria());
        assertEquals(2.0, d.tablas());
        assertEquals(List.of("BUCHHOLZ_C1", "BUCHHOLZ"), d.desempates());
    }

    @Test
    void unaPuntuacionImposibleEsUnErrorDeValidacion() {
        ValidacionException e = assertThrows(ValidacionException.class, () -> api.crear(suizo("X", 1, 1, 0)));
        assertTrue(e.errores().get(0).startsWith("Puntuación inválida"));
    }

    @Test
    void despuesDeIniciadoNoSePuedeCambiarElSistema() {
        long t = torneo("Round robin", LocalDate.of(2026, 12, 12));
        for (String n : List.of("Ana", "Beto")) {
            long id = jugador(n, "Paz", 1700);
            inscripciones.inscribir(t, id);
            inscripciones.marcarPresente(t, id, true);
        }
        rondas.iniciar(t);

        TorneoDatosDto datos = api.datos(t);
        assertFalse(datos.editable());
        TorneoFormDto d = datos.datos();
        TorneoFormDto aSuizo = new TorneoFormDto(d.nombre(), d.lugar(), d.fechaInicio(), d.fechaFin(), "SUIZO",
                d.modalidad(), d.ritmo(), 5, d.valederoElo(), d.victoria(), d.tablas(), d.derrota(), d.bye(),
                d.desempates());
        assertThrows(ValidacionException.class, () -> api.actualizar(t, aSuizo));
    }
}