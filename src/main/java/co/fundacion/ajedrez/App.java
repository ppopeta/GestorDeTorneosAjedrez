package co.fundacion.ajedrez;

import co.fundacion.ajedrez.escritorio.PuenteEscritorio;
import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.web.ServidorWeb;
import javafx.application.Application;
import javafx.concurrent.Worker;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import netscape.javascript.JSObject;

/**
 * La aplicación de escritorio: arranca el servidor web local y lo muestra en una ventana.
 *
 * <ol>
 *   <li>{@link #init()}: abre la base de datos (aplica migraciones) y prepara el servidor.</li>
 *   <li>{@link #start(Stage)}: arranca el servidor en 127.0.0.1 y abre la ventana con la interfaz web.</li>
 *   <li>{@link #stop()}: al cerrar la ventana se hace una copia de seguridad y se apaga el servidor.</li>
 * </ol>
 *
 * La interfaz (Vue) no sabe que está dentro de JavaFX: es la misma página que se ve en el navegador
 * con {@code npm run dev}.
 */
public class App extends Application {

    public static final String NOMBRE = "Ajedrez Para Todos";
    public static final String VERSION = "1.1.0";

    private AppContext ctx;
    private ServidorWeb servidor;
    /**
     * Guardado en un campo a propósito: JavaFX solo guarda una referencia débil al objeto que se le
     * pasa a la página, y si nadie más lo guarda, Java lo borra y {@code window.escritorio} deja de funcionar.
     */
    private PuenteEscritorio puente;

    @Override
    public void init() {
        // Crea la carpeta de datos, abre la BD y aplica las migraciones pendientes.
        ctx = AppContext.iniciar();
        servidor = new ServidorWeb(ctx);
    }

    @Override
    public void start(Stage stage) {
        int puerto;
        try {
            puerto = servidor.iniciar();
        } catch (RuntimeException e) {
            // Normalmente el puerto lo elige el sistema (siempre hay uno libre); esto pasa sobre todo si
            // se fijó -Dajedrez.puerto=7070 y otra copia de la app ya lo está usando.
            error("No se pudo iniciar el servidor interno", e.getMessage());
            throw e;
        }

        WebView web = new WebView();
        web.setContextMenuEnabled(false); // sin el menú de clic derecho del navegador ("Recargar", "Copiar enlace"...)
        WebEngine motor = web.getEngine();

        // El título de la ventana es el de la página: Vue lo cambia al nombre de la fundación
        motor.titleProperty().addListener((obs, antes, titulo) -> {
            if (titulo != null && !titulo.isBlank()) {
                stage.setTitle(titulo);
            }
        });
        // Cuando la página termina de cargar, se le da window.escritorio (imprimir, abrir carpeta...).
        // Si no carga (por ejemplo, se empaquetó sin compilar el frontend), se explica en la ventana.
        puente = new PuenteEscritorio(motor, stage, ctx.respaldos().carpeta());
        motor.getLoadWorker().stateProperty().addListener((obs, antes, estado) -> {
            if (estado == Worker.State.SUCCEEDED) {
                JSObject ventana = (JSObject) motor.executeScript("window");
                ventana.setMember("escritorio", puente);
            } else if (estado == Worker.State.FAILED) {
                motor.loadContent("<h2 style='font-family:sans-serif'>No se pudo cargar la interfaz</h2>"
                        + "<p style='font-family:sans-serif'>Revisa que el frontend esté compilado "
                        + "(<code>npm run build</code>) y presiona F5.</p>");
            }
        });

        Scene scene = new Scene(web, 1280, 800);
        // F5 recarga la página, como en un navegador (útil mientras se desarrolla)
        scene.setOnKeyPressed(tecla -> {
            if (tecla.getCode() == KeyCode.F5) {
                motor.reload();
            }
        });

        stage.setTitle(NOMBRE);
        // Ícono de la ventana y de la barra de tareas: Windows elige el tamaño que necesita
        for (int lado : new int[] {16, 32, 48, 64, 128, 256}) {
            var png = App.class.getResourceAsStream("/icono/icono-" + lado + ".png");
            if (png != null) {
                stage.getIcons().add(new Image(png));
            }
        }
        stage.setMinWidth(960);
        stage.setMinHeight(640);
        stage.setScene(scene);
        stage.show();

        motor.load("http://127.0.0.1:" + puerto + "/index.html");
    }

    @Override
    public void stop() {
        if (ctx != null) {
            ctx.respaldos().respaldar("Cierre de la app"); // si falla, solo se avisa en la consola
        }
        if (servidor != null) {
            servidor.detener(); // al cerrar la ventana se apaga el servidor
        }
    }

    private static void error(String titulo, String detalle) {
        Alert alerta = new Alert(Alert.AlertType.ERROR, detalle);
        alerta.setHeaderText(titulo);
        alerta.setTitle(NOMBRE);
        alerta.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
