package co.fundacion.ajedrez.domain.elo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class EloCalculatorTest {

    private final EloCalculator calc = new EloCalculator(EloConfig.porDefecto());

    @Test
    void mismoEloEsperaMedioPunto() {
        assertEquals(0.5, calc.esperado(1500, 1500), 1e-9);
    }

    @Test
    void esperadoDeAmbosLadosSumaUno() {
        assertEquals(1.0, calc.esperado(1650, 1480) + calc.esperado(1480, 1650), 1e-9);
    }

    @Test
    void reglaDe400LimitaLaDiferencia() {
        // 1400 contra 2000 se calcula como si fuera contra 1800
        assertEquals(calc.esperado(1400, 1800), calc.esperado(1400, 2000), 1e-9);
        assertEquals(1.0 / 11.0, calc.esperado(1400, 2000), 1e-9);
    }

    @Test
    void sinReglaDe400NoLimita() {
        EloConfig sinRegla = new EloConfig(40, 20, 10, 30, 18, 2300, 2400, 600, 5, 2200, false);
        EloCalculator c = new EloCalculator(sinRegla);
        assertEquals(1.0 / (1.0 + Math.pow(10, 1.5)), c.esperado(1400, 2000), 1e-9);
    }

    @Test
    void ganarAUnIgualConK40Suma20() {
        assertEquals(20, calc.variacion(1500, List.of(new PartidaElo(1500, 1)), 40));
    }

    @Test
    void tablasConUnIgualNoCambia() {
        assertEquals(0, calc.variacion(1500, List.of(new PartidaElo(1500, 0.5)), 20));
    }

    @Test
    void torneoCompletoSumaTodasLasPartidas() {
        // 1500 juega 4 partidas: gana a 1500, empata con 1700, pierde con 1300 y gana a 1600 (2,5 puntos)
        List<PartidaElo> partidas = List.of(
                new PartidaElo(1500, 1),
                new PartidaElo(1700, 0.5),
                new PartidaElo(1300, 0),
                new PartidaElo(1600, 1));
        double esperado = 0.5 + 0.2402530733 + 0.7597469267 + 0.3599350001;
        assertEquals(esperado, calc.esperadoTotal(1500, partidas), 1e-6);
        // K=20 * (2.5 - 1.86) = 12.8 -> 13
        assertEquals(13, calc.variacion(1500, partidas, 20));
    }

    @Test
    void nadieBajaDelPiso() {
        assertEquals(600, calc.nuevoElo(610, List.of(new PartidaElo(610, 0), new PartidaElo(610, 0)), 40));
    }

    @Test
    void ratingInicialRequiereMinimoDePartidas() {
        assertNull(calc.ratingInicial(List.of(
                new PartidaElo(1400, 1), new PartidaElo(1400, 0), new PartidaElo(1400, 1), new PartidaElo(1400, 0))));
    }

    @Test
    void ratingInicialConCincuentaPorCientoEsElPromedioDeRivales() {
        List<PartidaElo> partidas = List.of(
                new PartidaElo(1300, 1), new PartidaElo(1500, 0), new PartidaElo(1400, 0.5),
                new PartidaElo(1450, 0.5), new PartidaElo(1350, 0.5), new PartidaElo(1400, 0.5));
        assertEquals(1400, calc.ratingInicial(partidas));
    }

    @Test
    void ratingInicialTieneTope() {
        List<PartidaElo> todasGanadas = List.of(
                new PartidaElo(2000, 1), new PartidaElo(2000, 1), new PartidaElo(2000, 1),
                new PartidaElo(2000, 1), new PartidaElo(2000, 1));
        assertEquals(2200, calc.ratingInicial(todasGanadas));
    }
}
