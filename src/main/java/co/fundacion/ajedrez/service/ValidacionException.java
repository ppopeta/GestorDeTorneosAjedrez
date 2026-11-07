package co.fundacion.ajedrez.service;

import java.util.List;

/** Datos inválidos ingresados por el usuario. Los mensajes se muestran tal cual en pantalla. */
public class ValidacionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<String> errores;

    public ValidacionException(List<String> errores) {
        super(String.join("\n", errores));
        this.errores = List.copyOf(errores);
    }

    public List<String> errores() {
        return errores;
    }
}
