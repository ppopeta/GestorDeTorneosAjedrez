package co.fundacion.ajedrez.escritorio;

/** Igual que {@code Launcher}: una clase que no extiende Application, para que JavaFX arranque bien. */
public final class PruebaWebLauncher {

    private PruebaWebLauncher() {
    }

    public static void main(String[] args) {
        javafx.application.Application.launch(PruebaWeb.class, args);
    }
}