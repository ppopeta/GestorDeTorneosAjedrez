package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.domain.clasificacion.FilaClasificacion;
import co.fundacion.ajedrez.domain.model.Desempate;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.ClasificacionDto;
import co.fundacion.ajedrez.web.dto.ClasificacionDto.DesempateDto;
import co.fundacion.ajedrez.web.dto.ClasificacionDto.FilaDto;
import co.fundacion.ajedrez.web.dto.TorneoResumenDto;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.web.dto.OpcionesTorneoDto;
import co.fundacion.ajedrez.web.dto.OpcionesTorneoDto.Opcion;
import co.fundacion.ajedrez.web.dto.TorneoDatosDto;
import co.fundacion.ajedrez.web.dto.TorneoFormDto;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lo que la interfaz web pide sobre torneos. Traduce entre los servicios y los DTO que viajan como JSON.
 *
 * <p>No sabe nada de HTTP ni de Javalin: así se prueba con tests normales. {@code ServidorWeb} solo
 * conecta cada ruta con uno de estos métodos.
 */
public class TorneosApi {

    private final TorneoService torneos;
    private final InscripcionService inscripciones;
    private final RondaService rondas;

    public TorneosApi(TorneoService torneos, InscripcionService inscripciones, RondaService rondas) {
        this.torneos = torneos;
        this.inscripciones = inscripciones;
        this.rondas = rondas;
    }

    /** GET /api/torneos — los más recientes primero. */
    public List<TorneoResumenDto> listar() {
        return torneos.listar().stream()
                .sorted(Comparator.comparing(Torneo::fechaInicio).reversed())
                .map(this::resumen)
                .toList();
    }
    /** GET /api/torneos/{id}/resumen — la cabecera de la página del torneo. */
    public TorneoResumenDto resumen(long torneoId) {
        return resumen(torneo(torneoId));
    }

    /** GET /api/torneos/{id}/clasificacion */
    public ClasificacionDto clasificacion(long torneoId) {
        Torneo t = torneo(torneoId);
        Map<Long, Inscrito> inscritos = inscripciones.listar(torneoId).stream()
                .collect(Collectors.toMap(i -> i.jugador().id(), Function.identity()));

        List<DesempateDto> columnas = t.desempates().stream()
                .map(d -> new DesempateDto(d.name(), d.abreviatura(), d.toString()))
                .toList();
        List<FilaDto> filas = rondas.clasificacion(torneoId).stream()
                .map(f -> fila(f, inscritos.get(f.jugadorId()), t.desempates()))
                .toList();
        int cerradas = (int) rondas.listarRondas(torneoId).stream().filter(r -> r.cerrada()).count();
        return new ClasificacionDto(t.id(), t.nombre(), t.estado().toString(), cerradas, columnas, filas);
    }
    /** GET /api/torneos/opciones — lo que se puede elegir en el formulario. */
    public OpcionesTorneoDto opciones() {
        List<Opcion> sistemas = Arrays.stream(SistemaJuego.values())
                .map(s -> new Opcion(s.name(), s.toString(), null, s.esRoundRobin(),
                        Torneo.desempatesPorDefecto(s).stream().map(Desempate::name).toList()))
                .toList();
        List<Opcion> modalidades = Arrays.stream(Modalidad.values())
                .map(m -> new Opcion(m.name(), m.toString(), null, false, List.of()))
                .toList();
        List<Opcion> desempates = Arrays.stream(Desempate.values())
                .map(d -> new Opcion(d.name(), d.toString(), d.abreviatura(), false, List.of()))
                .toList();
        return new OpcionesTorneoDto(sistemas, modalidades, desempates, TorneoService.MAX_RONDAS_SUIZO);
    }

