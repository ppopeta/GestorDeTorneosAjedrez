package co.fundacion.ajedrez.ui.torneos;

import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Ronda;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.ui.Formatos;
import co.fundacion.ajedrez.ui.Navegador;
import co.fundacion.ajedrez.ui.Vistas;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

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

    @FXML
    private Button btnIniciar;
    @FXML
    private TabPane pestanas;
    @FXML
    private Tab tabRondas;
    @FXML
    private Label lblSinRondas;
    @FXML
    private VBox boxRondas;
    @FXML
    private HBox barraRondas;
    @FXML
    private Label lblRonda;
    @FXML
    private TableView<Partida> tablaPartidas;
    @FXML
    private TableColumn<Partida, Integer> colMesa;
    @FXML
    private TableColumn<Partida, String> colBlancas;
    @FXML
    private TableColumn<Partida, String> colResultado;
    @FXML
    private TableColumn<Partida, String> colNegras;

    private final TorneoService torneos = AppContext.get().torneos();
    private final InscripcionService inscripciones = AppContext.get().inscripciones();
    private final RondaService rondas = AppContext.get().rondas();

    private final ObservableList<JugadorConRatings> disponibles = FXCollections.observableArrayList();
    private final FilteredList<JugadorConRatings> disponiblesFiltrados = new FilteredList<>(disponibles);
    private Torneo torneo;

    /** Para mostrar nombres en la pestaña Rondas: id del jugador → su inscripción. */
    private final Map<Long, Inscrito> inscritoPorId = new HashMap<>();
    private List<Partida> partidas = List.of();
    private int rondaVisible = 1;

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
        configurarPartidas();
        lblSinRondas.managedProperty().bind(lblSinRondas.visibleProperty());
        boxRondas.managedProperty().bind(boxRondas.visibleProperty());
        btnIniciar.managedProperty().bind(btnIniciar.visibleProperty());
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
        btnIniciar.setVisible(borrador);
        btnInscribir.setDisable(!borrador);
        btnQuitar.setDisable(!borrador);
        lstDisponibles.setDisable(!borrador);
        txtBuscar.setDisable(!borrador);
        if (!borrador) {
            lblAyudaInscribir.setText("El torneo ya inició: no se pueden agregar jugadores.");
        }
        recargar();
        cargarRondas();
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

    // ---------------------------------------------------------------- rondas

    private void configurarPartidas() {
        colMesa.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().mesa()));
        colBlancas.setCellValueFactory(c -> new ReadOnlyStringWrapper(nombre(c.getValue().blancasId())));
        colNegras.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().esBye() ? "— descansa —" : nombre(c.getValue().negrasId())));
        colResultado.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().pendiente() ? "—" : c.getValue().resultado().toString()));
        colBlancas.getStyleClass().add("celda-nombre");
        colNegras.getStyleClass().add("celda-nombre");
        colBlancas.prefWidthProperty().bind(tablaPartidas.widthProperty()
                .subtract(colMesa.widthProperty()).subtract(colResultado.widthProperty()).subtract(18).divide(2));
        colNegras.prefWidthProperty().bind(colBlancas.prefWidthProperty());
    }

    /** "Valentina Muñoz (1712)" a partir del id del jugador. */
    private String nombre(long jugadorId) {
        Inscrito i = inscritoPorId.get(jugadorId);
        if (i == null) {
            return "?";
        }
        return i.jugador().nombreCompleto() + " (" + Formatos.elo(i.eloAlInscribir()) + ")";
    }

    /** Lee rondas y partidas, arma los botones R1, R2... y muestra la ronda que toca. */
    private void cargarRondas() {
        inscritoPorId.clear();
        for (Inscrito i : inscripciones.listar(torneo.id())) {
            inscritoPorId.put(i.jugadorId(), i);
        }
        partidas = rondas.listarPartidas(torneo.id());
        List<Ronda> lista = rondas.listarRondas(torneo.id());

        boolean hayRondas = !lista.isEmpty();
        lblSinRondas.setVisible(!hayRondas);
        boxRondas.setVisible(hayRondas);
        if (!hayRondas) {
            return;
        }

        // La ronda que toca: la primera con partidas sin resultado (o la última si ya todas tienen)
        rondaVisible = partidas.stream().filter(Partida::pendiente).mapToInt(Partida::numeroRonda)
                .min().orElse(lista.get(lista.size() - 1).numero());

        ToggleGroup grupo = new ToggleGroup();
        barraRondas.getChildren().clear();
        for (Ronda r : lista) {
            ToggleButton b = new ToggleButton("R" + r.numero());
            b.getStyleClass().add("boton-ronda");
            boolean completa = partidas.stream().filter(p -> p.numeroRonda() == r.numero()).noneMatch(Partida::pendiente);
            if (completa) {
                b.getStyleClass().add("boton-ronda-completa");
            }
            b.setToggleGroup(grupo);
            b.setSelected(r.numero() == rondaVisible);
            b.setOnAction(e -> {
                b.setSelected(true); // que no se pueda "desmarcar" la ronda actual
                mostrarRonda(r.numero());
            });
            barraRondas.getChildren().add(b);
        }
        mostrarRonda(rondaVisible);
    }

    private void mostrarRonda(int numero) {
        rondaVisible = numero;
        List<Partida> deLaRonda = partidas.stream().filter(p -> p.numeroRonda() == numero).toList();
        long pendientes = deLaRonda.stream().filter(Partida::pendiente).count();
        lblRonda.setText("Ronda " + numero + " de " + torneo.rondas() + " · "
                + (pendientes == 0 ? "todos los resultados registrados" : pendientes + " resultados pendientes"));
        tablaPartidas.setItems(FXCollections.observableArrayList(deLaRonda));
    }

    // ---------------------------------------------------------------- acciones

    @FXML
    private void onIniciar() {
        List<Inscrito> ausentes = rondas.ausentes(torneo.id());
        long presentes = inscripciones.listar(torneo.id()).size() - ausentes.size();
        StringBuilder msg = new StringBuilder("Se emparejará a " + presentes + " jugadores presentes.");
        if (!ausentes.isEmpty()) {
            msg.append("\n\nNo marcaron asistencia y saldrán del torneo:\n");
            ausentes.forEach(a -> msg.append("• ").append(a.jugador().nombreCompleto()).append('\n'));
        }
        msg.append("\nDespués de iniciar ya no se podrán inscribir jugadores ni cambiar las reglas del torneo.");

        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION, msg.toString(), ButtonType.CANCEL, ButtonType.OK);
        confirmar.setHeaderText("¿Iniciar «" + torneo.nombre() + "»?");
        if (confirmar.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            rondas.iniciar(torneo.id());
            cargar(torneo.id());                               // recarga todo: estado, botones, rondas
            pestanas.getSelectionModel().select(tabRondas);    // y salta a la pestaña Rondas
        } catch (ValidacionException e) {
            Alert alerta = new Alert(Alert.AlertType.WARNING, String.join("\n", e.errores()));
            alerta.setHeaderText("No se pudo iniciar");
            alerta.showAndWait();
        }
    }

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