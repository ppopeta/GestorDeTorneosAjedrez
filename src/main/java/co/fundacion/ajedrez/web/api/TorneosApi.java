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
        return new ClasificacionDto(t.id(), t.nombre(), t.estado().toString(), columnas, filas);
    }

    private TorneoResumenDto resumen(Torneo t) {
        int jugadores = inscripciones.listar(t.id()).size();
        return new TorneoResumenDto(t.id(), t.nombre(), t.fechaInicio().toString(),
                t.fechaFin() == null ? null : t.fechaFin().toString(),
                t.sistema().toString(), t.modalidad().toString(), t.rondas(), jugadores,
                t.estado().name(), t.estado().toString());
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