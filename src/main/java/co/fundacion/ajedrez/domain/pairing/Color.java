package co.fundacion.ajedrez.domain.pairing;

/** Color de las piezas en una partida. */
public enum Color {
    BLANCAS,
    NEGRAS;

    public Color contrario() {
        return this == BLANCAS ? NEGRAS : BLANCAS;
    }
}