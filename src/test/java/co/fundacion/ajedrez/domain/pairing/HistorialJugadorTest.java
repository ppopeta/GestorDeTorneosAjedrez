package co.fundacion.ajedrez.domain.pairing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Resultado;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HistorialJugadorTest {

    private static final List<Long> OCHO = List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);

    /** Atajo para escribir partidas: ronda, mesa, blancas, negras (null = bye), resultado. */
    private static Partida p(int ronda, int mesa, long blancas, Long negras, Resultado r) {
        return new Partida(ronda * 100L + mesa, ronda, ronda, mesa, 1, blancas, negras, r);
    }

    /** La ronda 1 del ejercicio: ganan todos los favoritos. */
    private static final List<Partida> RONDA_1 = List.of(
            p(1, 1, 1, 5L, Resultado.GANAN_BLANCAS),
            p(1, 2, 6, 2L, Resultado.GANAN_NEGRAS),
            p(1, 3, 3, 7L, Resultado.GANAN_BLANCAS),
            p(1, 4, 8, 4L, Resultado.GANAN_NEGRAS));

    @Test
    void ejercicioDeLaRonda2PuntosRivalesYColorDebido() {
        Map<Long, HistorialJugador> h = HistorialJugador.calcular(OCHO, RONDA_1, Puntuacion.CLASICA);

        assertEquals(1.0, h.get(1L).puntos());
        assertEquals(0.0, h.get(5L).puntos());
        assertTrue(h.get(1L).yaJugoCon(5));
        assertTrue(h.get(5L).yaJugoCon(1));
        assertFalse(h.get(1L).yaJugoCon(3));

        // 1 y 3 llevaron blancas → merecen negras; 2 y 4 llevaron negras → merecen blancas
        assertEquals(Color.NEGRAS, h.get(1L).colorDebido());
        assertEquals(Color.NEGRAS, h.get(3L).colorDebido());
        assertEquals(Color.BLANCAS, h.get(2L).colorDebido());
        assertEquals(Color.BLANCAS, h.get(4L).colorDebido());
    }

    @Test
    void conPuntuacionInfantilGanar3EmpatarDosPerder1() {
        List<Partida> partidas = List.of(
                p(1, 1, 1, 2L, Resultado.GANAN_BLANCAS),
                p(1, 2, 3, 4L, Resultado.TABLAS));
        Map<Long, HistorialJugador> h = HistorialJugador.calcular(List.of(1L, 2L, 3L, 4L), partidas, Puntuacion.INFANTIL);
        assertEquals(3.0, h.get(1L).puntos());
        assertEquals(1.0, h.get(2L).puntos());
        assertEquals(2.0, h.get(3L).puntos());
        assertEquals(2.0, h.get(4L).puntos());
    }

    @Test
    void elByeDaSusPuntosYQuedaAnotadoPeroNoEsColor() {
        List<Partida> partidas = List.of(p(1, 2, 3, null, Resultado.BYE));
        HistorialJugador tres = HistorialJugador.calcular(List.of(3L), partidas, Puntuacion.INFANTIL).get(3L);
        assertTrue(tres.tuvoBye());
        assertEquals(3.0, tres.puntos());
        assertTrue(tres.colores().isEmpty());
        assertNull(tres.colorDebido()); // como no ha jugado, su color lo decidirá el emparejador
    }

    @Test
    void unaIncomparecenciaNoCuentaComoPartidaJugada() {
        List<Partida> partidas = List.of(p(1, 1, 1, 2L, Resultado.INCOMPARECENCIA_NEGRAS));
        Map<Long, HistorialJugador> h = HistorialJugador.calcular(List.of(1L, 2L), partidas, Puntuacion.INFANTIL);
        assertEquals(3.0, h.get(1L).puntos());
        assertEquals(0.0, h.get(2L).puntos()); // no vino: no suma ni el punto de "perder"
        assertFalse(h.get(1L).yaJugoCon(2));   // se pueden volver a emparejar
        assertTrue(h.get(1L).colores().isEmpty());
    }

    @Test
    void lasPartidasPendientesSeIgnoran() {
        List<Partida> partidas = List.of(p(1, 1, 1, 2L, null));
        HistorialJugador uno = HistorialJugador.calcular(List.of(1L, 2L), partidas, Puntuacion.CLASICA).get(1L);
        assertEquals(0.0, uno.puntos());
        assertFalse(uno.yaJugoCon(2));
    }

    @Test
    void siLlevaMasBlancasMereceNegrasAunqueLaUltimaFueraNegra() {
        List<Partida> partidas = List.of(
                p(1, 1, 1, 2L, Resultado.TABLAS),   // 1: blancas
                p(2, 1, 1, 3L, Resultado.TABLAS),   // 1: blancas
                p(3, 1, 4, 1L, Resultado.TABLAS));  // 1: negras → B, B, N: lleva una blanca de más
        HistorialJugador uno = HistorialJugador.calcular(List.of(1L, 2L, 3L, 4L), partidas, Puntuacion.CLASICA).get(1L);
        assertEquals(List.of(Color.BLANCAS, Color.BLANCAS, Color.NEGRAS), uno.colores());
        assertEquals(1, uno.diferenciaColores());
        assertEquals(Color.NEGRAS, uno.colorDebido());
    }
    @Test
    void reglasAbsolutasNiTresSeguidasNiMasDeDosDeDiferencia() {
        List<Partida> partidas = List.of(
                p(1, 1, 1, 2L, Resultado.TABLAS),   // 1: B(lancas)
                p(2, 1, 1, 3L, Resultado.TABLAS),   // 1: B
                p(3, 1, 4, 1L, Resultado.TABLAS),   // 1: N(egras)
                p(4, 1, 1, 5L, Resultado.TABLAS));  // 1: B → B, B, N, B: diferencia +2
        Map<Long, HistorialJugador> h = HistorialJugador.calcular(List.of(1L, 2L, 3L, 4L, 5L), partidas,
                Puntuacion.CLASICA);
        assertFalse(h.get(1L).puedeLlevar(Color.BLANCAS)); // quedaría +3
        assertTrue(h.get(1L).puedeLlevar(Color.NEGRAS));

        // El 2 llevó negras una vez: puede llevar cualquiera
        assertTrue(h.get(2L).puedeLlevar(Color.BLANCAS));
        assertTrue(h.get(2L).puedeLlevar(Color.NEGRAS));
    }

    @Test
    void dosSeguidasDelMismoColorObliganAlContrario() {
        List<Partida> partidas = List.of(
                p(1, 1, 2, 1L, Resultado.TABLAS),   // 1: negras
                p(2, 1, 3, 1L, Resultado.TABLAS));  // 1: negras
        HistorialJugador uno = HistorialJugador.calcular(List.of(1L, 2L, 3L), partidas, Puntuacion.CLASICA).get(1L);
        assertFalse(uno.puedeLlevar(Color.NEGRAS));
        assertTrue(uno.puedeLlevar(Color.BLANCAS));
    }
    @Test
    void enLosSistemasDoblesCadaRondaSumaLasDosPartidas() {
        // Ronda 1 de un doble: mesa 1 ida (1 blancas) y vuelta (2 blancas); el 3 descansa (bye doble)
        List<Partida> partidas = List.of(
                new Partida(1, 1, 1, 1, 1, 1, 2L, Resultado.GANAN_BLANCAS), // ida: gana 1
                new Partida(2, 1, 1, 1, 2, 2, 1L, Resultado.TABLAS),        // vuelta: tablas
                new Partida(3, 1, 1, 2, 1, 3, null, Resultado.BYE),
                new Partida(4, 1, 1, 2, 2, 3, null, Resultado.BYE));
        Map<Long, HistorialJugador> h = HistorialJugador.calcular(List.of(1L, 2L, 3L), partidas, Puntuacion.INFANTIL);
        assertEquals(5.0, h.get(1L).puntos()); // 3 + 2
        assertEquals(3.0, h.get(2L).puntos()); // 1 + 2
        assertEquals(6.0, h.get(3L).puntos()); // el bye vale por las dos: 3 + 3
        assertEquals(List.of(Color.BLANCAS, Color.NEGRAS), h.get(1L).colores());
        assertEquals(0, h.get(1L).diferenciaColores()); // en un doble los colores siempre quedan parejos
    }
}