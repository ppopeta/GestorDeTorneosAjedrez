package co.fundacion.ajedrez.ui;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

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

    public static String oGuion(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }
}
