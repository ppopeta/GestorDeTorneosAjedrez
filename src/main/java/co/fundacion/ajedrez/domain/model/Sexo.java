package co.fundacion.ajedrez.domain.model;

public enum Sexo {
    M("Masculino"),
    F("Femenino");

    private final String etiqueta;

    Sexo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
