package co.fundacion.ajedrez.ui.torneos;

import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.ui.Formatos;
import co.fundacion.ajedrez.ui.Navegador;
import co.fundacion.ajedrez.ui.Vistas;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;

/** Página de un torneo, con pestañas Inscritos · Rondas · Clasificación. */
public class TorneoDetalleController {

    @FXML
    private Label lblNombre;
    @FXML
    private Label lblEstado;
    @FXML
    private Label lblDetalle;
    @FXML
    private TextField txtBuscar;
    @FXML
    private ListView<JugadorConRatings> lstDisponibles;
    @FXML
    private Button btnInscribir;
    @FXML
    private Label lblAyudaInscribir;
    @FXML
    private Label lblConteo;
    @FXML
    private Button btnQuitar;
    @FXML
    private TableView<Inscrito> tablaInscritos;
    @FXML
    private TableColumn<Inscrito, Integer> colNumero;
    @FXML
    private TableColumn<Inscrito, String> colNombre;
    @FXML
    private TableColumn<Inscrito, String> colClub;
    @FXML
    private TableColumn<Inscrito, String> colElo;
    @FXML
    private TableColumn<Inscrito, Inscrito> colPresente;

    private final TorneoService torneos = AppContext.get().torneos();
    private final InscripcionService inscripciones = AppContext.get().inscripciones();

    private final ObservableList<JugadorConRatings> disponibles = FXCollections.observableArrayList();
    private final FilteredList<JugadorConRatings> disponiblesFiltrados = new FilteredList<>(disponibles);
    private Torneo torneo;

    /** Carga la página de un torneo en el área central de la ventana. */
    public static void abrir(long torneoId) {
        Vistas.Cargada<TorneoDetalleController> vista = Vistas.cargarConControlador("torneo-detalle.fxml");
        vista.controlador().cargar(torneoId);
        Navegador.mostrar(vista.raiz());
    }

    @FXML
    private void initialize() {
        configurarDisponibles();
        configurarInscritos();
    }

    private void cargar(long torneoId) {
        torneo = torneos.buscar(torneoId).orElseThrow();
        lblNombre.setText(torneo.nombre());
        lblEstado.setText(torneo.estado().toString());
        lblEstado.getStyleClass().setAll("label", "pildora",
                "pildora-" + torneo.estado().name().toLowerCase(Locale.ROOT));
        String rondas = torneo.rondas() > 0 ? " · " + torneo.rondas() + " rondas" : "";
        String ritmo = torneo.ritmo() == null || torneo.ritmo().isEmpty() ? "" : " " + torneo.ritmo();
        lblDetalle.setText(torneo.sistema() + rondas + " · " + torneo.modalidad() + ritmo
                + " · Puntuación " + torneo.puntuacion().nombre()
                + (torneo.valederoElo() ? " · Valedero para Elo" : " · No valedero")
                + (torneo.lugar() == null || torneo.lugar().isEmpty() ? "" : " · " + torneo.lugar()));

        // Inscribir y quitar solo se permiten en borrador
        boolean borrador = torneo.estado() == EstadoTorneo.BORRADOR;
        btnInscribir.setDisable(!borrador);
        btnQuitar.setDisable(!borrador);
        lstDisponibles.setDisable(!borrador);
        txtBuscar.setDisable(!borrador);
        if (!borrador) {
            lblAyudaInscribir.setText("El torneo ya inició: no se pueden agregar jugadores.");
        }
        recargar();
    }

    // ---------------------------------------------------------------- disponibles

