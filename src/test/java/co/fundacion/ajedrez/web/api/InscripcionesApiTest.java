package co.fundacion.ajedrez.web.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Puntuacion;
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
import co.fundacion.ajedrez.web.dto.InscritoDto;
import co.fundacion.ajedrez.web.dto.JugadorResumenDto;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InscripcionesApiTest {

    @TempDir
    Path tmp;

    private InscripcionesApi api;
    private JugadorService jugadores;
    private RondaService rondas;
    private long torneo;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        JugadorRepository jugadorRepo = new JugadorRepository(db);
        TorneoRepository torneoRepo = new TorneoRepository(db);
        InscripcionRepository inscripcionRepo = new InscripcionRepository(db);
        jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        TorneoService torneos = new TorneoService(torneoRepo);
        InscripcionService inscripciones = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        rondas = new RondaService(torneoRepo, inscripcionRepo, inscripciones, new RondaRepository(db));
        api = new InscripcionesApi(inscripciones);
        torneo = torneos.crear(new Torneo(null, "Abierto", null, LocalDate.of(2026, 12, 12), null,
                SistemaJuego.ROUND_ROBIN, Modalidad.RAPIDO, "15+10", 0, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN), EstadoTorneo.BORRADOR)).id();
    }

    private long jugador(String nombres, int eloRapido) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.RAPIDO, eloRapido);
        return jugadores.crear(new Jugador(null, nombres, "Paz", null, null, null, "Fundación", null, null, true),
                elos, true).id();
    }

    @Test
    void inscribirDevuelveLaListaNumeradaPorElo() {
        long ana = jugador("Ana", 1600);
        long beto = jugador("Beto", 1800);

        api.inscribir(torneo, ana);
        List<InscritoDto> lista = api.inscribir(torneo, beto);

        assertEquals(List.of("Beto Paz", "Ana Paz"), lista.stream().map(InscritoDto::nombre).toList());
        assertEquals(1, lista.get(0).numero());
        assertEquals(1800, lista.get(0).elo());
        assertFalse(lista.get(0).presente());
    }

    @Test
    void losDisponiblesSonLosQueNoEstanInscritos() {
        long ana = jugador("Ana", 1600);
        long beto = jugador("Beto", 1800);
        api.inscribir(torneo, ana);

        assertEquals(List.of(beto), api.disponibles(torneo).stream().map(JugadorResumenDto::id).toList());
    }

    @Test
    void presentesUnoATodosYQuitar() {
        long ana = jugador("Ana", 1600);
        long beto = jugador("Beto", 1800);
        api.inscribir(torneo, ana);
        api.inscribir(torneo, beto);

        assertTrue(api.marcarPresente(torneo, ana, true).stream()
                .filter(i -> i.jugadorId() == ana).findFirst().orElseThrow().presente());
        assertTrue(api.marcarTodos(torneo, true).stream().allMatch(InscritoDto::presente));

        List<InscritoDto> sinAna = api.quitar(torneo, ana);
        assertEquals(1, sinAna.size());
        assertEquals(1, sinAna.get(0).numero());
    }

    @Test
    void despuesDeIniciadoNoSePuedeInscribirNiQuitar() {
        long ana = jugador("Ana", 1600);
        long beto = jugador("Beto", 1800);
        long caro = jugador("Caro", 1700);
        api.inscribir(torneo, ana);
        api.inscribir(torneo, beto);
        api.marcarTodos(torneo, true);
        rondas.iniciar(torneo);

        assertThrows(ValidacionException.class, () -> api.inscribir(torneo, caro));
        assertThrows(ValidacionException.class, () -> api.quitar(torneo, ana));
    }
}