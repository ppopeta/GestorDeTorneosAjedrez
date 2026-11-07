package co.fundacion.ajedrez;

import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.ui.Vistas;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/**
 * Aplicación JavaFX: prepara la base de datos y abre la ventana principal.
 */
public class App extends Application {

    public static final String NOMBRE = "Ajedrez Fundación";
    public static final String VERSION = "0.1.0";

    @Override
    public void init() {
        // Crea la carpeta de datos, abre la BD y aplica las migraciones pendientes.
        AppContext.iniciar();
    }

    @Override
    public void start(Stage stage) {
        try {
            Parent raiz = Vistas.cargar("main.fxml");
            Scene scene = new Scene(raiz, 1280, 800);
            scene.getStylesheets().add(Vistas.css());

            stage.setTitle(NOMBRE);
            stage.setMinWidth(960);
            stage.setMinHeight(640);
            stage.setScene(scene);
            stage.show();
        } catch (RuntimeException e) {
            Alert alerta = new Alert(Alert.AlertType.ERROR, "No se pudo abrir la aplicación:\n" + e.getMessage());
            alerta.setHeaderText("Error al iniciar");
            alerta.showAndWait();
            throw e;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
