package co.fundacion.ajedrez.web;

import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.api.TorneosApi;
import co.fundacion.ajedrez.web.dto.JugadorFormDto;
import co.fundacion.ajedrez.web.dto.TorneoFormDto;
import co.fundacion.ajedrez.web.api.ResumenApi;
import java.time.LocalDate;
import co.fundacion.ajedrez.web.api.JugadoresApi;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import java.util.Map;

/**
 * Servidor web local: expone los servicios como JSON en /api y sirve la interfaz (carpeta "web" del
 * classpath). Solo escucha en 127.0.0.1, así que ningún otro equipo puede conectarse.
 *
 * <p>Aquí solo se conecta cada ruta con su método en las clases de {@code web.api}: la lógica de
 * traducción vive allí, donde se puede probar sin servidor.
 */
public final class ServidorWeb {

    private final Javalin app;

    public ServidorWeb(AppContext ctx) {
        TorneosApi torneos = new TorneosApi(ctx.torneos(), ctx.inscripciones(), ctx.rondas());
        JugadoresApi jugadores = new JugadoresApi(ctx.jugadores(), ctx.elo());
        ResumenApi resumen = new ResumenApi(ctx.torneos(), ctx.inscripciones(), ctx.rondas(), ctx.jugadores());

        this.app = Javalin.create(config -> config.staticFiles.add("/web", Location.CLASSPATH));

        // Un error de validación del servicio llega al navegador como 400 con la lista de mensajes
        app.exception(ValidacionException.class,
                (e, c) -> c.status(400).json(Map.of("errores", e.errores())));
        // ---- resumen (tarjetas de la pantalla Torneos)
        app.get("/api/resumen", c -> c.json(resumen.resumen(LocalDate.now())));

        // ---- torneos
        app.get("/api/torneos", c -> c.json(torneos.listar()));
        app.get("/api/torneos/opciones", c -> c.json(torneos.opciones())); // antes que {id}: "opciones" no es un número
        app.get("/api/torneos/{id}", c -> c.json(torneos.datos(id(c))));
        app.post("/api/torneos", c -> c.status(201).json(torneos.crear(c.bodyAsClass(TorneoFormDto.class))));
        app.put("/api/torneos/{id}", c -> c.json(torneos.actualizar(id(c), c.bodyAsClass(TorneoFormDto.class))));
        app.get("/api/torneos/{id}/clasificacion", c -> c.json(torneos.clasificacion(id(c))));
    
        // ---- jugadores
        app.get("/api/jugadores", c -> c.json(jugadores.listar()));
        app.get("/api/jugadores/{id}", c -> c.json(jugadores.detalle(id(c))));
        app.post("/api/jugadores", c -> c.status(201).json(jugadores.crear(c.bodyAsClass(JugadorFormDto.class))));
        app.put("/api/jugadores/{id}", c -> c.json(jugadores.actualizar(id(c), c.bodyAsClass(JugadorFormDto.class))));
        // ?id=5 cuando se está editando (para no compararlo consigo mismo)
        app.post("/api/jugadores/duplicados", c -> c.json(jugadores.duplicados(
                c.queryParamAsClass("id", Long.class).allowNullable().get(), c.bodyAsClass(JugadorFormDto.class))));
    }

    /** El {id} de la ruta como número (si no es un número, Javalin responde 400 solo). */
    private static long id(io.javalin.http.Context c) {
        return c.pathParamAsClass("id", Long.class).get();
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
}