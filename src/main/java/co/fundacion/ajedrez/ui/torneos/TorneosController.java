package co.fundacion.ajedrez.ui.torneos;

import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.ui.Formatos;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.TableRow;
import javafx.scene.input.MouseButton;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.MouseButton;

/** Pantalla "Torneos": lista de todos los torneos con filtro por año. */
public class TorneosController {

    private static final String TODOS = "Todos";

    @FXML
    private Label lblResumen;
    @FXML
    private ComboBox<String> cmbAnio;
    @FXML
    private TableView<Torneo> tabla;
    @FXML
    private TableColumn<Torneo, String> colNombre;
    @FXML
    private TableColumn<Torneo, String> colFecha;
    @FXML
    private TableColumn<Torneo, String> colSistema;
    @FXML
    private TableColumn<Torneo, String> colModalidad;
    @FXML
    private TableColumn<Torneo, String> colPuntuacion;
    @FXML
    private TableColumn<Torneo, EstadoTorneo> colEstado;

    private final TorneoService service = AppContext.get().torneos();
    private final ObservableList<Torneo> datos = FXCollections.observableArrayList();
    private final FilteredList<Torneo> filtrados = new FilteredList<>(datos);

    @FXML
    private void initialize() {
        configurarTabla();
        cmbAnio.valueProperty().addListener((o, a, n) -> aplicarFiltro());
        recargar();
    }

    private void configurarTabla() {
        colNombre.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().nombre()));
        colNombre.getStyleClass().add("celda-nombre");
        // La columna del nombre se queda con el ancho que dejan libre las demás.
        colNombre.prefWidthProperty().bind(tabla.widthProperty()
                .subtract(colFecha.widthProperty()).subtract(colSistema.widthProperty())
                .subtract(colModalidad.widthProperty()).subtract(colPuntuacion.widthProperty())
                .subtract(colEstado.widthProperty()).subtract(18));
        colFecha.setCellValueFactory(c -> new ReadOnlyStringWrapper(fechas(c.getValue())));
        colSistema.setCellValueFactory(c -> new ReadOnlyStringWrapper(sistema(c.getValue())));
        colModalidad.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().modalidad().etiqueta()));
        colPuntuacion.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().puntuacion().nombre().split(" ")[0]));
        colEstado.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().estado()));
        colEstado.setCellFactory(col -> new CeldaEstado());
        tabla.setItems(filtrados);

        // Doble clic en una fila: abrir la página del torneo
        tabla.setRowFactory(tv -> {
            TableRow<Torneo> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !fila.isEmpty()) {
                    TorneoDetalleController.abrir(fila.getItem().id());
                }
            });
            return fila;
        });
    }

    /** Carga los torneos desde la base de datos y arma el filtro de años. */
    private void recargar() {
        List<Torneo> torneos = service.listar();
        datos.setAll(torneos);

        String seleccionado = cmbAnio.getValue();
        cmbAnio.getItems().setAll(TODOS);
        torneos.stream()
                .map(t -> String.valueOf(t.fechaInicio().getYear()))
                .distinct()
                .sorted(Comparator.reverseOrder())
                .forEach(cmbAnio.getItems()::add);
        String anioActual = String.valueOf(LocalDate.now().getYear());
        if (seleccionado != null && cmbAnio.getItems().contains(seleccionado)) {
            cmbAnio.setValue(seleccionado);
        } else {
            cmbAnio.setValue(cmbAnio.getItems().contains(anioActual) ? anioActual : TODOS);
        }
        aplicarFiltro();
    }

    private void aplicarFiltro() {
        String anio = cmbAnio.getValue();
        filtrados.setPredicate(t -> anio == null || TODOS.equals(anio)
                || String.valueOf(t.fechaInicio().getYear()).equals(anio));
        long enCurso = datos.stream().filter(t -> t.estado() == EstadoTorneo.EN_CURSO).count();
        lblResumen.setText(datos.size() + " torneos · " + enCurso + " en curso");
    }

    private static String fechas(Torneo t) {
        if (t.fechaFin() == null || t.fechaFin().equals(t.fechaInicio())) {
            return Formatos.fecha(t.fechaInicio());
        }
        if (t.fechaInicio().getYear() == t.fechaFin().getYear()) {
            // 01/11 – 29/11/2026: no repetimos el año
            return Formatos.fecha(t.fechaInicio()).substring(0, 5) + " – " + Formatos.fecha(t.fechaFin());
        }
        return Formatos.fecha(t.fechaInicio()) + " – " + Formatos.fecha(t.fechaFin());
    }

    private static String sistema(Torneo t) {
        return t.rondas() > 0 ? t.sistema() + " · " + t.rondas() + " r." : t.sistema().toString();
    }

    @FXML
    private void onNuevo() {
        // Al crear un torneo, se abre directamente su página para inscribir jugadores
        TorneoFormController.abrir(tabla.getScene().getWindow(), null).ifPresent(TorneoDetalleController::abrir);
    }

    private void editar(Torneo t) {
        TorneoFormController.abrir(tabla.getScene().getWindow(), t).ifPresent(id -> recargar());
    }

    /** Celda que muestra el estado como una "píldora" de color. */
    private static class CeldaEstado extends TableCell<Torneo, EstadoTorneo> {
        private final Label pildora = new Label();

        @Override
        protected void updateItem(EstadoTorneo estado, boolean vacio) {
            super.updateItem(estado, vacio);
            if (vacio || estado == null) {
                setGraphic(null);
                return;
            }
            pildora.setText(estado.toString());
            pildora.getStyleClass().setAll("label", "pildora", "pildora-" + estado.name().toLowerCase(Locale.ROOT));
            setGraphic(pildora);
        }
    }
}