    /** GET /api/torneos/{id} — los datos para editar. */
    public TorneoDatosDto datos(long torneoId) {
        Torneo t = torneo(torneoId);
        Puntuacion p = t.puntuacion();
        TorneoFormDto form = new TorneoFormDto(t.nombre(), t.lugar(), t.fechaInicio().toString(),
                t.fechaFin() == null ? null : t.fechaFin().toString(), t.sistema().name(), t.modalidad().name(),
                t.ritmo(), t.rondas(), t.valederoElo(), p.victoria(), p.tablas(), p.derrota(), p.bye(),
                t.desempates().stream().map(Desempate::name).toList());
        return new TorneoDatosDto(t.id(), t.estado().name(), t.estado().editable(), form);
    }

    /** POST /api/torneos — el torneo nace en BORRADOR. */
    public TorneoDatosDto crear(TorneoFormDto form) {
        Torneo creado = torneos.crear(torneo(null, form, EstadoTorneo.BORRADOR));
        return datos(creado.id());
    }

    /** PUT /api/torneos/{id} */
    public TorneoDatosDto actualizar(long torneoId, TorneoFormDto form) {
        Torneo actual = torneo(torneoId);
        torneos.actualizar(torneo(torneoId, form, actual.estado()));
        return datos(torneoId);
    }

    /** DELETE /api/torneos/{id} — solo en borrador */
    public void eliminar(long torneoId) {
        torneos.eliminar(torneoId);
    }

    /** Formulario → modelo. Los errores de formato se vuelven mensajes para el usuario. */
    private static Torneo torneo(Long id, TorneoFormDto f, EstadoTorneo estado) {
        Puntuacion puntuacion;
        try {
            puntuacion = new Puntuacion(f.victoria(), f.tablas(), f.derrota(), f.bye());
        } catch (IllegalArgumentException e) {
            throw new ValidacionException(List.of("Puntuación inválida: " + e.getMessage() + "."));
        }
        List<Desempate> desempates = f.desempates() == null ? List.of()
                : f.desempates().stream().map(c -> enumeracion(Desempate.class, c, "desempate")).toList();
        return new Torneo(id, f.nombre(), f.lugar(), fecha(f.fechaInicio(), "inicio"), fecha(f.fechaFin(), "fin"),
                enumeracion(SistemaJuego.class, f.sistema(), "sistema"),
                enumeracion(Modalidad.class, f.modalidad(), "modalidad"), f.ritmo(), f.rondas(), f.valederoElo(),
                puntuacion, desempates, estado);
    }

    /** "SUIZO" → SistemaJuego.SUIZO; vacío → null (el servicio dirá "Elige el sistema de juego"). */
    private static <E extends Enum<E>> E enumeracion(Class<E> tipo, String codigo, String que) {
        if (codigo == null || codigo.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, codigo);
        } catch (IllegalArgumentException e) {
            throw new ValidacionException(List.of("Valor desconocido para " + que + ": " + codigo));
        }
    }

    private static LocalDate fecha(String texto, String cual) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new ValidacionException(List.of("La fecha de " + cual + " no es válida."));
        }
    }  

    private TorneoResumenDto resumen(Torneo t) {
        int jugadores = inscripciones.listar(t.id()).size();
        return new TorneoResumenDto(t.id(), t.nombre(), t.fechaInicio().toString(),
                t.fechaFin() == null ? null : t.fechaFin().toString(),
                t.sistema().toString(), t.modalidad().toString(), t.rondas(), jugadores,
                t.estado().name(), t.estado().toString(), t.lugar(), t.ritmo(), t.valederoElo());
    }

    private static FilaDto fila(FilaClasificacion f, Inscrito i, List<Desempate> orden) {
        Map<String, Double> valores = new LinkedHashMap<>();
        for (Desempate d : orden) {
            valores.put(d.name(), f.desempate(d));
        }
        return new FilaDto(f.posicion(), f.jugadorId(), i.jugador().nombreCompleto(), i.eloAlInscribir(),
                i.retirado(), f.puntos(), valores);
    }

    private Torneo torneo(long id) {
        return torneos.buscar(id).orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
    }
}