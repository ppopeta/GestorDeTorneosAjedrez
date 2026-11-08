package co.fundacion.ajedrez.ui.torneos;

import co.fundacion.ajedrez.domain.model.Desempate;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.ui.Formatos;
import co.fundacion.ajedrez.ui.Vistas;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

/** Formulario para crear o editar un torneo. */
public class TorneoFormController {

    @FXML
    private Label lblTitulo;
    @FXML
    private TextField txtNombre;
    @FXML
    private TextField txtLugar;
    @FXML
    private DatePicker dpInicio;
    @FXML
    private DatePicker dpFin;
    @FXML
    private ComboBox<SistemaJuego> cmbSistema;
    @FXML
    private Spinner<Integer> spnRondas;
    @FXML
    private Label lblRondasNota;
    @FXML
    private ComboBox<Modalidad> cmbModalidad;
    @FXML
    private TextField txtRitmo;
    @FXML
    private ComboBox<Puntuacion> cmbPuntuacion;
    @FXML
    private CheckBox chkValedero;
    @FXML
    private ListView<Desempate> lstDesempates;
    @FXML
    private ComboBox<Desempate> cmbAgregar;
    @FXML
    private Label lblErrores;
    @FXML
    private Label lblEstado;
    @FXML
    private Button btnGuardar;

    private final TorneoService service = AppContext.get().torneos();
    private Torneo existente;
    private Long resultado;

    /**
     * Abre el formulario como ventana modal.
     *
     * @param existente null para crear un torneo nuevo
     * @return el id del torneo guardado, o vacío si se canceló
     */
    public static Optional<Long> abrir(Window dueno, Torneo existente) {
        Vistas.Cargada<TorneoFormController> vista = Vistas.cargarConControlador("torneo-form.fxml");
        TorneoFormController c = vista.controlador();
        c.cargar(existente);

        Stage stage = new Stage();
        stage.initOwner(dueno);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(existente == null ? "Nuevo torneo" : "Editar torneo");
        Scene scene = new Scene(vista.raiz());
        scene.getStylesheets().add(Vistas.css());
        stage.setScene(scene);
        stage.setResizable(false);
        stage.showAndWait();
        return Optional.ofNullable(c.resultado);
    }

