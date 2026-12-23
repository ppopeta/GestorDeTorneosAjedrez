package co.fundacion.ajedrez.web.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.Sexo;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import co.fundacion.ajedrez.web.dto.DuplicadoDto;
import co.fundacion.ajedrez.web.dto.JugadorFormDto;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.JugadorDetalleDto;
import co.fundacion.ajedrez.web.dto.JugadorDetalleDto.HistorialDto;
import co.fundacion.ajedrez.web.dto.JugadorResumenDto;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JugadoresApiTest {

    @TempDir
    Path tmp;

    private JugadoresApi api;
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
        api = new JugadoresApi(jugadores, elo);
    }

    /** Jugador con Elo solo en rápido: las otras modalidades reciben el Elo inicial (1600). */
    private long jugador(String nombres, String apellidos, LocalDate nacimiento, int eloRapido) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.RAPIDO, eloRapido);
        return jugadores.crear(new Jugador(null, nombres, apellidos, null, nacimiento, Sexo.F, "Fundación", null,
                null, true), elos, true).id();
    }

    @Test
    void laListaVaPorApellidoYTraeElEloDeLasTresModalidades() {
        jugador("Beto", "Ríos", null, 1650);
        jugador("Ana", "Paz", LocalDate.of(2015, 3, 2), 1700);

        List<JugadorResumenDto> lista = api.listar();

        assertEquals(List.of("Ana Paz", "Beto Ríos"), lista.stream().map(JugadorResumenDto::nombre).toList());
        JugadorResumenDto ana = lista.get(0);
        assertEquals(1700, ana.rapido());
        assertEquals(1600, ana.clasico());
        assertEquals("Fundación", ana.club());
        assertEquals("Libre", lista.get(1).categoria()); // sin fecha de nacimiento juega en Libre
    }

    @Test
    void laFichaTraeLosRatingsEnOrdenYElHistorialDeTorneos() {
        long ana = jugador("Ana", "Paz", LocalDate.of(2015, 3, 2), 1700);
        long beto = jugador("Beto", "Ríos", null, 1650);
        long t = torneos.crear(new Torneo(null, "Abierto de diciembre", null, LocalDate.of(2026, 12, 12), null,
                SistemaJuego.ROUND_ROBIN, Modalidad.RAPIDO, "15+10", 0, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN), EstadoTorneo.BORRADOR)).id();
        for (long id : List.of(ana, beto)) {
            inscripciones.inscribir(t, id);
            inscripciones.marcarPresente(t, id, true);
        }
        rondas.iniciar(t);
        Partida unica = rondas.listarPartidas(t).get(0);
        rondas.registrarResultado(t, unica.id(), Resultado.GANAN_BLANCAS); // Ana (más Elo) lleva blancas
        rondas.cerrarRonda(t, 1);
        elo.aplicar(t);

        JugadorDetalleDto ficha = api.detalle(ana);

        assertEquals("Ana Paz", ficha.nombre());
        assertEquals("2015-03-02", ficha.fechaNacimiento());
        assertEquals("F", ficha.sexo());
        assertEquals(List.of("CLASICO", "RAPIDO", "BLITZ"),
                ficha.ratings().stream().map(JugadorDetalleDto.RatingDto::modalidadCodigo).toList());
        assertEquals(1, ficha.historial().size());
        HistorialDto h = ficha.historial().get(0);
        assertEquals("Abierto de diciembre", h.torneo());
        assertEquals("RAPIDO", h.modalidadCodigo());
        assertEquals(1700, h.eloAntes());
        assertEquals(h.eloDespues() - 1700, h.variacion());
        assertEquals(1.0, h.puntos());
        assertEquals(h.eloDespues(), ficha.ratings().get(1).elo()); // el Elo de hoy es el de después del torneo
    }

    @Test
    void unJugadorQueNoExisteEsUnErrorDeValidacion() {
        assertThrows(ValidacionException.class, () -> api.detalle(999));
    }
    // ---------------------------------------------------------------- formulario

    private static JugadorFormDto form(String nombres, String apellidos, String documento, String nacimiento,
                                       Integer rapido, boolean confirmar) {
        return new JugadorFormDto(nombres, apellidos, documento, nacimiento, "F", "  ", null, null, true,
                null, rapido, null, confirmar);
    }

    @Test
    void crearConvierteElFormularioYDevuelveLaFicha() {
        JugadorDetalleDto ficha = api.crear(form("  laura ", "GÓMEZ", "1061", "2014-05-20", 1750, false));

        assertEquals("Laura Gómez", ficha.nombre()); // el servicio capitaliza
        assertEquals("2014-05-20", ficha.fechaNacimiento());
        assertNull(ficha.club()); // "  " llega como null
        assertEquals(1750, ficha.ratings().get(1).elo());
        assertEquals(1600, ficha.ratings().get(0).elo()); // sin Elo clásico → Elo inicial
    }

    @Test
    void losDuplicadosSeAvisanAntesDeGuardar() {
        long ana = jugador("Ana", "Paz", LocalDate.of(2015, 3, 2), 1700);

        List<DuplicadoDto> mismoNombre = api.duplicados(null, form("Ana", "Paz", null, null, null, false));
        assertEquals(1, mismoNombre.size());
        assertEquals(ana, mismoNombre.get(0).id());
        assertEquals(false, mismoNombre.get(0).bloqueante());

        // Editando a la misma Ana no se compara consigo misma
        assertTrue(api.duplicados(ana, form("Ana", "Paz", null, null, null, false)).isEmpty());

        // Sin confirmar no guarda; confirmando sí
        assertThrows(ValidacionException.class, () -> api.crear(form("Ana", "Paz", null, null, null, false)));
        api.crear(form("Ana", "Paz", null, null, null, true));
        assertEquals(2, api.listar().size());
    }

    @Test
    void actualizarCambiaLosDatosYRespetaElEloQueYaSeCalcula() {
        long id = jugador("Ana", "Paz", LocalDate.of(2015, 3, 2), 1700);

        JugadorDetalleDto ficha = api.actualizar(id, form("Ana María", "Paz", "99", "2015-03-02", 1720, false));

        assertEquals("Ana María Paz", ficha.nombre());
        assertEquals("99", ficha.documento());
        assertEquals(1720, ficha.ratings().get(1).elo()); // sin partidas valederas todavía se puede corregir
    }

    @Test
    void unaFechaMalEscritaEsUnErrorDeValidacionYNoUnaExcepcionCualquiera() {
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> api.crear(form("Ana", "Paz", null, "02/03/2015", null, false)));
        assertEquals(List.of("La fecha de nacimiento no es válida."), e.errores());
    }
}