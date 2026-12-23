package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.ConfiguracionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import java.nio.file.Path;
import java.util.EnumMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfiguracionServiceTest {

    @TempDir
    Path tmp;

    private Database db;
    private ConfiguracionService config;

    @BeforeEach
    void preparar() {
        db = new Database(tmp.resolve("test.db"));
        db.migrar();
        config = new ConfiguracionService(new ConfiguracionRepository(db));
    }

    @Test
    void sinGuardarNadaUsaLosValoresDeLaFundacion() {
        assertEquals(EloConfig.porDefecto(), config.eloConfig());
        assertEquals("Ajedrez Para Todos", config.fundacion().nombre());
        assertNull(config.fundacion().logo());
    }

    @Test
    void guardaYLeeLasReglasDelElo() {
        EloConfig nuevas = new EloConfig(1500, 32, 16, 8, 1700, 2100, 500, false);

        config.guardarElo(nuevas);

        assertEquals(nuevas, config.eloConfig());
    }

    @Test
    void rechazaReglasSinSentido() {
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> config.guardarElo(new EloConfig(1600, 0, 20, 10, 1800, 2000, 1700, true)));
        assertEquals(2, e.errores().size()); // K en 0 y piso mayor que el Elo inicial
        assertEquals(EloConfig.porDefecto(), config.eloConfig()); // no se guardó nada
    }

    @Test
    void elEloInicialNuevoValeDeInmediatoParaLosJugadoresNuevos() {
        JugadorService jugadores = new JugadorService(new JugadorRepository(db), config::eloConfig);
        config.guardarElo(new EloConfig(1400, 40, 20, 10, 1800, 2000, 600, true));

        var creado = jugadores.crear(new Jugador(null, "Ana", "Paz", null, null, null, null, null, null, true),
                new EnumMap<>(Modalidad.class), true);

        assertEquals(1400, jugadores.buscar(creado.id()).orElseThrow().elo(Modalidad.RAPIDO));
    }

    @Test
    void datosDeLaFundacionYQuitarElLogo() {
        config.guardarFundacion(new DatosFundacion("  Fundación Peones del Cauca ", "Popayán",
                "data:image/png;base64,AAAA"));
        assertEquals("Fundación Peones del Cauca", config.fundacion().nombre());
        assertEquals("data:image/png;base64,AAAA", config.fundacion().logo());

        config.guardarFundacion(new DatosFundacion("Fundación Peones del Cauca", "", null));

        assertNull(config.fundacion().logo());
        assertNull(config.fundacion().ciudad());
    }

    @Test
    void elLogoDebeSerUnaImagenPequena() {
        assertThrows(ValidacionException.class,
                () -> config.guardarFundacion(new DatosFundacion("F", null, "hola")));
        String enorme = "data:image/png;base64," + "A".repeat(ConfiguracionService.MAX_LOGO);
        assertThrows(ValidacionException.class,
                () -> config.guardarFundacion(new DatosFundacion("F", null, enorme)));
        assertFalse(config.fundacion().nombre().equals("F"));
    }

    // ---------------------------------------------------------------- niveles y ritmos (1.1.0)

    @Test
    void losNivelesEmpiezanEnABCYAlRenombrarOQuitarSeCambianALosJugadores() {
        JugadorRepository jugadores = new JugadorRepository(db);
        config = new ConfiguracionService(new ConfiguracionRepository(db), jugadores);
        assertEquals(java.util.List.of("A", "B", "C"), config.niveles());
        long ana = jugadores.insertar(new Jugador(null, "Ana", "Paz", null, null, null, null, null, null, true, "A"),
                new EnumMap<>(Modalidad.class)).id();
        long beto = jugadores.insertar(new Jugador(null, "Beto", "Ríos", null, null, null, null, null, null, true, "C"),
                new EnumMap<>(Modalidad.class)).id();

        config.guardarNiveles(java.util.List.of(
                new ConfiguracionService.CambioNivel("A", "Avanzado"),
                new ConfiguracionService.CambioNivel("B", "B"),
                new ConfiguracionService.CambioNivel(null, "Iniciación"))); // C se quita

        assertEquals(java.util.List.of("Avanzado", "B", "Iniciación"), config.niveles());
        assertEquals("Avanzado", jugadores.buscarPorId(ana).orElseThrow().jugador().nivel());
        assertNull(jugadores.buscarPorId(beto).orElseThrow().jugador().nivel());
    }

    @Test
    void losNivelesNoPuedenRepetirseNiQuedarVacios() {
        assertThrows(ValidacionException.class, () -> config.guardarNiveles(java.util.List.of(
                new ConfiguracionService.CambioNivel(null, "A"), new ConfiguracionService.CambioNivel(null, "a"))));
        assertThrows(ValidacionException.class, () -> config.guardarNiveles(java.util.List.of(
                new ConfiguracionService.CambioNivel(null, "  "))));
        config.guardarNiveles(java.util.List.of()); // sin niveles también se puede
        assertEquals(java.util.List.of(), config.niveles());
    }

    @Test
    void losRitmosPorDefectoSePuedenCambiar() {
        assertEquals("45+30", config.ritmos().get(Modalidad.CLASICO));
        assertEquals("15+10", config.ritmos().get(Modalidad.RAPIDO));
        assertEquals("3+2", config.ritmos().get(Modalidad.BLITZ));
        java.util.Map<Modalidad, String> nuevos = new EnumMap<>(Modalidad.class);
        nuevos.put(Modalidad.CLASICO, "60+30");
        nuevos.put(Modalidad.RAPIDO, "10+5");
        nuevos.put(Modalidad.BLITZ, "5+0");
        config.guardarRitmos(nuevos);
        assertEquals("10+5", config.ritmos().get(Modalidad.RAPIDO));
        nuevos.put(Modalidad.BLITZ, " ");
        assertThrows(ValidacionException.class, () -> config.guardarRitmos(nuevos));
    }
}
