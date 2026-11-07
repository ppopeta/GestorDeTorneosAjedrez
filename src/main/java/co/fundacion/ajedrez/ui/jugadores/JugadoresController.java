package co.fundacion.ajedrez.ui.jugadores;

import co.fundacion.ajedrez.domain.model.Categoria;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.ui.Formatos;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.VBox;

/** Pantalla de jugadores: lista con filtros y ficha del jugador seleccionado. */
public class JugadoresController {

    private static final String TODAS = "Todas";

    @FXML
    private Label lblResumen;
    @FXML
    private TextField txtBuscar;
    @FXML
    private ComboBox<String> cmbCategoria;
    @FXML
    private ComboBox<Modalidad> cmbModalidad;
    @FXML
    private TableView<JugadorConRatings> tabla;
    @FXML
    private TableColumn<JugadorConRatings, String> colNombre;
    @FXML
    private TableColumn<JugadorConRatings, String> colClub;
    @FXML
    private TableColumn<JugadorConRatings, String> colCategoria;
    @FXML
    private TableColumn<JugadorConRatings, Integer> colElo;

    @FXML
    private Label lblFichaVacia;
    @FXML
    private VBox fichaContenido;
    @FXML
    private Label lblNombre;
    @FXML
    private Label lblDetalle;
    @FXML
    private VBox boxClasico;
    @FXML
    private VBox boxRapido;
    @FXML
    private VBox boxBlitz;
    @FXML
    private Label lblClasico;
    @FXML
    private Label lblRapido;
    @FXML
    private Label lblBlitz;
    @FXML
    private Label lblDocumento;
    @FXML
    private Label lblNacimiento;
    @FXML
    private Label lblTelefono;
    @FXML
    private Label lblFide;
    @FXML
    private Label lblPartidas;

    private final JugadorService service = AppContext.get().jugadores();
    private final ObservableList<JugadorConRatings> datos = FXCollections.observableArrayList();
    private final FilteredList<JugadorConRatings> filtrados = new FilteredList<>(datos);

    @FXML
    private void initialize() {
        configurarFiltros();
        configurarTabla();
        lblFichaVacia.managedProperty().bind(lblFichaVacia.visibleProperty());
        fichaContenido.managedProperty().bind(fichaContenido.visibleProperty());
        tabla.getSelectionModel().selectedItemProperty().addListener((obs, a, nuevo) -> mostrarFicha(nuevo));
        recargar(null);
    }

    private void configurarFiltros() {
        cmbCategoria.getItems().add(TODAS);
        for (Categoria c : Categoria.values()) {
            if (c != Categoria.SIN_DATO) {
                cmbCategoria.getItems().add(c.etiqueta());
            }
        }
        cmbCategoria.setValue(TODAS);
        cmbModalidad.getItems().setAll(Modalidad.values());
        cmbModalidad.setValue(Modalidad.RAPIDO);

        txtBuscar.textProperty().addListener((o, a, n) -> aplicarFiltro());
        cmbCategoria.valueProperty().addListener((o, a, n) -> aplicarFiltro());
        cmbModalidad.valueProperty().addListener((o, a, n) -> {
            tabla.refresh();
            actualizarResumen();
            mostrarFicha(tabla.getSelectionModel().getSelectedItem());
        });
    }

