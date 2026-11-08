package co.fundacion.ajedrez.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PuntuacionTest {

    @Test
    void infantilDa3_2_1() {
        assertEquals(3, Puntuacion.INFANTIL.puntosPor(1));
        assertEquals(2, Puntuacion.INFANTIL.puntosPor(0.5));
        assertEquals(1, Puntuacion.INFANTIL.puntosPor(0));
    }

    @Test
    void clasicaDa1_medio_0() {
        assertEquals(0.5, Puntuacion.CLASICA.puntosPor(0.5));
    }

    @Test
    void rechazaPuntuacionesSinSentido() {
        assertThrows(IllegalArgumentException.class, () -> new Puntuacion(1, 1, 0, 1));
    }

    @Test
    void roundRobinCalculaRondas() {
        assertEquals(7, SistemaJuego.ROUND_ROBIN.rondasRoundRobin(8));
        assertEquals(7, SistemaJuego.ROUND_ROBIN.rondasRoundRobin(7));
        assertEquals(7, SistemaJuego.DOBLE_ROUND_ROBIN.rondasRoundRobin(8));
    }

    @Test
    void losSistemasDoblesJueganDosPartidasPorRonda() {
        assertEquals(1, SistemaJuego.SUIZO.partidasPorRonda());
        assertEquals(1, SistemaJuego.ROUND_ROBIN.partidasPorRonda());
        assertEquals(2, SistemaJuego.DOBLE_SUIZO.partidasPorRonda());
        assertEquals(2, SistemaJuego.DOBLE_ROUND_ROBIN.partidasPorRonda());
    }
}