package co.fundacion.ajedrez.ui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

/** Carga los archivos FXML de {@code src/main/resources/fxml/} y la hoja de estilos. */
public final class Vistas {

    private Vistas() {
    }

    /** Vista ya cargada junto con su controlador. */
    public record Cargada<C>(Parent raiz, C controlador) {
    }

    public static Parent cargar(String fxml) {
        return cargarConControlador(fxml).raiz();
    }

    public static <C> Cargada<C> cargarConControlador(String fxml) {
        URL url = Vistas.class.getResource("/fxml/" + fxml);
        if (url == null) {
            throw new IllegalArgumentException("No existe la vista /fxml/" + fxml);
        }
        FXMLLoader loader = new FXMLLoader(url);
        try {
            Parent raiz = loader.load();
            return new Cargada<>(raiz, loader.getController());
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo cargar " + fxml, e);
        }
    }

    public static String css() {
        return Vistas.class.getResource("/css/app.css").toExternalForm();
    }
}
