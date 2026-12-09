package co.fundacion.ajedrez.escritorio;

import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.web.ServidorWeb;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

/**
 * PRUEBA del Sprint 5: arranca el servidor web local y abre una ventana con una WebView que lo
 * muestra. Sirve para decidir si la WebView de JavaFX alcanza para la interfaz nueva.
 */
public class PruebaWeb extends Application {

    private ServidorWeb servidor;

    @Override
    public void init() {
        servidor = new ServidorWeb(AppContext.iniciar());
    }

    @Override
    public void start(Stage stage) {
        int puerto = servidor.iniciar();
        WebView web = new WebView();
        web.getEngine().load("http://127.0.0.1:" + puerto + "/prueba.html");
        stage.setTitle("Ajedrez Fundación · prueba web (puerto " + puerto + ")");
        stage.setScene(new Scene(web, 1200, 800));
        stage.show();
    }

    @Override
    public void stop() {
        servidor.detener(); // al cerrar la ventana se apaga el servidor
    }
}