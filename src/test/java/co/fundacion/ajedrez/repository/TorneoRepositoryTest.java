package co.fundacion.ajedrez.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.model.Desempate;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.Database;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TorneoRepositoryTest {

    @TempDir
    Path tmp;

    private TorneoRepository repo;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        repo = new TorneoRepository(db);
    }

    private static Torneo torneo(String nombre, LocalDate inicio) {
        return new Torneo(null, nombre, "Sede Fundación", inicio, null,
                SistemaJuego.ROUND_ROBIN, Modalidad.RAPIDO, "15+10", 7, true,
                Puntuacion.INFANTIL, Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN),
                EstadoTorneo.BORRADOR);
    }

    @Test
    void guardaYLeeIgual() {
        Torneo guardado = repo.insertar(torneo("Round Robin Sub-12", LocalDate.of(2026, 11, 14)));
        assertNotNull(guardado.id());

        Torneo leido = repo.buscarPorId(guardado.id()).orElseThrow();
        // Los records comparan todos sus campos: si algo se perdió al guardar, esto falla.
        assertEquals(guardado, leido);
        assertEquals(Puntuacion.INFANTIL, leido.puntuacion());
        assertEquals(List.of(Desempate.SONNEBORN_BERGER, Desempate.ENCUENTRO_DIRECTO, Desempate.VICTORIAS),
                leido.desempates());
    }

    @Test
    void listaDelMasRecienteAlMasAntiguo() {
        repo.insertar(torneo("Octubre", LocalDate.of(2026, 10, 4)));
        repo.insertar(torneo("Noviembre", LocalDate.of(2026, 11, 1)));

        List<Torneo> lista = repo.listar();
        assertEquals("Noviembre", lista.get(0).nombre());
        assertEquals("Octubre", lista.get(1).nombre());
    }

    @Test
    void actualizaYCambiaEstado() {
        Torneo t = repo.insertar(torneo("Borrador", LocalDate.of(2026, 12, 6)));
        Torneo editado = new Torneo(t.id(), "Interescolar Diciembre", t.lugar(), t.fechaInicio(),
                LocalDate.of(2026, 12, 7), SistemaJuego.SUIZO, Modalidad.RAPIDO, "10+5", 5, true,
                Puntuacion.CLASICA, Torneo.desempatesPorDefecto(SistemaJuego.SUIZO), t.estado());
        repo.actualizar(editado);
        repo.cambiarEstado(t.id(), EstadoTorneo.EN_CURSO);

        Torneo leido = repo.buscarPorId(t.id()).orElseThrow();
        assertEquals("Interescolar Diciembre", leido.nombre());
        assertEquals(SistemaJuego.SUIZO, leido.sistema());
        assertEquals(Puntuacion.CLASICA, leido.puntuacion());
        assertEquals(EstadoTorneo.EN_CURSO, leido.estado());
    }

    @Test
    void idInexistenteDevuelveVacio() {
        assertTrue(repo.buscarPorId(999).isEmpty());
    }
}