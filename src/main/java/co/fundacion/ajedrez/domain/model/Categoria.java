package co.fundacion.ajedrez.domain.model;

import java.time.LocalDate;
import java.time.Period;

/**
 * Categoría por edad. Se usa el criterio FIDE: un jugador es "Sub-X" si NO ha cumplido X años
 * el 1 de enero del año de referencia (normalmente, el año del torneo).
 */
public enum Categoria {
    SUB_8("Sub-8", 8),
    SUB_10("Sub-10", 10),
    SUB_12("Sub-12", 12),
    SUB_14("Sub-14", 14),
    SUB_16("Sub-16", 16),
    SUB_18("Sub-18", 18),
    MAYORES("Mayores", Integer.MAX_VALUE),
    SIN_DATO("—", 0);

    private final String etiqueta;
    private final int limite;

    Categoria(String etiqueta, int limite) {
        this.etiqueta = etiqueta;
        this.limite = limite;
    }

    public static Categoria de(LocalDate fechaNacimiento, int anioReferencia) {
        if (fechaNacimiento == null) {
            return SIN_DATO;
        }
        int edadAlUnoDeEnero = Period.between(fechaNacimiento, LocalDate.of(anioReferencia, 1, 1)).getYears();
        for (Categoria c : values()) {
            if (c != SIN_DATO && edadAlUnoDeEnero < c.limite) {
                return c;
            }
        }
        return MAYORES;
    }

    public static Categoria de(LocalDate fechaNacimiento) {
        return de(fechaNacimiento, LocalDate.now().getYear());
    }

    public String etiqueta() {
        return etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
