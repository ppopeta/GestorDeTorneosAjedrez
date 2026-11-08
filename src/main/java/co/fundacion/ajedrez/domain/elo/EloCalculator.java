package co.fundacion.ajedrez.domain.elo;

import java.util.List;

/**
 * Cálculo de Elo por torneo (fórmula FIDE).
 *
 * <pre>
 *   esperado = 1 / (1 + 10^((Rrival - Rpropio) / 400))
 *   cambio   = K * Σ (puntos - esperado)
 * </pre>
 *
 * Clase sin estado y sin dependencias de base de datos ni de JavaFX: se prueba sola.
 */
public final class EloCalculator {

    private final EloConfig config;

    public EloCalculator(EloConfig config) {
        this.config = config;
    }

    /** Puntuación esperada (0 a 1) de {@code propio} contra {@code rival}. */
    public double esperado(int propio, int rival) {
        int diferencia = rival - propio;
        if (config.reglaDe400()) {
            diferencia = Math.max(-400, Math.min(400, diferencia));
        }
        return 1.0 / (1.0 + Math.pow(10, diferencia / 400.0));
    }

    /** Suma de puntuaciones esperadas en todas las partidas. */
    public double esperadoTotal(int propio, List<PartidaElo> partidas) {
        double total = 0;
        for (PartidaElo p : partidas) {
            total += esperado(propio, p.eloRival());
        }
        return total;
    }

    /** Cambio de Elo redondeado (puede ser negativo). */
    public int variacion(int propio, List<PartidaElo> partidas, int k) {
        double puntos = partidas.stream().mapToDouble(PartidaElo::puntos).sum();
        return (int) Math.round(k * (puntos - esperadoTotal(propio, partidas)));
    }

    /** Elo después del torneo, respetando el piso. */
    public int nuevoElo(int propio, List<PartidaElo> partidas, int k) {
        return Math.max(config.piso(), propio + variacion(propio, partidas, k));
    }
}
