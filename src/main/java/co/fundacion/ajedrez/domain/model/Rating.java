package co.fundacion.ajedrez.domain.model;

/**
 * Elo de un jugador en una modalidad.
 *
 * @param elo             null = sin rating
 * @param partidasJugadas partidas valederas acumuladas (decide el factor K)
 * @param eloMaximo       mejor Elo alcanzado (decide si se usa K = 10)
 */
public record Rating(Modalidad modalidad, Integer elo, int partidasJugadas, Integer eloMaximo) {

    public static Rating sinRating(Modalidad modalidad) {
        return new Rating(modalidad, null, 0, null);
    }

    public static Rating inicial(Modalidad modalidad, Integer elo) {
        return new Rating(modalidad, elo, 0, elo);
    }

    public boolean tieneRating() {
        return elo != null;
    }
}
