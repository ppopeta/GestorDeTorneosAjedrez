package co.fundacion.ajedrez.escritorio;

import java.awt.Desktop;
import co.fundacion.ajedrez.service.ImportacionJugadoresService;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.print.PrinterJob;
import javafx.scene.control.Alert;
import javafx.scene.web.WebEngine;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * Lo que la página web le puede pedir a la app de escritorio. App lo pone en la página como
 * {@code window.escritorio}, y desde Vue se llama {@code window.escritorio.imprimir()}.
 *
 * <p>En el navegador ({@code npm run dev}) {@code window.escritorio} no existe y la página usa lo del
 * navegador ({@code window.print()}). Ver {@code frontend/src/utilidades/escritorio.ts}.
 *
 * <p>Los métodos deben ser públicos: JavaScript solo ve los métodos públicos de una clase pública.
 */
public class PuenteEscritorio {

    private final WebEngine motor;
    private final Window ventana;
    private final Path carpetaRespaldos;

    public PuenteEscritorio(WebEngine motor, Window ventana, Path carpetaRespaldos) {
        this.motor = motor;
        this.ventana = ventana;
        this.carpetaRespaldos = carpetaRespaldos;
    }

    /**
     * Imprime la página que se ve ahora (con los estilos de impresión: sin menú ni botones).
     * Para tener un PDF se elige la impresora "Microsoft Print to PDF" (viene con Windows).
     */
    public void imprimir() {
        PrinterJob trabajo = PrinterJob.createPrinterJob();
        if (trabajo == null) {
            Alert aviso = new Alert(Alert.AlertType.INFORMATION,
                    "No hay ninguna impresora instalada. Para guardar en PDF, instala o activa "
                            + "\"Microsoft Print to PDF\" en la configuración de Windows.");
            aviso.setHeaderText("No se puede imprimir");
            aviso.initOwner(ventana);
            aviso.showAndWait();
            return;
        }
        if (trabajo.showPrintDialog(ventana)) {
            motor.print(trabajo);
            trabajo.endJob();
        } else {
            trabajo.cancelJob();
        }
    }

    /**
     * Guarda la plantilla CSV de jugadores donde el usuario elija. En la ventana de la app un enlace de
     * descarga no hace nada (el WebView no descarga archivos): por eso se hace desde Java.
     */
    public void guardarPlantillaJugadores() {
        FileChooser dialogo = new FileChooser();
        dialogo.setTitle("Guardar plantilla de jugadores");
        dialogo.setInitialFileName("plantilla-jugadores.csv");
        dialogo.getExtensionFilters().add(new FileChooser.ExtensionFilter("Archivo CSV", "*.csv"));
        File destino = dialogo.showSaveDialog(ventana);
        if (destino == null) {
            return; // canceló
        }
        try {
            Files.write(destino.toPath(), ImportacionJugadoresService.plantilla());
        } catch (IOException e) {
            Alert error = new Alert(Alert.AlertType.ERROR, "No se pudo guardar la plantilla: " + e.getMessage());
            error.initOwner(ventana);
            error.showAndWait();
        }
    }

    /** Abre la carpeta de copias de seguridad en el Explorador de Windows (para copiarlas a una USB). */
    public void abrirCarpetaRespaldos() {
        // Desktop es de AWT: se llama en otro hilo para no trabar la ventana de JavaFX
        new Thread(() -> {
            try {
                Desktop.getDesktop().open(carpetaRespaldos.toFile());
            } catch (IOException | UnsupportedOperationException e) {
                System.err.println("No se pudo abrir la carpeta " + carpetaRespaldos + ": " + e.getMessage());
            }
        }, "abrir-carpeta").start();
    }
}
