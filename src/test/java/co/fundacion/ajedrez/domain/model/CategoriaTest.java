package co.fundacion.ajedrez.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CategoriaTest {

    @Test
    void seCuentaLaEdadAlUnoDeEnero() {
        // Cumple 12 en junio de 2026: el 1 de enero de 2026 tenía 11 -> Sub-12 todo el año
        assertEquals(Categoria.SUB_12, Categoria.de(LocalDate.of(2014, 6, 15), 2026));
    }

    @Test
    void quienCumpleElUnoDeEneroYaSubeDeCategoria() {
        assertEquals(Categoria.SUB_14, Categoria.de(LocalDate.of(2014, 1, 1), 2026));
    }

    @Test
    void ninosPequenos() {
        assertEquals(Categoria.SUB_8, Categoria.de(LocalDate.of(2020, 3, 1), 2026));
        assertEquals(Categoria.SUB_10, Categoria.de(LocalDate.of(2017, 3, 1), 2026));
    }

    @Test
    void adultos() {
        assertEquals(Categoria.MAYORES, Categoria.de(LocalDate.of(1990, 3, 1), 2026));
    }

    @Test
    void sinFecha() {
        assertEquals(Categoria.SIN_DATO, Categoria.de(null, 2026));
    }
}
