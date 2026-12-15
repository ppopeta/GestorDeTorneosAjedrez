package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.JugadorRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RespaldoServiceTest {

    @TempDir
    Path tmp;

    private RespaldoService respaldos;
    private JugadorService jugadores;

    @BeforeEach
    void preparar() throws Exception {
        Database db = new Database(tmp.resolve("ajedrez.db"));
        db.migrar();
        respaldos = new RespaldoService(db, Files.createDirectories(tmp.resolve("backups")));
        jugadores = new JugadorService(new JugadorRepository(db), EloConfig.porDefecto());
    }

    private void jugador(String nombre) {
        jugadores.crear(new Jugador(null, nombre, "Paz", null, null, null, null, null, null, true),
                new EnumMap<>(Modalidad.class), true);
    }

    @Test
    void crearDejaUnArchivoConLaFechaYElMotivoEnElNombre() {
        Respaldo r = respaldos.crear("Cierre de ronda 3 · Abierto: Juvenil");

        assertEquals("Cierre de ronda 3 · Abierto Juvenil", r.motivo()); // sin los ":" que Windows no acepta
        assertTrue(r.bytes() > 0);
        assertEquals(List.of(r), respaldos.listar());
    }

    @Test
    void restaurarVuelveAlEstadoDeLaCopiaYGuardaElEstadoActual() {
        jugador("Ana");
        Respaldo conAna = respaldos.crear("Con Ana");
        jugador("Beto");
        assertEquals(2, jugadores.listarTodos().size());

        respaldos.restaurar(conAna.archivo());

        assertEquals(1, jugadores.listarTodos().size());
        // La copia "Antes de restaurar" (con Beto) también quedó
        assertTrue(respaldos.listar().stream().anyMatch(r -> r.motivo().startsWith("Antes de restaurar")));
    }

    @Test
    void soloSeGuardanLasUltimas20() throws Exception {
        for (int i = 0; i < 22; i++) {
            respaldos.crear("Copia " + i);
            Thread.sleep(5); // mismo segundo → mismo prefijo; el motivo distinto evita que se pisen
        }
        assertTrue(respaldos.listar().size() <= RespaldoService.MAXIMO);
    }

    @Test
    void noSeRestauraUnArchivoQueNoEsUnaCopia() {
        assertThrows(ValidacionException.class, () -> respaldos.restaurar("../ajedrez.db"));
    }

    @Test
    void comoRespaldadorNoLanzaErroresAunqueLaCopiaFalle() throws Exception {
        Path noEsCarpeta = Files.createFile(tmp.resolve("archivo"));
        Respaldador roto = new RespaldoService(new Database(tmp.resolve("ajedrez.db")), noEsCarpeta);
        roto.respaldar("Cierre de ronda 1"); // no debe lanzar excepción
    }
}
