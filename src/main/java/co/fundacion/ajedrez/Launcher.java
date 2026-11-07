package co.fundacion.ajedrez;

/**
 * Punto de entrada real del programa.
 *
 * <p>Existe para poder ejecutar la app desde un .jar o desde el instalador sin que Java se queje de
 * "JavaFX runtime components are missing": la clase con {@code main} no debe extender
 * {@link javafx.application.Application}.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        App.main(args);
    }
}
