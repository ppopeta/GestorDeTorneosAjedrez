package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.repository.TorneoRepository;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InscripcionServiceTest {

    @TempDir
    Path tmp;

    private InscripcionService service;
    private JugadorService jugadores;
    private TorneoRepository torneoRepo;
    private long torneoId;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        JugadorRepository jugadorRepo = new JugadorRepository(db);
        torneoRepo = new TorneoRepository(db);
        jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        service = new InscripcionService(new InscripcionRepository(db), torneoRepo, jugadorRepo);

        Torneo t = new TorneoService(torneoRepo).crear(new Torneo(null, "Abierto", null,
                LocalDate.of(2026, 11, 1), null, SistemaJuego.SUIZO, Modalidad.RAPIDO, "15+10", 5, true,
                Puntuacion.INFANTIL, Torneo.desempatesPorDefecto(SistemaJuego.SUIZO), EstadoTorneo.BORRADOR));
        torneoId = t.id();
    }

    /** Crea un jugador con ese Elo rápido y devuelve su id. */
    private long jugador(String nombre, String apellido, Integer eloRapido) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.RAPIDO, eloRapido);
        Jugador j = new Jugador(null, nombre, apellido, null, null, null, null, null, null, true);
        return jugadores.crear(j, elos, true).id();
    }

    @Test
    void numeraPorEloDeMayorAMenor() {
        long ana = jugador("Ana", "Paz", 1500);
        long beto = jugador("Beto", "Ríos", 1800);
        long caro = jugador("Caro", "Muñoz", 1650);
        service.inscribir(torneoId, ana);
        service.inscribir(torneoId, beto);
        service.inscribir(torneoId, caro);

        List<Inscrito> lista = service.listar(torneoId);
        assertEquals(List.of("Beto", "Caro", "Ana"), lista.stream().map(i -> i.jugador().nombres()).toList());
        assertEquals(List.of(1, 2, 3), lista.stream().map(Inscrito::numeroSalida).toList());
    }

    @Test
    void guardaElEloDeLaModalidadDelTorneo() {
        long ana = jugador("Ana", "Paz", 1720);
        service.inscribir(torneoId, ana);
        assertEquals(1720, service.listar(torneoId).get(0).eloAlInscribir());
    }

    @Test
    void noPermiteInscribirDosVeces() {
        long ana = jugador("Ana", "Paz", 1500);
        service.inscribir(torneoId, ana);
        assertThrows(ValidacionException.class, () -> service.inscribir(torneoId, ana));
    }

    @Test
    void disponiblesExcluyeALosInscritos() {
        long ana = jugador("Ana", "Paz", 1500);
        jugador("Beto", "Ríos", 1800);
        service.inscribir(torneoId, ana);
        assertEquals(List.of("Beto"), service.disponibles(torneoId).stream()
                .map(jr -> jr.jugador().nombres()).toList());
    }

    @Test
    void quitarRenumera() {
        long ana = jugador("Ana", "Paz", 1500);
        long beto = jugador("Beto", "Ríos", 1800);
        service.inscribir(torneoId, ana);
        service.inscribir(torneoId, beto);
        service.quitar(torneoId, beto);

        List<Inscrito> lista = service.listar(torneoId);
        assertEquals(1, lista.size());
        assertEquals(1, lista.get(0).numeroSalida()); // Ana pasa a ser la n.º 1
    }

    @Test
    void asistenciaIndividualYTodos() {
        long ana = jugador("Ana", "Paz", 1500);
        long beto = jugador("Beto", "Ríos", 1800);
        service.inscribir(torneoId, ana);
        service.inscribir(torneoId, beto);

        service.marcarPresente(torneoId, ana, true);
        assertTrue(service.listar(torneoId).stream().filter(i -> i.jugadorId() == ana).findFirst().orElseThrow().presente());

        service.marcarTodos(torneoId, true);
        assertTrue(service.listar(torneoId).stream().allMatch(Inscrito::presente));
        service.marcarTodos(torneoId, false);
        assertFalse(service.listar(torneoId).stream().anyMatch(Inscrito::presente));
    }

    @Test
    void torneoIniciadoNoAceptaNuevosNiQuitar() {
        long ana = jugador("Ana", "Paz", 1500);
        long beto = jugador("Beto", "Ríos", 1800);
        service.inscribir(torneoId, ana);
        torneoRepo.cambiarEstado(torneoId, EstadoTorneo.EN_CURSO);

        assertThrows(ValidacionException.class, () -> service.inscribir(torneoId, beto));
        assertThrows(ValidacionException.class, () -> service.quitar(torneoId, ana));
    }
}