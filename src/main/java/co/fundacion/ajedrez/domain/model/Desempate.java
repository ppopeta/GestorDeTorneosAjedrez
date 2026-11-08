package co.fundacion.ajedrez.domain.model;

/** Criterios de desempate. El cálculo de cada uno llega en el sprint 4. */
public enum Desempate {
    BUCHHOLZ_C1("Buchholz corte 1", "Bu-1"),
    BUCHHOLZ("Buchholz", "Bu"),
    SONNEBORN_BERGER("Sonneborn-Berger", "SB"),
    PROGRESIVO("Progresivo", "Prog"),
    ENCUENTRO_DIRECTO("Encuentro directo", "ED"),
    VICTORIAS("Número de victorias", "Vic");

    private final String etiqueta;
    private final String abreviatura;

    Desempate(String etiqueta, String abreviatura) {
        this.etiqueta = etiqueta;
        this.abreviatura = abreviatura;
    }

    public String abreviatura() {
        return abreviatura;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}