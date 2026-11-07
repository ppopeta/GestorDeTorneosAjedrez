package co.fundacion.ajedrez.domain.model;

/** Cada modalidad lleva su propio Elo, como en FIDE. */
public enum Modalidad {
    CLASICO("Clásico"),
    RAPIDO("Rápido"),
    BLITZ("Blitz");

    private final String etiqueta;

    Modalidad(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