    @FXML
    private void initialize() {
        cmbSistema.getItems().setAll(SistemaJuego.values());
        cmbModalidad.getItems().setAll(Modalidad.values());
        cmbPuntuacion.getItems().setAll(Puntuacion.CLASICA, Puntuacion.INFANTIL);
        cmbPuntuacion.setConverter(new StringConverter<>() {
            @Override
            public String toString(Puntuacion p) {
                return p == null ? "" : p.nombre();
            }

            @Override
            public Puntuacion fromString(String s) {
                return null; // el combo no es editable: nunca se usa
            }
        });
        spnRondas.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, TorneoService.MAX_RONDAS_SUIZO, 7));
        configurarFecha(dpInicio);
        configurarFecha(dpFin);

        // Al cambiar el sistema: round robin no elige rondas y cambian los desempates sugeridos.
        cmbSistema.valueProperty().addListener((obs, anterior, nuevo) -> {
            actualizarRondas(nuevo);
            if (nuevo != null && anterior != null && existente == null) {
                lstDesempates.getItems().setAll(Torneo.desempatesPorDefecto(nuevo));
                actualizarAgregables();
            }
        });

        // Valores por defecto de un torneo nuevo
        dpInicio.setValue(LocalDate.now());
        cmbSistema.setValue(SistemaJuego.SUIZO);
        cmbModalidad.setValue(Modalidad.RAPIDO);
        cmbPuntuacion.setValue(Puntuacion.CLASICA);
        txtRitmo.setText("15+10");
        lstDesempates.getItems().setAll(Torneo.desempatesPorDefecto(SistemaJuego.SUIZO));
        actualizarAgregables();
        actualizarRondas(SistemaJuego.SUIZO);
    }

    private void cargar(Torneo t) {
        this.existente = t;
        if (t == null) {
            lblTitulo.setText("Nuevo torneo");
            lblEstado.setText("Se crea como borrador.");
            return;
        }
        lblTitulo.setText("Editar torneo");
        lblEstado.setText("Estado: " + t.estado());
        txtNombre.setText(t.nombre());
        txtLugar.setText(t.lugar());
        dpInicio.setValue(t.fechaInicio());
        dpFin.setValue(t.fechaFin());
        cmbSistema.setValue(t.sistema());
        if (t.rondas() > 0) {
            spnRondas.getValueFactory().setValue(t.rondas());
        }
        cmbModalidad.setValue(t.modalidad());
        txtRitmo.setText(t.ritmo());
        cmbPuntuacion.setValue(t.puntuacion());
        chkValedero.setSelected(t.valederoElo());
        lstDesempates.getItems().setAll(t.desempates());
        actualizarAgregables();

        // Un torneo iniciado no permite cambiar las reglas: se bloquean esos campos.
        boolean editable = t.estado().editable();
        cmbSistema.setDisable(!editable);
        spnRondas.setDisable(!editable || t.sistema().esRoundRobin());
        cmbModalidad.setDisable(!editable);
        cmbPuntuacion.setDisable(!editable);
        chkValedero.setDisable(!editable);
    }

    private void actualizarRondas(SistemaJuego sistema) {
        boolean roundRobin = sistema != null && sistema.esRoundRobin();
        spnRondas.setDisable(roundRobin);
        lblRondasNota.setText(roundRobin ? "Se calculan al iniciar." : "");
    }

    /** El combo "Agregar…" solo ofrece los desempates que aún no están en la lista. */
    private void actualizarAgregables() {
        List<Desempate> faltan = new ArrayList<>(List.of(Desempate.values()));
        faltan.removeAll(lstDesempates.getItems());
        cmbAgregar.getItems().setAll(faltan);
    }

    @FXML
    private void onSubir() {
        mover(-1);
    }

    @FXML
    private void onBajar() {
        mover(1);
    }

    private void mover(int delta) {
        int i = lstDesempates.getSelectionModel().getSelectedIndex();
        int j = i + delta;
        if (i < 0 || j < 0 || j >= lstDesempates.getItems().size()) {
            return;
        }
        Desempate d = lstDesempates.getItems().remove(i);
        lstDesempates.getItems().add(j, d);
        lstDesempates.getSelectionModel().select(j);
    }

    @FXML
    private void onQuitar() {
        Desempate d = lstDesempates.getSelectionModel().getSelectedItem();
        if (d != null) {
            lstDesempates.getItems().remove(d);
            actualizarAgregables();
        }
    }

    @FXML
    private void onAgregar() {
        Desempate d = cmbAgregar.getValue();
        if (d != null) {
            lstDesempates.getItems().add(d);
            actualizarAgregables();
        }
    }

    @FXML
    private void onGuardar() {
        ocultarErrores();
        List<String> errores = new ArrayList<>();
        LocalDate inicio = leerFecha(dpInicio, "inicio", errores);
        LocalDate fin = leerFecha(dpFin, "fin", errores);
        if (!errores.isEmpty()) {
            mostrarErrores(errores);
            return;
        }

        Torneo t = new Torneo(
                existente == null ? null : existente.id(),
                txtNombre.getText(), txtLugar.getText(), inicio, fin,
                cmbSistema.getValue(), cmbModalidad.getValue(), txtRitmo.getText(),
                spnRondas.getValue(), chkValedero.isSelected(), cmbPuntuacion.getValue(),
                lstDesempates.getItems(),
                existente == null ? EstadoTorneo.BORRADOR : existente.estado());
        try {
            resultado = existente == null ? service.crear(t).id() : service.actualizar(t).id();
            cerrar();
        } catch (ValidacionException e) {
            mostrarErrores(e.errores());
        } catch (RuntimeException e) {
            mostrarErrores(List.of("No se pudo guardar: " + e.getMessage()));
        }
    }

    @FXML
    private void onCancelar() {
        resultado = null;
        cerrar();
    }

    /** Lee lo escrito en el DatePicker aunque el usuario no haya pulsado Enter. */
    private static LocalDate leerFecha(DatePicker dp, String nombre, List<String> errores) {
        String texto = dp.getEditor().getText();
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return dp.getConverter().fromString(texto);
        } catch (DateTimeParseException e) {
            errores.add("La fecha de " + nombre + " debe tener el formato dd/mm/aaaa.");
            return null;
        }
    }

    private static void configurarFecha(DatePicker dp) {
        dp.setPromptText("dd/mm/aaaa");
        dp.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate fecha) {
                return Formatos.fecha(fecha);
            }

            @Override
            public LocalDate fromString(String texto) {
                return texto == null || texto.isBlank() ? null : LocalDate.parse(texto.trim(), Formatos.FECHA);
            }
        });
    }

    private void cerrar() {
        ((Stage) btnGuardar.getScene().getWindow()).close();
    }

    private void mostrarErrores(List<String> errores) {
        lblErrores.setText(String.join("\n", errores));
        lblErrores.setVisible(true);
        lblErrores.setManaged(true);
        lblErrores.getScene().getWindow().sizeToScene();
    }

    private void ocultarErrores() {
        lblErrores.setVisible(false);
        lblErrores.setManaged(false);
    }
}