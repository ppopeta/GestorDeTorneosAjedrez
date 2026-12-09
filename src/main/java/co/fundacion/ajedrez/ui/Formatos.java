package co.fundacion.ajedrez.ui;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Cómo se muestran los datos en pantalla. */
public final class Formatos {

    public static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Formatos() {
    }

    public static String elo(Integer elo) {
        return elo == null ? "Sin rating" : String.valueOf(elo);
    }

    public static String fecha(LocalDate fecha) {
        return fecha == null ? "" : FECHA.format(fecha);
    }
    /** Puntos de ajedrez: 2.5 → "2½", 3.0 → "3", 0.5 → "½". Si no es múltiplo de ½: 2.25 → "2,25". */
    public static String puntos(double p) {
        if (p * 2 != Math.floor(p * 2)) {
            return String.format(Locale.forLanguageTag("es-CO"), "%.2f", p);
        }
        long entero = (long) Math.floor(p);
        if (p - entero == 0) {
            return Long.toString(entero);
        }
        return entero == 0 ? "½" : entero + "½";
    }

    public static String oGuion(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }
}
