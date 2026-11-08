package co.fundacion.ajedrez.domain.model;

/**
 * Resultado de una partida, visto desde las blancas.
 * {@code codigo} es lo que se guarda en la columna partida.resultado.
 */
public enum Resultado {
    GANAN_BLANCAS("1-0", "1-0", 1.0, true),
    TABLAS("1/2", "½-½", 0.5, true),
    GANAN_NEGRAS("0-1", "0-1", 0.0, true),
    /** Las negras no se presentaron: ganan blancas sin jugar. */
    INCOMPARECENCIA_NEGRAS("+-", "+ / −", 1.0, false),
    /** Las blancas no se presentaron: ganan negras sin jugar. */
    INCOMPARECENCIA_BLANCAS("-+", "− / +", 0.0, false),
    /** Ninguno se presentó: los dos pierden. */
    DOBLE_INCOMPARECENCIA("--", "− / −", 0.0, false),
    /** Descanso: el jugador no tiene rival en esta ronda. */
    BYE("BYE", "Bye", 1.0, false);

    private final String codigo;
    private final String etiqueta;
    private final double puntosBlancas;
    private final boolean cuentaParaElo;

    Resultado(String codigo, String etiqueta, double puntosBlancas, boolean cuentaParaElo) {
        this.codigo = codigo;
        this.etiqueta = etiqueta;
        this.puntosBlancas = puntosBlancas;
        this.cuentaParaElo = cuentaParaElo;
    }

    public String codigo() {
        return codigo;
    }

    /** Resultado "de ajedrez" de las blancas: 1, 0.5 o 0 (la puntuación del torneo se aplica aparte). */
    public double puntosBlancas() {
        return puntosBlancas;
    }

    /** Resultado "de ajedrez" de las negras. En doble incomparecencia ambos tienen 0. */
    public double puntosNegras() {
        return this == DOBLE_INCOMPARECENCIA || this == BYE ? 0.0 : 1.0 - puntosBlancas;
    }

    /** Solo las partidas jugadas sobre el tablero cuentan para el Elo. */
    public boolean cuentaParaElo() {
        return cuentaParaElo;
    }
    
    /** El mismo resultado visto desde el otro lado del tablero (cambia blancas por negras). */
    public Resultado invertido() {
        return switch (this) {
            case GANAN_BLANCAS -> GANAN_NEGRAS;
            case GANAN_NEGRAS -> GANAN_BLANCAS;
            case INCOMPARECENCIA_NEGRAS -> INCOMPARECENCIA_BLANCAS;
            case INCOMPARECENCIA_BLANCAS -> INCOMPARECENCIA_NEGRAS;
            default -> this; // tablas, doble incomparecencia y bye son simétricos
        };
    }

    public static Resultado desdeCodigo(String codigo) {
        if (codigo == null) {
            return null; // partida pendiente
        }
        for (Resultado r : values()) {
            if (r.codigo.equals(codigo)) {
                return r;
            }
        }
        throw new IllegalArgumentException("Resultado desconocido: " + codigo);
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}