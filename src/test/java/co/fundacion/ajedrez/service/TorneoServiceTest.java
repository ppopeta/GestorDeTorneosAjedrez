package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.model.Desempate;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.TorneoRepository;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TorneoServiceTest {

    @TempDir
    Path tmp;

    private TorneoService service;
    private TorneoRepository repo;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        repo = new TorneoRepository(db);
        service = new TorneoService(repo);
    }

    /** Torneo válido de ejemplo; cada prueba cambia solo lo que le interesa. */
    private static Torneo suizo(String nombre, int rondas, String ritmo, LocalDate fin, List<Desempate> desempates) {
        return new Torneo(null, nombre, "  Sede Fundación ", LocalDate.of(2026, 11, 1), fin,
                SistemaJuego.SUIZO, Modalidad.RAPIDO, ritmo, rondas, true, Puntuacion.INFANTIL,
                desempates, EstadoTorneo.EN_CURSO);
    }

    private static Torneo suizoValido() {
        return suizo("Abierto Juvenil", 7, "15+10", null, Torneo.desempatesPorDefecto(SistemaJuego.SUIZO));
    }

    @Test
    void siempreSeCreaEnBorradorYSinEspaciosSobrantes() {
        Torneo t = service.crear(suizoValido()); // aunque pidamos EN_CURSO
        assertEquals(EstadoTorneo.BORRADOR, t.estado());
        assertEquals("Sede Fundación", t.lugar());
    }

    @Test
    void roundRobinGuardaCeroRondasHastaIniciar() {
        Torneo rr = new Torneo(null, "RR Sub-12", null, LocalDate.of(2026, 11, 14), null,
                SistemaJuego.ROUND_ROBIN, Modalidad.CLASICO, "60", 99, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN), EstadoTorneo.BORRADOR);
        assertEquals(0, service.crear(rr).rondas());
    }

    @Test
    void suizoNecesitaRondasValidas() {
        Torneo sinRondas = suizo("Abierto", 0, "15+10", null, Torneo.desempatesPorDefecto(SistemaJuego.SUIZO));
        assertThrows(ValidacionException.class, () -> service.crear(sinRondas));
    }

    @Test
    void reportaTodosLosErroresJuntos() {
        Torneo malo = suizo(" ", 3, "quince", LocalDate.of(2026, 10, 1),
                List.of(Desempate.BUCHHOLZ, Desempate.BUCHHOLZ));
        ValidacionException e = assertThrows(ValidacionException.class, () -> service.crear(malo));
        // nombre vacío, fecha fin antes de inicio, ritmo inválido, desempates repetidos
        assertEquals(4, e.errores().size());
    }

    @Test
    void enBorradorSePuedeCambiarTodo() {
        Torneo t = service.crear(suizoValido());
        Torneo cambio = new Torneo(t.id(), t.nombre(), t.lugar(), t.fechaInicio(), t.fechaFin(),
                SistemaJuego.DOBLE_SUIZO, Modalidad.BLITZ, "3+2", 9, false, Puntuacion.CLASICA,
                t.desempates(), t.estado());
        service.actualizar(cambio);
        assertEquals(SistemaJuego.DOBLE_SUIZO, repo.buscarPorId(t.id()).orElseThrow().sistema());
    }

    @Test
    void iniciadoNoPermiteCambiarPuntuacionPeroSiElNombre() {
        Torneo t = service.crear(suizoValido());
        repo.cambiarEstado(t.id(), EstadoTorneo.EN_CURSO);

        Torneo otraPuntuacion = new Torneo(t.id(), t.nombre(), t.lugar(), t.fechaInicio(), t.fechaFin(),
                t.sistema(), t.modalidad(), t.ritmo(), t.rondas(), t.valederoElo(), Puntuacion.CLASICA,
                t.desempates(), t.estado());
        ValidacionException e = assertThrows(ValidacionException.class, () -> service.actualizar(otraPuntuacion));
        assertTrue(e.getMessage().contains("puntuación"));

        Torneo otroNombre = new Torneo(t.id(), "Abierto Juvenil Noviembre 2026", t.lugar(), t.fechaInicio(),
                t.fechaFin(), t.sistema(), t.modalidad(), t.ritmo(), t.rondas(), t.valederoElo(),
                t.puntuacion(), t.desempates(), t.estado());
        service.actualizar(otroNombre);
        Torneo leido = repo.buscarPorId(t.id()).orElseThrow();
        assertEquals("Abierto Juvenil Noviembre 2026", leido.nombre());
        assertEquals(EstadoTorneo.EN_CURSO, leido.estado()); // editar no le cambia el estado
    }

    @Test
    void soloSeEliminanTorneosEnBorrador() {
        Torneo borrador = service.crear(suizoValido());
        Torneo iniciado = service.crear(suizoValido());
        repo.cambiarEstado(iniciado.id(), EstadoTorneo.EN_CURSO);

        service.eliminar(borrador.id());

        assertTrue(repo.buscarPorId(borrador.id()).isEmpty());
        assertThrows(ValidacionException.class, () -> service.eliminar(iniciado.id()));
        assertTrue(repo.buscarPorId(iniciado.id()).isPresent());
    }
}
