package co.fundacion.ajedrez.ui.jugadores;

import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Rating;
import co.fundacion.ajedrez.domain.model.Sexo;
import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.service.PosibleDuplicado;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.ui.Formatos;
import co.fundacion.ajedrez.ui.Vistas;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

/** Formulario para crear o editar un jugador, con detección de duplicados (RF-25). */
public class JugadorFormController {

    @FXML
    private Label lblTitulo;
    @FXML
    private TextField txtNombres;
    @FXML
    private TextField txtApellidos;
    @FXML
    private TextField txtDocumento;
    @FXML
    private DatePicker dpNacimiento;
    @FXML
    private ComboBox<Sexo> cmbSexo;
    @FXML
    private TextField txtClub;
    @FXML
    private TextField txtTelefono;
    @FXML
    private TextField txtFide;
    @FXML
    private TextField txtEloClasico;
    @FXML
    private TextField txtEloRapido;
    @FXML
    private TextField txtEloBlitz;
    @FXML
    private Label lblNotaElo;
    @FXML
    private Label lblErrores;
    @FXML
    private VBox boxDuplicados;
    @FXML
    private Label lblDuplicados;
    @FXML
    private CheckBox chkActivo;
    @FXML
    private Button btnGuardar;

    private final JugadorService service = AppContext.get().jugadores();
    private JugadorConRatings existente;
    private boolean duplicadosConfirmados;
    private Long resultado;

    /**
     * Abre el formulario como ventana modal.
     *
     * @param existente null para crear un jugador nuevo
     * @return el id del jugador guardado, o vacío si se canceló
     */
    public static Optional<Long> abrir(Window dueno, JugadorConRatings existente) {
        Vistas.Cargada<JugadorFormController> vista = Vistas.cargarConControlador("jugador-form.fxml");
        JugadorFormController c = vista.controlador();
        c.cargar(existente);

        Stage stage = new Stage();
        stage.initOwner(dueno);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(existente == null ? "Nuevo jugador" : "Editar jugador");
        Scene scene = new Scene(vista.raiz());
        scene.getStylesheets().add(Vistas.css());
        stage.setScene(scene);
        stage.setResizable(false);
        stage.showAndWait();
        return Optional.ofNullable(c.resultado);
    }

    @FXML
    private void initialize() {
        cmbSexo.getItems().setAll(Sexo.values());
        String inicial = String.valueOf(service.eloInicial());
        for (TextField t : new TextField[] {txtEloClasico, txtEloRapido, txtEloBlitz}) {
            t.setPromptText(inicial + " (inicial)");
        }
        lblNotaElo.setText("Si el jugador tiene Elo FIDE, escríbelo. Si lo dejas vacío, empieza con "
                + inicial + ".");
        dpNacimiento.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate fecha) {
                return Formatos.fecha(fecha);
            }