    private void configurarDisponibles() {
        lstDisponibles.setItems(disponiblesFiltrados);
        // Cómo se ve cada jugador en la lista: "Valentina Muñoz · 1712"
        lstDisponibles.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(JugadorConRatings jr, boolean vacio) {
                super.updateItem(jr, vacio);
                if (vacio || jr == null) {
                    setText(null);
                } else {
                    String club = jr.jugador().club() == null ? "" : " · " + jr.jugador().club();
                    setText(jr.jugador().nombreCompleto() + " · " + Formatos.elo(jr.elo(torneo.modalidad())) + club);
                }
            }
        });
        lstDisponibles.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                onInscribir();
            }
        });
        txtBuscar.textProperty().addListener((o, a, texto) -> {
            String t = texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
            disponiblesFiltrados.setPredicate(jr -> t.isEmpty()
                    || jr.jugador().nombreCompleto().toLowerCase(Locale.ROOT).contains(t)
                    || (jr.jugador().club() != null && jr.jugador().club().toLowerCase(Locale.ROOT).contains(t)));
        });
    }

    // ---------------------------------------------------------------- inscritos

    private void configurarInscritos() {
        colNumero.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().numeroSalida()));
        colNombre.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().jugador().nombreCompleto()));
        colNombre.getStyleClass().add("celda-nombre");
        colClub.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formatos.oGuion(c.getValue().jugador().club())));
        colElo.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formatos.elo(c.getValue().eloAlInscribir())));
        colNombre.prefWidthProperty().bind(tablaInscritos.widthProperty()
                .subtract(colNumero.widthProperty()).subtract(colClub.widthProperty())
                .subtract(colElo.widthProperty()).subtract(colPresente.widthProperty()).subtract(18));

        // La columna "Presente" muestra una casilla que guarda al instante
        colPresente.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colPresente.setCellFactory(col -> new TableCell<>() {
            private final CheckBox casilla = new CheckBox();

            @Override
            protected void updateItem(Inscrito inscrito, boolean vacio) {
                super.updateItem(inscrito, vacio);
                if (vacio || inscrito == null) {
                    setGraphic(null);
                    return;
                }
                casilla.setSelected(inscrito.presente());
                casilla.setOnAction(e -> {
                    inscripciones.marcarPresente(torneo.id(), inscrito.jugadorId(), casilla.isSelected());
                    recargar();
                });
                setGraphic(casilla);
            }
        });
    }

    /** Vuelve a leer inscritos y disponibles de la base de datos. */
    private void recargar() {
        Inscrito seleccionado = tablaInscritos.getSelectionModel().getSelectedItem();
        List<Inscrito> lista = inscripciones.listar(torneo.id());
        tablaInscritos.setItems(FXCollections.observableArrayList(lista));
        if (seleccionado != null) {
            lista.stream().filter(i -> i.jugadorId() == seleccionado.jugadorId()).findFirst()
                    .ifPresent(i -> tablaInscritos.getSelectionModel().select(i));
        }
        disponibles.setAll(inscripciones.disponibles(torneo.id()));

        long presentes = lista.stream().filter(Inscrito::presente).count();
        lblConteo.setText(lista.size() + " inscritos · " + presentes + " presentes");
    }

    // ---------------------------------------------------------------- acciones

    @FXML
    private void onInscribir() {
        JugadorConRatings jr = lstDisponibles.getSelectionModel().getSelectedItem();
        if (jr == null) {
            return;
        }
        ejecutar(() -> inscripciones.inscribir(torneo.id(), jr.jugador().id()));
    }

    @FXML
    private void onQuitar() {
        Inscrito i = tablaInscritos.getSelectionModel().getSelectedItem();
        if (i == null) {
            return;
        }
        ejecutar(() -> inscripciones.quitar(torneo.id(), i.jugadorId()));
    }

    @FXML
    private void onTodosPresentes() {
        ejecutar(() -> inscripciones.marcarTodos(torneo.id(), true));
    }

    @FXML
    private void onEditar() {
        TorneoFormController.abrir(lblNombre.getScene().getWindow(), torneo)
                .ifPresent(id -> cargar(id));
    }

    @FXML
    private void onVolver() {
        Navegador.mostrar(Vistas.cargar("torneos.fxml"));
    }

    /** Ejecuta una acción del servicio, muestra el error si lo hay y recarga las listas. */
    private void ejecutar(Runnable accion) {
        try {
            accion.run();
        } catch (ValidacionException e) {
            Alert alerta = new Alert(Alert.AlertType.WARNING, String.join("\n", e.errores()));
            alerta.setHeaderText(null);
            alerta.showAndWait();
        }
        recargar();
    }
}