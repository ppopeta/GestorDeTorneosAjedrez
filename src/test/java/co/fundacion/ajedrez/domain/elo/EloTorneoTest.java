package co.fundacion.ajedrez.domain.elo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Resultado;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EloTorneoTest {

    private static final EloConfig FUNDACION = EloConfig.porDefecto();

    private static Partida p(int ronda, long blancas, Long negras, Resultado r) {
        return new Partida(ronda * 100L, ronda, ronda, 1, 1, blancas, negras, r);
    }

    /** Elo al inicio, en orden: elos(1, 1600, 2, 1700) → {1=1600, 2=1700}. */
    private static Map<Long, Integer> elos(Object... idYElo) {
        Map<Long, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < idYElo.length; i += 2) {
            m.put(((Number) idYElo[i]).longValue(), (Integer) idYElo[i + 1]);
        }
        return m;
    }

    private static CambioElo de(List<CambioElo> cambios, long id) {
        return cambios.stream().filter(c -> c.jugadorId() == id).findFirst().orElseThrow();
    }

    @Test
    void elDeMenosEloGanaYSubeLoMismoQueBajaElOtro() {
        // 1600 le gana a 1700: esperaba 0,36 y sacó 1 → 40 × 0,64 = +25,6 → +26
        List<CambioElo> c = EloTorneo.calcular(elos(1, 1600, 2, 1700),
                List.of(p(1, 1, 2L, Resultado.GANAN_BLANCAS)), FUNDACION);
        assertEquals(1626, de(c, 1).eloDespues());
        assertEquals(1674, de(c, 2).eloDespues());
        assertEquals(0.36, de(c, 1).esperado(), 0.005);
        assertEquals(40, de(c, 1).k());
    }

    @Test
    void elKDependeDelEloAlInicio() {
        // Tablas entre 1850 (K 20) y 2050 (K 10): el de menos Elo sube, el de más baja
        List<CambioElo> c = EloTorneo.calcular(elos(1, 1850, 2, 2050),
                List.of(p(1, 1, 2L, Resultado.TABLAS)), FUNDACION);
        assertEquals(20, de(c, 1).k());
        assertEquals(10, de(c, 2).k());
        assertEquals(1855, de(c, 1).eloDespues()); // 20 × (0,5 − 0,24) = +5,2 → +5
        assertEquals(2047, de(c, 2).eloDespues()); // 10 × (0,5 − 0,76) = −2,6 → −3
    }

    @Test
    void reglaDe400UnaDiferenciaMayorCuentaComo400() {
        // 2200 contra 1500 (700 de diferencia): se calcula como si fueran 400 → esperado 0,91
        List<CambioElo> c = EloTorneo.calcular(elos(1, 2200, 2, 1500),
                List.of(p(1, 1, 2L, Resultado.GANAN_BLANCAS)), FUNDACION);
        assertEquals(0.909, de(c, 1).esperado(), 0.001);
        assertEquals(2201, de(c, 1).eloDespues()); // 10 × 0,09 = +0,9 → +1
    }

    @Test
    void nadieBajaDelPiso() {
        // 610 pierde contra otro 610: 40 × (0 − 0,5) = −20 → quedaría en 590, pero el piso es 600
        List<CambioElo> c = EloTorneo.calcular(elos(1, 610, 2, 610),
                List.of(p(1, 1, 2L, Resultado.GANAN_NEGRAS)), FUNDACION);
        assertEquals(600, de(c, 1).eloDespues());
        assertEquals(-10, de(c, 1).variacion());
    }

    @Test
    void elCambioSeCalculaConElEloDelInicioYSeRedondeaAlFinal() {
        // 1600 juega 3 partidas contra 1600: gana, gana, tablas → 40 × (2,5 − 1,5) = +40
        List<CambioElo> c = EloTorneo.calcular(elos(1, 1600, 2, 1600, 3, 1600, 4, 1600),
                List.of(p(1, 1, 2L, Resultado.GANAN_BLANCAS),
                        p(2, 3, 1L, Resultado.GANAN_NEGRAS),
                        p(3, 1, 4L, Resultado.TABLAS)), FUNDACION);
        assertEquals(3, de(c, 1).partidas());
        assertEquals(2.5, de(c, 1).puntos());
        assertEquals(1640, de(c, 1).eloDespues());
    }

    @Test
    void byesEIncomparecenciasNoCuentan() {
        List<CambioElo> c = EloTorneo.calcular(elos(1, 1600, 2, 1600, 3, 1600),
                List.of(p(1, 1, null, Resultado.BYE),
                        p(2, 1, 2L, Resultado.INCOMPARECENCIA_NEGRAS),
                        p(3, 3, 1L, null)), FUNDACION); // pendiente
        assertEquals(0, de(c, 1).partidas());
        assertEquals(1600, de(c, 1).eloDespues());
        assertEquals(1600, de(c, 2).eloDespues()); // no se presentó, pero no pierde Elo
    }

    @Test
    void enLosDoblesCuentanLaIdaYLaVuelta() {
        // Ida: gana 1. Vuelta: gana 2. Mismo Elo → se compensa
        List<CambioElo> c = EloTorneo.calcular(elos(1, 1600, 2, 1600),
                List.of(new Partida(1, 1, 1, 1, 1, 1, 2L, Resultado.GANAN_BLANCAS),
                        new Partida(2, 1, 1, 1, 2, 2, 1L, Resultado.GANAN_BLANCAS)), FUNDACION);
        assertEquals(2, de(c, 1).partidas());
        assertEquals(1600, de(c, 1).eloDespues());
    }

    @Test
    void sinEloSeUsaElInicialDeLaFundacion() {
        List<CambioElo> c = EloTorneo.calcular(elos(1, null, 2, 1600),
                List.of(p(1, 1, 2L, Resultado.TABLAS)), FUNDACION);
        assertEquals(1600, de(c, 1).eloAntes());
        assertEquals(1600, de(c, 1).eloDespues());
    }
}