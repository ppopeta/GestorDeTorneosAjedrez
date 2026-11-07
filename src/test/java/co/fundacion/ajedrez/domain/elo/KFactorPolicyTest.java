package co.fundacion.ajedrez.domain.elo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KFactorPolicyTest {

    private final KFactorPolicy policy = new KFactorPolicy(EloConfig.porDefecto());

    @Test
    void jugadorNuevoUsaK40() {
        assertEquals(40, policy.k(1500, 1500, 12, 30));
    }

    @Test
    void juvenilPorDebajoDe2300UsaK40() {
        assertEquals(40, policy.k(1800, 1820, 120, 15));
    }

    @Test
    void juvenilQueLlegoA2300UsaK20() {
        assertEquals(20, policy.k(2310, 2310, 120, 16));
    }

    @Test
    void adultoConExperienciaUsaK20() {
        assertEquals(20, policy.k(1800, 1850, 200, 35));
    }

    @Test
    void sinEdadConocidaSeTrataComoAdulto() {
        assertEquals(20, policy.k(1600, 1600, 80, null));
    }

    @Test
    void quienAlgunaVezLlegoA2400UsaK10() {
        assertEquals(10, policy.k(2350, 2405, 300, 40));
    }
}
