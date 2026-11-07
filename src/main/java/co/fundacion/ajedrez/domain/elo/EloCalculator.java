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

    /**
     * Elo inicial de un jugador sin rating, por rendimiento: promedio de los rivales + diferencia según el
     * porcentaje obtenido. Devuelve null si aún no tiene suficientes partidas contra rivales con rating.
     *
     * <p>Aproximación continua de la tabla FIDE (dp = -400·log10(1/p - 1), limitado a ±800).
     */
    public Integer ratingInicial(List<PartidaElo> partidasContraRated) {
        int n = partidasContraRated.size();
        if (n < config.partidasRatingInicial()) {
            return null;
        }
        double promedioRivales = partidasContraRated.stream().mapToInt(PartidaElo::eloRival).average().orElse(0);
        double porcentaje = partidasContraRated.stream().mapToDouble(PartidaElo::puntos).sum() / n;
        double dp;
        if (porcentaje >= 1) {
            dp = 800;
        } else if (porcentaje <= 0) {
            dp = -800;
        } else {
            dp = Math.max(-800, Math.min(800, -400 * Math.log10(1 / porcentaje - 1)));
        }
        long inicial = Math.round(promedioRivales + dp);
        return (int) Math.max(config.piso(), Math.min(config.ratingInicialMaximo(), inicial));
    }
}