    private void configurarTabla() {
        colNombre.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().jugador().nombreCompleto()));
        colNombre.getStyleClass().add("celda-nombre");
        // La columna de nombre ocupa todo el ancho que dejan libres las demás.
        colNombre.prefWidthProperty().bind(tabla.widthProperty()
                .subtract(colClub.widthProperty()).subtract(colCategoria.widthProperty())
                .subtract(colElo.widthProperty()).subtract(18));
        colNombre.setComparator(Comparator.comparing((String s) -> s.toLowerCase(Locale.ROOT)));
        colClub.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formatos.oGuion(c.getValue().jugador().club())));
        colCategoria.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().jugador().categoria().etiqueta()));
        colElo.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().elo(modalidad())));
        colElo.setComparator(Comparator.nullsFirst(Comparator.<Integer>naturalOrder()));
        colElo.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Integer elo, boolean vacio) {
                super.updateItem(elo, vacio);
                setText(vacio ? null : Formatos.elo(elo));
            }
        });

        SortedList<JugadorConRatings> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenados);

        // Doble clic en una fila abre el formulario de edición
        tabla.setRowFactory(tv -> {
            TableRow<JugadorConRatings> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !fila.isEmpty()) {
                    editar(fila.getItem());
                }
            });
            return fila;
        });
    }

    private Modalidad modalidad() {
        return cmbModalidad.getValue() == null ? Modalidad.RAPIDO : cmbModalidad.getValue();
    }

    private void aplicarFiltro() {
        String texto = txtBuscar.getText() == null ? "" : txtBuscar.getText().trim().toLowerCase(Locale.ROOT);
        String categoria = cmbCategoria.getValue();
        filtrados.setPredicate(jr -> {
            Jugador j = jr.jugador();
            boolean coincideTexto = texto.isEmpty()
                    || j.nombreCompleto().toLowerCase(Locale.ROOT).contains(texto)
                    || (j.documento() != null && j.documento().toLowerCase(Locale.ROOT).contains(texto))
                    || (j.club() != null && j.club().toLowerCase(Locale.ROOT).contains(texto));
            boolean coincideCategoria = categoria == null || TODAS.equals(categoria)
                    || j.categoria().etiqueta().equals(categoria);
            return coincideTexto && coincideCategoria;
        });
        actualizarResumen();
    }

    private void recargar(Long seleccionarId) {
        datos.setAll(service.listarActivos());
        aplicarFiltro();
        if (seleccionarId != null) {
            tabla.getItems().stream()
                    .filter(jr -> seleccionarId.equals(jr.jugador().id()))
                    .findFirst()
                    .ifPresent(jr -> {
                        tabla.getSelectionModel().select(jr);
                        tabla.scrollTo(jr);
                    });
        }
        mostrarFicha(tabla.getSelectionModel().getSelectedItem());
    }

    private void actualizarResumen() {
        long sinRating = datos.stream().filter(jr -> jr.elo(modalidad()) == null).count();
        String filtro = filtrados.size() == datos.size() ? "" : " · mostrando " + filtrados.size();
        lblResumen.setText(datos.size() + " activos · " + sinRating + " sin rating "
                + modalidad().etiqueta().toLowerCase(Locale.ROOT) + filtro);
    }

    private void mostrarFicha(JugadorConRatings jr) {
        boolean hay = jr != null;
        lblFichaVacia.setVisible(!hay);
        fichaContenido.setVisible(hay);
        if (!hay) {
            return;
        }
        Jugador j = jr.jugador();
        lblNombre.setText(j.nombreCompleto());
        StringBuilder detalle = new StringBuilder(Formatos.oGuion(j.club()));
        detalle.append(" · ").append(j.categoria().etiqueta());
        if (j.edad() != null) {
            detalle.append(" · ").append(j.edad()).append(" años");
        }
        lblDetalle.setText(detalle.toString());

        Map<Modalidad, Label> valores = Map.of(
                Modalidad.CLASICO, lblClasico, Modalidad.RAPIDO, lblRapido, Modalidad.BLITZ, lblBlitz);
        Map<Modalidad, VBox> cajas = Map.of(
                Modalidad.CLASICO, boxClasico, Modalidad.RAPIDO, boxRapido, Modalidad.BLITZ, boxBlitz);
        for (Modalidad m : Modalidad.values()) {
            valores.get(m).setText(Formatos.elo(jr.elo(m)));
            cajas.get(m).getStyleClass().remove("caja-elo-activa");
            if (m == modalidad()) {
                cajas.get(m).getStyleClass().add("caja-elo-activa");
            }
        }
        lblDocumento.setText(Formatos.oGuion(j.documento()));
        lblNacimiento.setText(j.fechaNacimiento() == null ? "—" : Formatos.fecha(j.fechaNacimiento()));
        lblTelefono.setText(Formatos.oGuion(j.telefono()));
        lblFide.setText(Formatos.oGuion(j.fideId()));
        lblPartidas.setText(jr.rating(Modalidad.CLASICO).partidasJugadas() + " clásico · "
                + jr.rating(Modalidad.RAPIDO).partidasJugadas() + " rápido · "
                + jr.rating(Modalidad.BLITZ).partidasJugadas() + " blitz");
    }

    @FXML
    private void onNuevo() {
        Optional<Long> id = JugadorFormController.abrir(tabla.getScene().getWindow(), null);
        id.ifPresent(this::recargar);
    }

    @FXML
    private void onEditar() {
        JugadorConRatings sel = tabla.getSelectionModel().getSelectedItem();
        if (sel != null) {
            editar(sel);
        }
    }

    private void editar(JugadorConRatings jr) {
        Optional<Long> id = JugadorFormController.abrir(tabla.getScene().getWindow(), jr);
        id.ifPresent(this::recargar);
    }
}
