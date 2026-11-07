package co.fundacion.ajedrez.domain.elo;

/**
 * Una partida vista desde un jugador, para el cálculo de Elo.
 *
 * @param eloRival Elo del rival al inicio del torneo
 * @param puntos   1 victoria, 0.5 tablas, 0 derrota (byes e incomparecencias NO se incluyen)
 */
public record PartidaElo(int eloRival, double puntos) {

    public PartidaElo {
        if (puntos != 0 && puntos != 0.5 && puntos != 1) {
            throw new IllegalArgumentException("Puntos inválidos: " + puntos);
        }
    }
}
