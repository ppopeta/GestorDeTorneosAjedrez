package co.fundacion.ajedrez.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatosTest {

    @Test
    void puntosConMedios() {
        assertEquals("0", Formatos.puntos(0));
        assertEquals("½", Formatos.puntos(0.5));
        assertEquals("3", Formatos.puntos(3.0));
        assertEquals("2½", Formatos.puntos(2.5));
        assertEquals("2,25", Formatos.puntos(2.25)); // Sonneborn-Berger puede tener cuartos
    }
}