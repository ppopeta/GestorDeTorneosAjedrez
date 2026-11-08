package co.fundacion.ajedrez.domain.model;

/** Ciclo de vida: BORRADOR → EN_CURSO → FINALIZADO → ELO_APLICADO. */
public enum EstadoTorneo {
    BORRADOR("Borrador"),
    EN_CURSO("En curso"),
    FINALIZADO("Finalizado"),
    ELO_APLICADO("Elo aplicado");

    private final String etiqueta;

    EstadoTorneo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** Solo en borrador se pueden cambiar sistema, rondas y puntuación. */
    public boolean editable() {
        return this == BORRADOR;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}