package co.fundacion.ajedrez.ui;

import co.fundacion.ajedrez.App;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Ventana principal: menú lateral y área central donde se cambia de pantalla. */
public class MainController {

    @FXML
    private StackPane contenido;
    @FXML
    private ToggleButton btnTorneos;
    @FXML
    private ToggleButton btnJugadores;
    @FXML
    private ToggleButton btnRanking;
    @FXML
    private ToggleButton btnConfiguracion;
    @FXML
    private Label lblPie;

    private final ToggleGroup menu = new ToggleGroup();

    @FXML
    private void initialize() {
        for (ToggleButton b : new ToggleButton[] {btnTorneos, btnJugadores, btnRanking, btnConfiguracion}) {
            b.setToggleGroup(menu);
        }
        // Evita que el menú quede sin ninguna opción marcada al volver a hacer clic en la actual.
        menu.selectedToggleProperty().addListener((obs, anterior, nuevo) -> {
            if (nuevo == null && anterior != null) {
                menu.selectToggle(anterior);
            }
        });
        lblPie.setText(App.NOMBRE + " · versión " + App.VERSION);

        btnJugadores.setSelected(true);
        irJugadores();
    }

    @FXML
    private void irTorneos() {
        mostrar(pendiente("Torneos",
                "Aquí se crearán los torneos, sus rondas, resultados y clasificación. Llega en el sprint 2."));
    }

    @FXML
    private void irJugadores() {
        mostrar(Vistas.cargar("jugadores.fxml"));
    }

    @FXML
    private void irRanking() {
        mostrar(pendiente("Ranking Elo",
                "El ranking por modalidad se llenará cuando se cierren torneos valederos (sprint 4)."));
    }

    @FXML
    private void irConfiguracion() {
        mostrar(pendiente("Configuración",
                "Parámetros del Elo, datos de la fundación y copias de seguridad (sprint 5)."));
    }

    private void mostrar(Node vista) {
        contenido.getChildren().setAll(vista);
    }

    private static Node pendiente(String titulo, String texto) {
        Label t = new Label(titulo);
        t.getStyleClass().add("titulo");
        Label d = new Label(texto);
        d.getStyleClass().add("subtitulo");
        d.setWrapText(true);
        VBox caja = new VBox(8, t, d);
        caja.getStyleClass().add("pantalla");
        return caja;
    }
}
