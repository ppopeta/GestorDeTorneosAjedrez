package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Sexo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.JugadorRepository;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Prueba de integración: servicio + repositorio + SQLite real en una carpeta temporal. */
class JugadorServiceTest {

    @TempDir
    Path tmp;

    private JugadorService service;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        db.migrar(); // aplicar dos veces no debe fallar
        service = new JugadorService(new JugadorRepository(db), EloConfig.porDefecto());
    }

    private static Jugador jugador(String nombres, String apellidos, String doc, LocalDate nac) {
        return new Jugador(null, nombres, apellidos, doc, nac, Sexo.F, "Fundación", null, null, true);
    }

    private static Map<Modalidad, Integer> elos(Integer clasico, Integer rapido, Integer blitz) {
        Map<Modalidad, Integer> m = new EnumMap<>(Modalidad.class);
        m.put(Modalidad.CLASICO, clasico);
        m.put(Modalidad.RAPIDO, rapido);
        m.put(Modalidad.BLITZ, blitz);
        return m;
    }

    @Test
    void sinEloFideEmpiezaCon1600() {
        Jugador j = service.crear(jugador("  valentina ", "MUÑOZ", "1061000111", LocalDate.of(2011, 4, 2)),
                elos(1688, 1712, null), false);
        assertNotNull(j.id());

        List<JugadorConRatings> lista = service.listarActivos();
        assertEquals(1, lista.size());
        JugadorConRatings jr = lista.get(0);
        assertEquals("Valentina Muñoz", jr.jugador().nombreCompleto());
        assertEquals(1688, jr.elo(Modalidad.CLASICO));
        assertEquals(1712, jr.elo(Modalidad.RAPIDO));
        assertEquals(1600, jr.elo(Modalidad.BLITZ));
    }

    @Test
    void mismoDocumentoBloquea() {
        service.crear(jugador("Mateo", "Guerrero", "1.061.222.333", null), elos(null, 1640, null), false);
        ValidacionException e = assertThrows(ValidacionException.class, () ->
                service.crear(jugador("Mateo José", "Guerrero", "1061222333", null), elos(null, null, null), true));
        assertTrue(e.getMessage().contains("Mismo documento"));
    }

    @Test
    void mismoNombreSinTildesAdvierteYPermiteConfirmar() {
        service.crear(jugador("José", "Muñoz", null, LocalDate.of(2012, 1, 5)), elos(null, null, null), false);
        Jugador otro = jugador("jose", "munoz", null, LocalDate.of(2012, 1, 5));

        List<PosibleDuplicado> dups = service.buscarDuplicados(otro);
        assertEquals(1, dups.size());
        assertFalse(dups.get(0).bloqueante());

        assertThrows(ValidacionException.class, () -> service.crear(otro, elos(null, null, null), false));
        service.crear(otro, elos(null, null, null), true);
        assertEquals(2, service.listarActivos().size());
    }

    @Test
    void mismoNombreConOtraFechaNoEsDuplicado() {
        service.crear(jugador("Sara", "Muñoz", null, LocalDate.of(2010, 1, 1)), elos(null, null, null), false);
        assertTrue(service.buscarDuplicados(jugador("Sara", "Muñoz", null, LocalDate.of(2015, 6, 1))).isEmpty());
    }

    @Test
    void validaCamposObligatoriosYRangoDeElo() {
        ValidacionException e = assertThrows(ValidacionException.class, () ->
                service.crear(jugador(" ", "", null, LocalDate.now().plusDays(1)), elos(5000, null, null), false));
        assertEquals(4, e.errores().size());
    }

    @Test
    void actualizaDatosYEloInicialSiNoHayPartidas() {
        Jugador j = service.crear(jugador("Luciana", "Bravo", null, null), elos(null, 1400, null), false);
        Jugador editado = new Jugador(j.id(), "Luciana", "Bravo", "1234", LocalDate.of(2017, 2, 2),
                Sexo.F, "Liga del Cauca", null, "3001234567", true);
        service.actualizar(editado, elos(null, 1463, 1300), false);

        JugadorConRatings jr = service.listarActivos().get(0);
        assertEquals("Liga del Cauca", jr.jugador().club());
        assertEquals(1463, jr.elo(Modalidad.RAPIDO));
        assertEquals(1300, jr.elo(Modalidad.BLITZ));
    }

    @Test
    void capitalizaYNormaliza() {
        assertEquals("María José", JugadorService.capitalizar("  maría  JOSÉ "));
        assertEquals("jose munoz", JugadorService.normalizar("  José  MUÑOZ"));
    }

    @Test
    void unJugadorSinTorneosSeEliminaConSuElo() {
        long id = service.crear(jugador("Ana", "Paz", "1", null), elos(null, null, null), false).id();
        assertTrue(service.sePuedeEliminar(id));

        service.eliminar(id);

        assertTrue(service.buscar(id).isEmpty());
    }

    @Test
    void desactivarYReactivarNoTocaLosDemasDatos() {
        long id = service.crear(jugador("Ana", "Paz", "1", LocalDate.of(2011, 3, 14)), elos(1700, null, null), false).id();

        service.cambiarActivo(id, false);
        assertTrue(service.listarActivos().isEmpty());
        assertEquals(1, service.listarTodos().size());

        service.cambiarActivo(id, true);
        JugadorConRatings j = service.buscar(id).orElseThrow();
        assertTrue(j.jugador().activo());
        assertEquals(LocalDate.of(2011, 3, 14), j.jugador().fechaNacimiento());
        assertEquals(1700, j.elo(Modalidad.CLASICO));
    }
}
