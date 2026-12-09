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
import co.fundacion.ajedrez.domain.model.Resultado;
import javafx.geometry.Pos;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.layout.Region;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.stream.Stream;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.util.StringConverter;
import co.fundacion.ajedrez.domain.clasificacion.FilaClasificacion;
import co.fundacion.ajedrez.domain.model.Desempate;
import java.util.function.Function;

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
    private TableView<FilaMesa> tablaPartidas;
    @FXML
    private TableColumn<FilaMesa, Integer> colMesa;
    @FXML
    private TableColumn<FilaMesa, String> colBlancas;
    @FXML
    private TableColumn<FilaMesa, FilaMesa> colResultado;
    @FXML
    private TableColumn<FilaMesa, String> colNegras;
    @FXML
    private Label lblAyudaRonda;
    @FXML
    private Button btnCerrarRonda;
    @FXML
    private Button btnEmparejar;
    @FXML
    private Button btnTodosPresentes;
    @FXML
    private Button btnIntercambiar;
    @FXML
    private Label lblClasificacion;
    @FXML
    private TableView<FilaClasificacion> tablaClasificacion;
    @FXML
    private Label lblLeyenda;


    private final TorneoService torneos = AppContext.get().torneos();
    private final InscripcionService inscripciones = AppContext.get().inscripciones();
    private final RondaService rondas = AppContext.get().rondas();

    private final ObservableList<JugadorConRatings> disponibles = FXCollections.observableArrayList();
    private final FilteredList<JugadorConRatings> disponiblesFiltrados = new FilteredList<>(disponibles);
    private Torneo torneo;

    /** Para mostrar nombres en la pestaña Rondas: id del jugador → su inscripción. */
    private final Map<Long, Inscrito> inscritoPorId = new HashMap<>();
    private List<Partida> partidas = List.of();
    private List<Ronda> rondasActuales = List.of();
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

        // Inscribir y quitar solo se permiten en borrador; en curso, el mismo botón sirve para retirar
        boolean borrador = torneo.estado() == EstadoTorneo.BORRADOR;
        btnIniciar.setVisible(borrador);
        btnInscribir.setDisable(!borrador);
        btnTodosPresentes.setVisible(borrador); // la asistencia solo se marca antes de iniciar
        btnTodosPresentes.setManaged(borrador);
        actualizarBotonQuitar();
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
        // El botón "Quitar / Retirar / Reincorporar" depende del inscrito seleccionado
        tablaInscritos.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> actualizarBotonQuitar());
        colClub.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formatos.oGuion(c.getValue().jugador().club())));
        colElo.setCellValueFactory(c -> new ReadOnlyStringWrapper(Formatos.elo(c.getValue().eloAlInscribir())));
        colNombre.prefWidthProperty().bind(tablaInscritos.widthProperty()
                .subtract(colNumero.widthProperty()).subtract(colClub.widthProperty())
                .subtract(colElo.widthProperty()).subtract(colPresente.widthProperty()).subtract(18));

        // La columna "Presente" muestra una casilla que guarda al instante
        colPresente.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colPresente.setCellFactory(col -> new TableCell<>() {
            private final CheckBox casilla = new CheckBox();
            private final Label retirado = new Label("Retirado");

            {
                retirado.getStyleClass().add("texto-retirado");
            }

            @Override
            protected void updateItem(Inscrito inscrito, boolean vacio) {
                super.updateItem(inscrito, vacio);
                if (vacio || inscrito == null) {
                    setGraphic(null);
                    return;
                }
                if (inscrito.retirado()) {
                    setGraphic(retirado); // en vez de la casilla
                    return;
                }
                casilla.setSelected(inscrito.presente());
                casilla.setDisable(torneo.estado() != EstadoTorneo.BORRADOR); // la asistencia es del día de inicio
                casilla.setOnAction(e -> {
                    inscripciones.marcarPresente(torneo.id(), inscrito.jugadorId(), casilla.isSelected());
                    recargar();
                });
                setGraphic(casilla);
            }
        });
    }

    /** Borrador: «Quitar». En curso: «Retirar» o «Reincorporar» según el seleccionado. Si no, deshabilitado. */
    private void actualizarBotonQuitar() {
        if (torneo == null) {
            return; // todavía no se ha cargado el torneo
        }
        Inscrito sel = tablaInscritos.getSelectionModel().getSelectedItem();
        EstadoTorneo estado = torneo.estado();
        if (estado == EstadoTorneo.BORRADOR) {
            btnQuitar.setText("Quitar");
            btnQuitar.setDisable(false);
        } else if (estado == EstadoTorneo.EN_CURSO) {
            btnQuitar.setText(sel != null && sel.retirado() ? "Reincorporar" : "Retirar");
            btnQuitar.setDisable(sel == null);
        } else {
            btnQuitar.setText("Quitar");
            btnQuitar.setDisable(true);
        }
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
        long retirados = lista.stream().filter(Inscrito::retirado).count();
        lblConteo.setText(lista.size() + " inscritos · " + presentes + " presentes" + (retirados > 0 ? " · " + retirados + (retirados == 1 ? " retirado" : " retirados") : ""));
    }

    // ---------------------------------------------------------------- rondas

    /**
     * Una fila de la tabla de rondas = una mesa. En los sistemas "doble" tiene dos partidas
     * (ida y vuelta); en los demás, {@code vuelta} es null.
     * El "jugador A" es el que lleva blancas en la ida; todo se muestra desde su lado: A – B.
     */
    record FilaMesa(int mesa, Partida ida, Partida vuelta) {

        long jugadorA() {
            return ida.blancasId();
        }

        Long jugadorB() {
            return ida.negrasId();
        }

        boolean esBye() {
            return ida.esBye();
        }

        boolean doble() {
            return vuelta != null;
        }
    }

    private boolean torneoDoble() {
        return torneo.sistema().partidasPorRonda() == 2;
    }

    private void configurarPartidas() {
        colMesa.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().mesa()));
        colBlancas.setCellValueFactory(c -> new ReadOnlyStringWrapper(nombre(c.getValue().jugadorA())));
        colNegras.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().esBye() ? "— descansa —" : nombre(c.getValue().jugadorB())));
        colResultado.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colResultado.setCellFactory(col -> new CeldaResultado());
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
        cargarRondas(null);
    }

    /** @param mantener número de ronda a seguir mostrando (null = la primera ronda que no esté cerrada) */
    private void cargarRondas(Integer mantener) {
        inscritoPorId.clear();
        for (Inscrito i : inscripciones.listar(torneo.id())) {
            inscritoPorId.put(i.jugadorId(), i);
        }
        partidas = rondas.listarPartidas(torneo.id());
        List<Ronda> lista = rondas.listarRondas(torneo.id());
        cargarClasificacion(lista); // cada resultado nuevo cambia la tabla

        boolean hayRondas = !lista.isEmpty();
        lblSinRondas.setVisible(!hayRondas);
        boxRondas.setVisible(hayRondas);
        if (!hayRondas) {
            return;
        }

        // En los sistemas dobles las columnas son "jugador A / jugador B" y las filas más altas
        boolean doble = torneoDoble();
        colBlancas.setText(doble ? "JUGADOR A (blancas en la ida)" : "BLANCAS");
        colNegras.setText(doble ? "JUGADOR B" : "NEGRAS");
        tablaPartidas.getStyleClass().remove("tabla-doble");
        if (doble) {
            tablaPartidas.getStyleClass().add("tabla-doble");
        }

        // La ronda que toca: la primera que no está cerrada (o la última si ya todas lo están)
        rondaVisible = mantener != null ? mantener
                : lista.stream().filter(r -> !r.cerrada()).mapToInt(Ronda::numero)
                        .min().orElse(lista.get(lista.size() - 1).numero());
        rondasActuales = lista;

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
        boolean cerrada = rondaCerrada(numero);
        lblRonda.setText("Ronda " + numero + " de " + torneo.rondas() + " · "
                + (cerrada ? "cerrada" : pendientes == 0 ? "lista para cerrar" : pendientes + " resultados pendientes"));
        tablaPartidas.setItems(FXCollections.observableArrayList(agruparPorMesa(deLaRonda)));

        boolean enCurso = torneo.estado() == EstadoTorneo.EN_CURSO;
        btnCerrarRonda.setText("Cerrar ronda " + numero);
        btnCerrarRonda.setVisible(enCurso && !cerrada);
        btnCerrarRonda.setManaged(enCurso && !cerrada);
        btnCerrarRonda.setDisable(pendientes > 0);
        // Suizo: antes de poner resultados, el árbitro puede cambiar los emparejamientos
        boolean editable = rondas.sePuedeEditar(torneo.id(), numero);
        btnIntercambiar.setVisible(editable);
        btnIntercambiar.setManaged(editable);
        // Suizo: cuando todas las rondas jugadas están cerradas, se empareja la siguiente
        boolean emparejar = rondas.faltaEmparejar(torneo.id());
        btnEmparejar.setText("Emparejar ronda " + (rondasActuales.size() + 1));
        btnEmparejar.setVisible(emparejar);
        btnEmparejar.setManaged(emparejar);

        String comoLeer = torneoDoble()
                ? "Resultados como A – B. En la ida A lleva blancas; en la vuelta, negras."
                : "Pulsa el resultado de cada mesa; se guarda al instante.";
        lblAyudaRonda.setText(!enCurso ? "El torneo ya terminó: los resultados son de solo lectura."
                : emparejar ? "Ronda cerrada. Empareja la siguiente cuando los jugadores estén listos."
                : cerrada ? "Esta ronda está cerrada: sus resultados ya no se pueden cambiar."
                : comoLeer + " «⋯» tiene incomparecencias y borrar.");
    }

    /** Junta las partidas de la misma mesa (juego 1 y juego 2) en una sola fila. */
    private static List<FilaMesa> agruparPorMesa(List<Partida> deLaRonda) {
        Map<Integer, List<Partida>> porMesa = new LinkedHashMap<>(); // conserva el orden de las mesas
        for (Partida p : deLaRonda) {
            porMesa.computeIfAbsent(p.mesa(), m -> new ArrayList<>()).add(p);
        }
        List<FilaMesa> filas = new ArrayList<>();
        for (Map.Entry<Integer, List<Partida>> e : porMesa.entrySet()) {
            List<Partida> juegos = e.getValue(); // ya vienen ordenados por juego (1, 2)
            filas.add(new FilaMesa(e.getKey(), juegos.get(0), juegos.size() > 1 ? juegos.get(1) : null));
        }
        return filas;
    }

    private boolean rondaCerrada(int numero) {
        return rondasActuales.stream().anyMatch(r -> r.numero() == numero && r.cerrada());
    }

    /** ¿Se pueden cambiar los resultados de esta ronda ahora mismo? */
    private boolean editable(int numeroRonda) {
        return torneo.estado() == EstadoTorneo.EN_CURSO && !rondaCerrada(numeroRonda);
    }

    /** Guarda el resultado y refresca la ronda que se está viendo. */
    private void registrar(Partida p, Resultado r) {
        try {
            rondas.registrarResultado(torneo.id(), p.id(), r);
        } catch (ValidacionException e) {
            avisar("No se pudo guardar", e);
        }
        cargarRondas(rondaVisible);
    }

    /** Resultado de una partida visto desde el jugador A (en la vuelta, A lleva negras). */
    private static Resultado desdeA(Partida p, boolean aLlevaBlancas) {
        if (p.resultado() == null) {
            return null;
        }
        return aLlevaBlancas ? p.resultado() : p.resultado().invertido();
    }

    /**
     * Los botones de UNA partida: 1-0 · ½-½ · 0-1 y el menú "⋯". Los botones siempre se leen como
     * "A – B"; al guardar se traduce a blancas/negras según quién lleve blancas en esa partida.
     */
    private class GrupoResultado extends HBox {
        private final Label etiqueta = new Label();
        private final ToggleButton ganaA = boton("1-0");
        private final ToggleButton tablas = boton("½-½");
        private final ToggleButton ganaB = boton("0-1");
        private final MenuButton mas = new MenuButton("⋯");
        private Partida partida;
        private boolean aLlevaBlancas;

        GrupoResultado() {
            super(4);
            setAlignment(Pos.CENTER);
            etiqueta.getStyleClass().add("etiqueta-juego");
            etiqueta.setMinWidth(Region.USE_PREF_SIZE);
            mas.getStyleClass().add("boton-resultado-mas");
            mas.setMinWidth(64); // ancho fijo: "⋯" y "+/−" ocupan lo mismo y las filas no bailan
            mas.setPrefWidth(64);
            // Los botones dicen el resultado desde A; registrarDesdeA lo traduce a blancas/negras
            ganaA.setOnAction(e -> registrarDesdeA(Resultado.GANAN_BLANCAS));
            tablas.setOnAction(e -> registrarDesdeA(Resultado.TABLAS));
            ganaB.setOnAction(e -> registrarDesdeA(Resultado.GANAN_NEGRAS));
            mas.getItems().addAll(
                    opcion("B no se presentó (+/−)", Resultado.INCOMPARECENCIA_NEGRAS),
                    opcion("A no se presentó (−/+)", Resultado.INCOMPARECENCIA_BLANCAS),
                    opcion("Ninguno se presentó (−/−)", Resultado.DOBLE_INCOMPARECENCIA),
                    new SeparatorMenuItem(),
                    opcion("Borrar resultado", null));
            getChildren().addAll(etiqueta, ganaA, tablas, ganaB, mas);
        }

        private ToggleButton boton(String t) {
            ToggleButton b = new ToggleButton(t);
            b.getStyleClass().add("boton-resultado");
            b.setMinWidth(Region.USE_PREF_SIZE); // que nunca se recorte a "..."
            return b;
        }

        private MenuItem opcion(String t, Resultado desdeA) {
            MenuItem item = new MenuItem(t);
            item.setOnAction(e -> registrarDesdeA(desdeA));
            return item;
        }

        /** {@code desdeA} está escrito como si A llevara blancas; en la vuelta se invierte. */
        private void registrarDesdeA(Resultado desdeA) {
            Resultado real = desdeA == null || aLlevaBlancas ? desdeA : desdeA.invertido();
            registrar(partida, real);
        }

        void mostrar(Partida p, boolean aLlevaBlancas, String textoEtiqueta) {
            this.partida = p;
            this.aLlevaBlancas = aLlevaBlancas;
            etiqueta.setText(textoEtiqueta);
            etiqueta.setVisible(textoEtiqueta != null);
            etiqueta.setManaged(textoEtiqueta != null);

            Resultado r = desdeA(p, aLlevaBlancas);
            ganaA.setSelected(r == Resultado.GANAN_BLANCAS);
            tablas.setSelected(r == Resultado.TABLAS);
            ganaB.setSelected(r == Resultado.GANAN_NEGRAS);
            boolean especial = r != null && !r.cuentaParaElo();
            mas.setText(especial ? r.toString().replace(" ", "") : "⋯"); // "+/−" cabe en el botón
            mas.getStyleClass().remove("boton-resultado-mas-activo");
            if (especial) {
                mas.getStyleClass().add("boton-resultado-mas-activo");
            }
        }
    }

    /**
     * Celda de resultado: uno o dos {@link GrupoResultado} (ida y vuelta).
     * Si la ronda está cerrada (o es un bye) solo muestra el resultado como texto.
     */
    private class CeldaResultado extends TableCell<FilaMesa, FilaMesa> {
        private final GrupoResultado ida = new GrupoResultado();
        private final GrupoResultado vuelta = new GrupoResultado();
        private final VBox grupos = new VBox(4, ida, vuelta);
        private final Label texto = new Label();

        CeldaResultado() {
            grupos.setAlignment(Pos.CENTER);
            texto.getStyleClass().add("resultado-texto");
            setAlignment(Pos.CENTER);
        }

        @Override
        protected void updateItem(FilaMesa fila, boolean vacio) {
            super.updateItem(fila, vacio);
            if (vacio || fila == null) {
                setGraphic(null);
                return;
            }
            if (fila.esBye()) {
                texto.setText(fila.doble() ? "Bye (vale por las dos)" : "Bye");
                setGraphic(texto);
                return;
            }
            if (!editable(fila.ida().numeroRonda())) {
                texto.setText(textoSoloLectura(fila));
                setGraphic(texto);
                return;
            }
            ida.mostrar(fila.ida(), true, fila.doble() ? "Ida" : null);
            vuelta.setVisible(fila.doble());
            vuelta.setManaged(fila.doble());
            if (fila.doble()) {
                vuelta.mostrar(fila.vuelta(), false, "Vuelta");
            }
            setGraphic(grupos);
        }

        private String textoSoloLectura(FilaMesa fila) {
            String r1 = texto(desdeA(fila.ida(), true));
            if (!fila.doble()) {
                return r1;
            }
            return "Ida " + r1 + "  ·  Vuelta " + texto(desdeA(fila.vuelta(), false));
        }

        private String texto(Resultado r) {
            return r == null ? "—" : r.toString();
        }
    }    
    // ---------------------------------------------------------------- clasificación

    /** Arma las columnas (según los desempates del torneo) y llena la tabla de posiciones. */
    private void cargarClasificacion(List<Ronda> lista) {
        if (torneo.estado() == EstadoTorneo.BORRADOR) {
            lblClasificacion.setText("La clasificación aparecerá cuando empiece el torneo.");
            tablaClasificacion.getColumns().clear();
            tablaClasificacion.getItems().clear();
            lblLeyenda.setText("");
            return;
        }
        long cerradas = lista.stream().filter(Ronda::cerrada).count();
        lblClasificacion.setText(torneo.estado() == EstadoTorneo.FINALIZADO
                ? "Clasificación final"
                : "Clasificación provisional · " + cerradas + " de " + torneo.rondas() + " rondas cerradas");

        TableColumn<FilaClasificacion, String> colPos = columna("POS.", 60,
                f -> String.valueOf(f.posicion()));
        TableColumn<FilaClasificacion, String> colJugador = columna("JUGADOR", 300, f -> {
            Inscrito i = inscritoPorId.get(f.jugadorId());
            return nombre(f.jugadorId()) + (i != null && i.retirado() ? "  · retirado" : "");
        });
        colJugador.getStyleClass().add("celda-nombre");
        colJugador.setMinWidth(200);
        TableColumn<FilaClasificacion, String> colPts = columna("PTS", 70, f -> Formatos.puntos(f.puntos()));
        colPts.getStyleClass().add("celda-nombre"); // en negrita, como los nombres

        tablaClasificacion.getColumns().setAll(List.of(colPos, colJugador, colPts));
        StringBuilder leyenda = new StringBuilder("Desempates en este orden: ");
        for (Desempate d : torneo.desempates()) {
            tablaClasificacion.getColumns().add(columna(d.abreviatura().toUpperCase(Locale.ROOT), 80,
                    f -> Formatos.puntos(f.desempate(d))));
            leyenda.append(d.abreviatura()).append(" = ").append(d).append(" · ");
        }
        lblLeyenda.setText(leyenda.substring(0, leyenda.length() - 3)); // quita el último " · "

        // La columna del nombre se queda con el espacio que sobra
        double fijas = tablaClasificacion.getColumns().stream()
                .filter(c -> c != colJugador).mapToDouble(TableColumn::getPrefWidth).sum();
        colJugador.prefWidthProperty().bind(tablaClasificacion.widthProperty().subtract(fijas + 18));

        tablaClasificacion.setItems(FXCollections.observableArrayList(rondas.clasificacion(torneo.id())));
    }

    /** Una columna de texto de la clasificación. */
    private static TableColumn<FilaClasificacion, String> columna(String titulo, double ancho,
            Function<FilaClasificacion, String> valor) {
        TableColumn<FilaClasificacion, String> c = new TableColumn<>(titulo);
        c.setPrefWidth(ancho);
        c.setMinWidth(ancho); // que JavaFX no las encoja: la que se estira es la del nombre
        c.setSortable(false); // el orden lo dan los desempates, no se reordena con clic
        c.setCellValueFactory(x -> new ReadOnlyStringWrapper(valor.apply(x.getValue())));
        return c;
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

        // Casilla para sortear los números de salida (lo habitual en un round robin FIDE)
        CheckBox sortear = new CheckBox("Sortear los números de salida (si no, se numeran por Elo)");
        sortear.setVisible(torneo.sistema().esRoundRobin()); // en el suizo siempre se numera por Elo
        sortear.setManaged(torneo.sistema().esRoundRobin());
        Label texto = new Label(msg.toString());
        texto.setWrapText(true);
        texto.setMinHeight(Region.USE_PREF_SIZE); // que el texto largo no se corte con "..."
        VBox contenido = new VBox(12, texto, sortear);

        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION, null, ButtonType.CANCEL, ButtonType.OK);
        confirmar.setHeaderText("¿Iniciar «" + torneo.nombre() + "»?");
        confirmar.getDialogPane().setContent(contenido);
        confirmar.getDialogPane().setPrefWidth(480);
        if (confirmar.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            rondas.iniciar(torneo.id(), sortear.isSelected());
            cargar(torneo.id());                               // recarga todo: estado, botones, rondas
            pestanas.getSelectionModel().select(tabRondas);    // y salta a la pestaña Rondas
        } catch (ValidacionException e) {
            Alert alerta = new Alert(Alert.AlertType.WARNING, String.join("\n", e.errores()));
            alerta.setHeaderText("No se pudo iniciar");
            alerta.showAndWait();
        }
    }
    @FXML
    private void onCerrarRonda() {
        try {
            boolean termino = rondas.cerrarRonda(torneo.id(), rondaVisible);
            if (termino) {
                Alert fin = new Alert(Alert.AlertType.INFORMATION,
                        "Se registraron todas las rondas. La clasificación final y el cálculo de Elo llegan en el sprint 4.");
                fin.setHeaderText("¡Torneo finalizado!");
                fin.showAndWait();
                cargar(torneo.id());
                pestanas.getSelectionModel().select(tabRondas);
            } else {
                cargarRondas(); // salta sola a la siguiente ronda abierta
            }
        } catch (ValidacionException e) {
            avisar("No se pudo cerrar la ronda", e);
        }
    }
    
    /** Diálogo con dos listas: el árbitro elige a dos jugadores de la ronda y se intercambian. */
    @FXML
    private void onIntercambiar() {
        int numero = rondaVisible;
        // Los jugadores de la ronda, en orden de mesa (sin repetir: en los dobles cada uno sale dos veces)
        List<Long> enLaRonda = partidas.stream()
                .filter(p -> p.numeroRonda() == numero)
                .flatMap(p -> p.negrasId() == null ? Stream.of(p.blancasId()) : Stream.of(p.blancasId(), p.negrasId()))
                .distinct().toList();
        StringConverter<Long> comoNombre = new StringConverter<>() {
            @Override
            public String toString(Long id) {
                return id == null ? "" : nombre(id);
            }

            @Override
            public Long fromString(String texto) {
                return null; // no se escribe a mano
            }
        };
        ComboBox<Long> cmbA = new ComboBox<>(FXCollections.observableArrayList(enLaRonda));
        ComboBox<Long> cmbB = new ComboBox<>(FXCollections.observableArrayList(enLaRonda));
        for (ComboBox<Long> c : List.of(cmbA, cmbB)) {
            c.setConverter(comoNombre);
            c.setMaxWidth(Double.MAX_VALUE);
        }
        Label ayuda = new Label("Cada uno pasa a la mesa y al color del otro. "
                + "Si eliges a los dos de una misma mesa, se invierten los colores.");
        ayuda.setWrapText(true);
        ayuda.setMinHeight(Region.USE_PREF_SIZE); // que el texto largo no se corte con "..."
        ayuda.getStyleClass().add("nota");
        VBox contenido = new VBox(10, new Label("Jugador 1"), cmbA, new Label("Jugador 2"), cmbB, ayuda);
        contenido.setPrefWidth(420);

        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle("Intercambiar jugadores");
        dialogo.setHeaderText("Ronda " + numero + ": ¿a quiénes quieres intercambiar?");
        dialogo.getDialogPane().setContent(contenido);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        // OK solo se habilita con dos jugadores distintos elegidos
        dialogo.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(
                cmbA.valueProperty().isNull().or(cmbB.valueProperty().isNull()).or(cmbA.valueProperty().isEqualTo(cmbB.valueProperty())));
        if (dialogo.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        long a = cmbA.getValue();
        long b = cmbB.getValue();
        try {
            List<String> avisos = rondas.revisarIntercambio(torneo.id(), numero, a, b);
            if (!avisos.isEmpty()) {
                Alert confirmar = new Alert(Alert.AlertType.WARNING, String.join("\n", avisos)
                        + "\n\n¿Intercambiar de todos modos?", ButtonType.CANCEL, ButtonType.OK);
                confirmar.setHeaderText("Este cambio rompe una regla del suizo");
                if (confirmar.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                    return;
                }
            }
            rondas.intercambiar(torneo.id(), numero, a, b);
        } catch (ValidacionException e) {
            avisar("No se pudo intercambiar", e);
        }
        cargarRondas(numero);
    }
    
    @FXML
    private void onEmparejar() {
        try {
            int numero = rondas.emparejarSiguiente(torneo.id());
            cargarRondas(numero); // muestra la ronda recién emparejada
        } catch (ValidacionException e) {
            avisar("No se pudo emparejar", e);
        }
    }

    private static void avisar(String titulo, ValidacionException e) {
        Alert alerta = new Alert(Alert.AlertType.WARNING, String.join("\n", e.errores()));
        alerta.setHeaderText(titulo);
        alerta.showAndWait();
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
        if (torneo.estado() == EstadoTorneo.BORRADOR) {
            ejecutar(() -> inscripciones.quitar(torneo.id(), i.jugadorId()));
        } else if (i.retirado()) {
            ejecutar(() -> rondas.reincorporar(torneo.id(), i.jugadorId()));
            cargarRondas();
        } else {
            onRetirar(i);
        }
    }

    /** Confirma y retira: sus partidas pendientes se dan por perdidas y deja de ser emparejado. */
    private void onRetirar(Inscrito i) {
        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION,
                "Sus partidas ya jugadas siguen contando. Las que tenga pendientes se darán por perdidas "
                        + "por incomparecencia y no se le emparejará en las próximas rondas.",
                ButtonType.CANCEL, ButtonType.OK);
        confirmar.setHeaderText("¿Retirar a " + i.jugador().nombreCompleto() + " del torneo?");
        if (confirmar.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        ejecutar(() -> rondas.retirar(torneo.id(), i.jugadorId()));
        cargarRondas(); // sus partidas pendientes cambiaron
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