package co.fundacion.ajedrez.domain.elo;

/**
 * Factor K según el Elo del jugador al inicio del torneo:
 * 40 por debajo de 1800, 20 de 1800 a 1999 y 10 desde 2000 (valores por defecto).
 */
public final class KFactorPolicy {

    private final EloConfig config;

    public KFactorPolicy(EloConfig config) {
        this.config = config;
    }

    public int k(int eloAlInicioDelTorneo) {
        if (eloAlInicioDelTorneo >= config.umbralAlto()) {
            return config.kAlto();
        }
        if (eloAlInicioDelTorneo >= config.umbralMedio()) {
            return config.kMedio();
        }
        return config.kBajo();
    }
}
