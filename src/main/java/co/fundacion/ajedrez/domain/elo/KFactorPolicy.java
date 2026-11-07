package co.fundacion.ajedrez.domain.elo;

/** Decide el factor K de un jugador según la configuración. */
public final class KFactorPolicy {

    private final EloConfig config;

    public KFactorPolicy(EloConfig config) {
        this.config = config;
    }

    /**
     * @param eloActual       Elo al inicio del torneo
     * @param eloMaximo       mejor Elo alcanzado (puede ser null: se toma el actual)
     * @param partidasJugadas partidas valederas acumuladas antes del torneo
     * @param edad            edad del jugador, o null si no se conoce (se trata como adulto)
     */
    public int k(int eloActual, Integer eloMaximo, int partidasJugadas, Integer edad) {
        int maximo = eloMaximo == null ? eloActual : Math.max(eloMaximo, eloActual);
        if (maximo >= config.umbralElite()) {
            return config.kElite();
        }
        if (partidasJugadas < config.partidasNuevo()) {
            return config.kNuevo();
        }
        boolean juvenil = edad != null && edad < config.edadJuvenil();
        if (juvenil && eloActual < config.eloTopeJuvenil()) {
            return config.kNuevo();
        }
        return config.kGeneral();
    }
}
