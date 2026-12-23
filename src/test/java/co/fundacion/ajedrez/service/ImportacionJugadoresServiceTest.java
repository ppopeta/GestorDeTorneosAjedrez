package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Sexo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.JugadorRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImportacionJugadoresServiceTest {

    private static final String ENCABEZADO =
            "nombres;apellidos;documento;fecha_nacimiento;sexo;club;fide_id;telefono;elo_fide_clasico;elo_fide_rapido;elo_fide_blitz\n";

    @TempDir
    Path tmp;

    private JugadorService jugadores;
    private ImportacionJugadoresService importacion;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        jugadores = new JugadorService(new JugadorRepository(db), EloConfig.porDefecto());
        importacion = new ImportacionJugadoresService(jugadores);
    }

    private ResultadoImportacion importar(String csv) {
        return importacion.importar(csv.getBytes(StandardCharsets.UTF_8));
    }

    private JugadorConRatings unico() {
        List<JugadorConRatings> todos = jugadores.listarTodos();
        assertEquals(1, todos.size());
        return todos.get(0);
    }

    @Test
    void importaUnJugadorConTodosSusDatos() {
        ResultadoImportacion r = importar(ENCABEZADO
                + "santiago;RÍOS caicedo;1061987654;02/08/2009;m;Colegio INEM;4401234;3001234567;1744;1690;\n");

        assertEquals(1, r.importados());
        JugadorConRatings j = unico();
        assertEquals("Santiago", j.jugador().nombres()); // se capitaliza como al crear a mano
        assertEquals(LocalDate.of(2009, 8, 2), j.jugador().fechaNacimiento());
        assertEquals(Sexo.M, j.jugador().sexo());
        assertEquals(1744, j.elo(Modalidad.CLASICO));
        assertEquals(1690, j.elo(Modalidad.RAPIDO));
        assertEquals(1600, j.elo(Modalidad.BLITZ)); // sin Elo FIDE → Elo inicial
    }

    @Test
    void soloNombresYApellidosSonObligatorios() {
        ResultadoImportacion r = importar("nombres;apellidos\nAna;Paz\n");

        assertEquals(1, r.importados());
        assertEquals(1600, unico().elo(Modalidad.CLASICO));
    }

    @Test
    void lasFilasConErroresSeListanYLasBuenasEntranIgual() {
        ResultadoImportacion r = importar(ENCABEZADO
                + "Ana;Paz;;2011-03-14;F;;;;;;\n"
                + ";Sin nombre;;;;;;;;;\n"
                + "Beto;Ruiz;;31/02/2010;X;;;;mil;;\n"
                + "\n");

        assertEquals(1, r.importados());
        assertEquals(2, r.conErrores().size());
        assertEquals(3, r.conErrores().get(0).fila());
        assertTrue(r.conErrores().get(0).motivo().contains("nombres"));
        ResultadoImportacion.FilaOmitida beto = r.conErrores().get(1);
        assertEquals(4, beto.fila());
        assertEquals("Beto Ruiz", beto.nombre());
        assertTrue(beto.motivo().contains("31/02/2010"));
        assertTrue(beto.motivo().contains("«X»"));
        assertTrue(beto.motivo().contains("«mil»"));
    }

    @Test
    void losQueYaExistenSeSaltanSinTocarlos() {
        importar(ENCABEZADO + "Ana;Paz;123;;;Club A;;;;;\n");

        ResultadoImportacion r = importar(ENCABEZADO
                + "Ana María;Otra;123;;;;;;;;\n"   // mismo documento
                + "ana;PAZ;;;;Club B;;;;;\n"        // mismo nombre
                + "Carla;Díaz;;;;;;;;;\n"
                + "Carla;Díaz;;;;;;;;;\n");         // repetida dentro del archivo

        assertEquals(1, r.importados());
        assertEquals(3, r.repetidos().size());
        assertTrue(r.repetidos().get(0).motivo().contains("mismo documento"));
        assertEquals(5, r.repetidos().get(2).fila());
        assertEquals(2, jugadores.listarTodos().size());
        assertTrue(jugadores.listarTodos().stream()
                .anyMatch(j -> "Club A".equals(j.jugador().club()))); // no se sobrescribió
    }

    @Test
    void avisaLasColumnasQueNoConoce() {
        ResultadoImportacion r = importar("nombres;apellidos;correo\nAna;Paz;ana@x.co\n");

        assertEquals(List.of("correo"), r.columnasIgnoradas());
    }

    @Test
    void sinLasColumnasObligatoriasNoImportaNada() {
        assertThrows(ValidacionException.class, () -> importar("nombre completo;club\nAna Paz;X\n"));
    }

    @Test
    void laPlantillaTraeElEncabezadoQueSeEspera() {
        String plantilla = LectorCsv.decodificar(ImportacionJugadoresService.plantilla());

        assertEquals(ENCABEZADO.trim().replace(";club;", ";club;nivel;"), plantilla.trim()); // 1.1.0: + nivel
        assertEquals(0, importacion.importar(ImportacionJugadoresService.plantilla()).importados());
    }

    @Test
    void laColumnaNivelEsOpcionalYSeGuarda() {
        importar("nombres;apellidos;nivel\nAna;Paz;B\nBeto;Ríos;\n");

        assertEquals("B", jugadores.listarTodos().stream().filter(j -> "Ana".equals(j.jugador().nombres()))
                .findFirst().orElseThrow().jugador().nivel());
        assertEquals(null, jugadores.listarTodos().stream().filter(j -> "Beto".equals(j.jugador().nombres()))
                .findFirst().orElseThrow().jugador().nivel());
    }
}