            @Override
            public LocalDate fromString(String texto) {
                return texto == null || texto.isBlank() ? null : LocalDate.parse(texto.trim(), Formatos.FECHA);
            }
        });
        // Si cambian los datos que identifican al jugador, hay que volver a revisar duplicados.
        for (TextField t : new TextField[] {txtNombres, txtApellidos, txtDocumento}) {
            t.textProperty().addListener((o, a, n) -> reiniciarDuplicados());
        }
        dpNacimiento.getEditor().textProperty().addListener((o, a, n) -> reiniciarDuplicados());
    }

    private void cargar(JugadorConRatings jr) {
        this.existente = jr;
        if (jr == null) {
            lblTitulo.setText("Nuevo jugador");
            return;
        }
        Jugador j = jr.jugador();
        lblTitulo.setText("Editar jugador");
        txtNombres.setText(j.nombres());
        txtApellidos.setText(j.apellidos());
        txtDocumento.setText(j.documento());
        dpNacimiento.setValue(j.fechaNacimiento());
        cmbSexo.setValue(j.sexo());
        txtClub.setText(j.club());
        txtTelefono.setText(j.telefono());
        txtFide.setText(j.fideId());
        chkActivo.setSelected(j.activo());
        cargarElo(txtEloClasico, jr.rating(Modalidad.CLASICO));
        cargarElo(txtEloRapido, jr.rating(Modalidad.RAPIDO));
        cargarElo(txtEloBlitz, jr.rating(Modalidad.BLITZ));
        reiniciarDuplicados();
    }

    private static void cargarElo(TextField campo, Rating r) {
        campo.setText(r.elo() == null ? "" : String.valueOf(r.elo()));
        if (r.partidasJugadas() > 0) {
            campo.setDisable(true);
            campo.setTooltip(new Tooltip("Este Elo ya se calcula con los torneos jugados."));
        }
    }

    @FXML
    private void onGuardar() {
        ocultarErrores();
        List<String> errores = new ArrayList<>();
        LocalDate nacimiento = leerFecha(errores);
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.CLASICO, leerElo(txtEloClasico, "clásico", errores));
        elos.put(Modalidad.RAPIDO, leerElo(txtEloRapido, "rápido", errores));
        elos.put(Modalidad.BLITZ, leerElo(txtEloBlitz, "blitz", errores));
        if (!errores.isEmpty()) {
            mostrarErrores(errores);
            return;
        }

        Jugador j = new Jugador(
                existente == null ? null : existente.jugador().id(),
                txtNombres.getText(), txtApellidos.getText(), txtDocumento.getText(), nacimiento,
                cmbSexo.getValue(), txtClub.getText(), txtFide.getText(), txtTelefono.getText(),
                chkActivo.isSelected());

        try {
            if (!duplicadosConfirmados && advertirDuplicados(j)) {
                return; // el usuario debe revisar y pulsar "Guardar de todas formas"
            }
            if (existente == null) {
                resultado = service.crear(j, elos, duplicadosConfirmados).id();
            } else {
                service.actualizar(j, elos, duplicadosConfirmados);
                resultado = j.id();
            }
            cerrar();
        } catch (ValidacionException e) {
            mostrarErrores(e.errores());
        } catch (RuntimeException e) {
            mostrarErrores(List.of("No se pudo guardar: " + e.getMessage()));
        }
    }

    /** @return true si hay posibles duplicados y se mostró la advertencia */
    private boolean advertirDuplicados(Jugador j) {
        List<PosibleDuplicado> dups = service.buscarDuplicados(j);
        if (dups.isEmpty()) {
            return false;
        }
        List<String> bloqueantes = dups.stream().filter(PosibleDuplicado::bloqueante)
                .map(d -> d.motivo() + ": " + d.existente().nombreCompleto()).toList();
        if (!bloqueantes.isEmpty()) {
            mostrarErrores(bloqueantes);
            return true;
        }
        lblDuplicados.setText(dups.stream()
                .map(d -> "• " + d.existente().nombreCompleto() + " — " + d.motivo()
                        + (d.existente().club() == null ? "" : " (" + d.existente().club() + ")"))
                .collect(Collectors.joining("\n")));
        mostrar(boxDuplicados, true);
        duplicadosConfirmados = true;
        btnGuardar.setText("Guardar de todas formas");
        return true;
    }

    private void reiniciarDuplicados() {
        duplicadosConfirmados = false;
        mostrar(boxDuplicados, false);
        btnGuardar.setText("Guardar");
    }

    private LocalDate leerFecha(List<String> errores) {
        String texto = dpNacimiento.getEditor().getText();
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return dpNacimiento.getConverter().fromString(texto);
        } catch (DateTimeParseException e) {
            errores.add("La fecha de nacimiento debe tener el formato dd/mm/aaaa.");
            return null;
        }
    }

    private static Integer leerElo(TextField campo, String nombre, List<String> errores) {
        String texto = campo.getText() == null ? "" : campo.getText().trim();
        if (texto.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            errores.add("El Elo " + nombre + " debe ser un número entero.");
            return null;
        }
    }

    @FXML
    private void onCancelar() {
        resultado = null;
        cerrar();
    }

    private void cerrar() {
        ((Stage) btnGuardar.getScene().getWindow()).close();
    }

    private void mostrarErrores(List<String> errores) {
        lblErrores.setText(String.join("\n", errores));
        mostrar(lblErrores, true);
    }

    private void ocultarErrores() {
        mostrar(lblErrores, false);
    }

    private static void mostrar(javafx.scene.Node n, boolean visible) {
        n.setVisible(visible);
        n.setManaged(visible);
        if (n.getScene() != null && n.getScene().getWindow() != null) {
            n.getScene().getWindow().sizeToScene();
        }
    }
}
