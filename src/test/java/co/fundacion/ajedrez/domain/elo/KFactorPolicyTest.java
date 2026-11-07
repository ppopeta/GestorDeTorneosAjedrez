package co.fundacion.ajedrez.domain.elo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KFactorPolicyTest {

    private final KFactorPolicy policy = new KFactorPolicy(EloConfig.porDefecto());

    @Test
    void pordebajoDe1800UsaK40() {
        assertEquals(40, policy.k(1600));
        assertEquals(40, policy.k(1799));
    }

    @Test
    void desde1800HastaAntesDe2000UsaK20() {
        assertEquals(20, policy.k(1800));
        assertEquals(20, policy.k(1999));
    }

    @Test
    void desde2000UsaK10() {
        assertEquals(10, policy.k(2000));
        assertEquals(10, policy.k(2350));
    }
}
