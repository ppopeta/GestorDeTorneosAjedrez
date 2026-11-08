package co.fundacion.ajedrez.ui;

import javafx.scene.Node;
import javafx.scene.layout.StackPane;

/**
 * Cambia la pantalla que se ve en el área central de la ventana principal.
 * MainController le entrega ese área al arrancar; cualquier pantalla puede llamar a
 * {@code Navegador.mostrar(...)} para ir a otra (por ejemplo, de la lista de torneos al detalle).
 */
public final class Navegador {

    private static StackPane contenido;

    private Navegador() {
    }

    static void configurar(StackPane area) {
        contenido = area;
    }

    public static void mostrar(Node vista) {
        if (contenido == null) {
            throw new IllegalStateException("El navegador no está configurado");
        }
        contenido.getChildren().setAll(vista);
    }
}