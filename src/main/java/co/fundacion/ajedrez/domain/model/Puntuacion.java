package co.fundacion.ajedrez.domain.model;

/**
 * Puntos que da cada resultado en la clasificación.
 * Ojo: el Elo SIEMPRE se calcula con 1 / 0,5 / 0, sin importar esta puntuación.
 */
public record Puntuacion(double victoria, double tablas, double derrota, double bye) {

    /** Ajedrez tradicional: 1 · ½ · 0. */
    public static final Puntuacion CLASICA = new Puntuacion(1, 0.5, 0, 1);

    /** Para niños: 3 · 2 · 1, nadie termina con 0 puntos. El bye vale como victoria. */
    public static final Puntuacion INFANTIL = new Puntuacion(3, 2, 1, 3);

    public Puntuacion {
        if (!(victoria > tablas && tablas > derrota)) {
            throw new IllegalArgumentException("Debe cumplirse victoria > tablas > derrota");
        }
        if (derrota < 0) {
            throw new IllegalArgumentException("Los puntos no pueden ser negativos");
        }
    }

    /**
     * Convierte un resultado "de ajedrez" (1, 0.5 o 0) a los puntos de este torneo.
     * Ejemplo con INFANTIL: puntosPor(0.5) = 2.
     */
    public double puntosPor(double resultadoAjedrez) {
        if (resultadoAjedrez == 1) {
            return victoria;
        }
        if (resultadoAjedrez == 0.5) {
            return tablas;
        }
        if (resultadoAjedrez == 0) {
            return derrota;
        }
        throw new IllegalArgumentException("Resultado inválido: " + resultadoAjedrez);
    }

    public String nombre() {
        if (this.equals(CLASICA)) {
            return "Clásica (1 · ½ · 0)";
        }
        if (this.equals(INFANTIL)) {
            return "Infantil (3 · 2 · 1)";
        }
        return "Personalizada";
    }
}