package co.fundacion.ajedrez.infra;

/** Error al leer o escribir en la base de datos. */
public class DatosException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DatosException(String mensaje, Throwable causa) {
        super(mensaje + ": " + causa.getMessage(), causa);
    }
}
