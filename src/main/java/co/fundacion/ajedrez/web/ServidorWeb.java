package co.fundacion.ajedrez.web;

import co.fundacion.ajedrez.domain.clasificacion.FilaClasificacion;
import co.fundacion.ajedrez.domain.model.Desempate;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.ClasificacionDto;
import co.fundacion.ajedrez.web.dto.ClasificacionDto.DesempateDto;
import co.fundacion.ajedrez.web.dto.ClasificacionDto.FilaDto;
import co.fundacion.ajedrez.web.dto.TorneoResumenDto;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Servidor web local: expone los servicios como JSON en /api y sirve la interfaz (carpeta "web" del
 * classpath). Solo escucha en 127.0.0.1, así que ningún otro equipo puede conectarse.
 */
public final class ServidorWeb {

    private final Javalin app;
    private final AppContext ctx;

    public ServidorWeb(AppContext ctx) {
        this.ctx = ctx;
        this.app = Javalin.create(config -> config.staticFiles.add("/web", Location.CLASSPATH));

        // Un error de validación del servicio llega al navegador como 400 con la lista de mensajes
        app.exception(ValidacionException.class,
                (e, c) -> c.status(400).json(Map.of("errores", e.errores())));

        app.get("/api/torneos", c -> c.json(torneos()));
        app.get("/api/torneos/{id}/clasificacion",
                c -> c.json(clasificacion(c.pathParamAsClass("id", Long.class).get())));
    }

    /**
     * Arranca y devuelve el puerto. Normalmente el sistema elige uno libre (puerto 0); en desarrollo
     * se fija con -Dajedrez.puerto=7070 para que Vite (npm run dev) sepa adónde mandar /api.
     */
    public int iniciar() {
        app.start("127.0.0.1", Integer.getInteger("ajedrez.puerto", 0));
        return app.port();
    }

    public void detener() {
        app.stop();
    }

    // ------------------------------------------------------------- rutas

    private List<TorneoResumenDto> torneos() {
        return ctx.torneos().listar().stream()
                .map(t -> new TorneoResumenDto(t.id(), t.nombre(), t.sistema().toString(), t.estado().toString()))
                .toList();
    }

    private ClasificacionDto clasificacion(long torneoId) {
        Torneo t = ctx.torneos().buscar(torneoId)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
        Map<Long, Inscrito> inscritos = ctx.inscripciones().listar(torneoId).stream()
                .collect(Collectors.toMap(i -> i.jugador().id(), Function.identity()));

        List<DesempateDto> columnas = t.desempates().stream()
                .map(d -> new DesempateDto(d.name(), d.abreviatura(), d.toString()))
                .toList();
        List<FilaDto> filas = ctx.rondas().clasificacion(torneoId).stream()
                .map(f -> fila(f, inscritos.get(f.jugadorId()), t.desempates()))
                .toList();
        return new ClasificacionDto(t.id(), t.nombre(), t.estado().toString(), columnas, filas);
    }

    private static FilaDto fila(FilaClasificacion f, Inscrito i, List<Desempate> orden) {
        Map<String, Double> valores = new LinkedHashMap<>();
        for (Desempate d : orden) {
            valores.put(d.name(), f.desempate(d));
        }
        return new FilaDto(f.posicion(), f.jugadorId(), i.jugador().nombreCompleto(), i.eloAlInscribir(),
                i.retirado(), f.puntos(), valores);
    }
}