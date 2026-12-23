package co.fundacion.ajedrez.web;

import co.fundacion.ajedrez.infra.AppContext;
import co.fundacion.ajedrez.service.ImportacionJugadoresService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.api.ConfiguracionApi;
import co.fundacion.ajedrez.web.api.EloApi;
import co.fundacion.ajedrez.web.api.InscripcionesApi;
import co.fundacion.ajedrez.web.api.JugadoresApi;
import co.fundacion.ajedrez.web.api.RankingApi;
import co.fundacion.ajedrez.web.api.RespaldosApi;
import co.fundacion.ajedrez.web.api.ResumenApi;
import co.fundacion.ajedrez.web.api.RondasApi;
import co.fundacion.ajedrez.web.api.TorneosApi;
import co.fundacion.ajedrez.web.dto.ActivoDto;
import co.fundacion.ajedrez.web.dto.ByeDto;
import co.fundacion.ajedrez.web.dto.ConfiguracionDto;
import co.fundacion.ajedrez.web.dto.IniciarDto;
import co.fundacion.ajedrez.web.dto.InscribirDto;
import co.fundacion.ajedrez.web.dto.IntercambioDto;
import co.fundacion.ajedrez.web.dto.JugadorFormDto;
import co.fundacion.ajedrez.web.dto.PresenteDto;
import co.fundacion.ajedrez.web.dto.RespaldosDto;
import co.fundacion.ajedrez.web.dto.ResultadoDto;
import co.fundacion.ajedrez.web.dto.TorneoFormDto;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import java.time.LocalDate;
import java.util.List;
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
        InscripcionesApi inscritos = new InscripcionesApi(ctx.inscripciones());
        RondasApi rondas = new RondasApi(ctx.torneos(), ctx.rondas(), ctx.inscripciones(), ctx.elo(), ctx.respaldos());
        EloApi elo = new EloApi(ctx.torneos(), ctx.inscripciones(), ctx.rondas(), ctx.elo(), ctx.respaldos());
        RespaldosApi respaldos = new RespaldosApi(ctx.respaldos());
        RankingApi ranking = new RankingApi(ctx.elo());
        ConfiguracionApi configuracion = new ConfiguracionApi(ctx.configuracion());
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
        app.delete("/api/torneos/{id}", c -> {
            torneos.eliminar(id(c));
            c.status(204);
        });
        app.get("/api/torneos/{id}/resumen", c -> c.json(torneos.resumen(id(c))));
        app.get("/api/torneos/{id}/clasificacion", c -> c.json(torneos.clasificacion(id(c))));

        // ---- inscripciones (pestaña Inscritos)
        app.get("/api/torneos/{id}/inscritos", c -> c.json(inscritos.listar(id(c))));
        app.get("/api/torneos/{id}/disponibles", c -> c.json(inscritos.disponibles(id(c))));
        app.post("/api/torneos/{id}/inscritos",
                c -> c.json(inscritos.inscribir(id(c), c.bodyAsClass(InscribirDto.class).jugadorId())));
        app.put("/api/torneos/{id}/inscritos/presentes",
                c -> c.json(inscritos.marcarTodos(id(c), c.bodyAsClass(PresenteDto.class).presente())));
        app.put("/api/torneos/{id}/inscritos/{jugadorId}/presente", c -> c.json(inscritos.marcarPresente(
                id(c), jugadorId(c), c.bodyAsClass(PresenteDto.class).presente())));
        app.delete("/api/torneos/{id}/inscritos/{jugadorId}", c -> c.json(inscritos.quitar(id(c), jugadorId(c))));
        app.post("/api/torneos/{id}/inscritos/tarde", c -> {
            ByeDto b = c.bodyAsClass(ByeDto.class);
            c.json(rondas.entrarTarde(id(c), b.jugadorId(), b.puntos()));
        });
        app.post("/api/torneos/{id}/inscritos/{jugadorId}/retirar", c -> c.json(rondas.retirar(id(c), jugadorId(c))));
        app.post("/api/torneos/{id}/inscritos/{jugadorId}/reincorporar",
                c -> c.json(rondas.reincorporar(id(c), jugadorId(c))));

        // ---- rondas (pestaña Rondas)
        app.post("/api/torneos/{id}/iniciar",
                c -> c.json(rondas.iniciar(id(c), c.bodyAsClass(IniciarDto.class).sortear())));
        app.get("/api/torneos/{id}/rondas", c -> c.json(rondas.rondas(id(c))));
        app.put("/api/torneos/{id}/partidas/{partidaId}/resultado", c -> c.json(rondas.registrarResultado(
                id(c), c.pathParamAsClass("partidaId", Long.class).get(),
                c.bodyAsClass(ResultadoDto.class).resultado())));
        app.post("/api/torneos/{id}/partidas/{partidaId}/corregir", c -> c.json(rondas.corregir(
                id(c), c.pathParamAsClass("partidaId", Long.class).get(),
                c.bodyAsClass(ResultadoDto.class).resultado())));
        app.post("/api/torneos/{id}/rondas/{numero}/bye", c -> {
            ByeDto b = c.bodyAsClass(ByeDto.class);
            c.json(rondas.darBye(id(c), numero(c), b.jugadorId(), b.puntos()));
        });
        app.put("/api/torneos/{id}/partidas/{partidaId}/bye", c -> c.json(rondas.cambiarBye(
                id(c), c.pathParamAsClass("partidaId", Long.class).get(), c.bodyAsClass(ByeDto.class).puntos())));
        app.delete("/api/torneos/{id}/partidas/{partidaId}/bye", c -> c.json(rondas.quitarBye(
                id(c), c.pathParamAsClass("partidaId", Long.class).get())));
        app.post("/api/torneos/{id}/rondas/emparejar", c -> c.json(rondas.emparejarSiguiente(id(c))));
        app.post("/api/torneos/{id}/rondas/{numero}/cerrar", c -> c.json(rondas.cerrar(id(c), numero(c))));
        app.post("/api/torneos/{id}/rondas/{numero}/revisar-intercambio", c -> {
            IntercambioDto i = c.bodyAsClass(IntercambioDto.class);
            c.json(rondas.revisarIntercambio(id(c), numero(c), i.a(), i.b()));
        });
        app.post("/api/torneos/{id}/rondas/{numero}/intercambiar", c -> {
            IntercambioDto i = c.bodyAsClass(IntercambioDto.class);
            c.json(rondas.intercambiar(id(c), numero(c), i.a(), i.b()));
        });

        // ---- cierre y Elo
        app.get("/api/torneos/{id}/elo", c -> c.json(elo.cierre(id(c))));
        app.post("/api/torneos/{id}/elo/aplicar", c -> c.json(elo.aplicar(id(c))));

        // ---- ranking: /api/ranking?modalidad=RAPIDO&categoria=SUB_12&sexo=F&soloConPartidas=true
        app.get("/api/ranking", c -> c.json(ranking.ranking(c.queryParam("modalidad"), c.queryParam("categoria"),
                c.queryParam("sexo"), "true".equals(c.queryParam("soloConPartidas")))));

        // ---- configuración
        app.get("/api/configuracion", c -> c.json(configuracion.leer()));
        app.put("/api/configuracion/elo",
                c -> c.json(configuracion.guardarElo(c.bodyAsClass(ConfiguracionDto.EloDto.class))));
        app.put("/api/configuracion/niveles", c -> c.json(configuracion.guardarNiveles(
                List.of(c.bodyAsClass(ConfiguracionDto.NivelDto[].class)))));
        app.put("/api/configuracion/ritmos",
                c -> c.json(configuracion.guardarRitmos(c.bodyAsClass(ConfiguracionDto.RitmosDto.class))));
        app.put("/api/configuracion/fundacion",
                c -> c.json(configuracion.guardarFundacion(c.bodyAsClass(ConfiguracionDto.FundacionDto.class))));

        // ---- copias de seguridad
        app.get("/api/respaldos", c -> c.json(respaldos.listar()));
        app.post("/api/respaldos", c -> c.json(respaldos.crear()));
        app.post("/api/respaldos/restaurar",
                c -> c.json(respaldos.restaurar(c.bodyAsClass(RespaldosDto.RestaurarDto.class).archivo())));

        // ---- jugadores
        app.get("/api/jugadores", c -> c.json(jugadores.listar("true".equals(c.queryParam("inactivos")))));
        // Plantilla e importación: antes de /{id} para que "plantilla" no se tome como un id
        app.get("/api/jugadores/clubes", c -> c.json(jugadores.clubes())); // antes que {id}
        app.get("/api/jugadores/plantilla", c -> c.contentType("text/csv; charset=utf-8")
                .header("Content-Disposition", "attachment; filename=\"plantilla-jugadores.csv\"")
                .result(ImportacionJugadoresService.plantilla()));
        // El cuerpo es el archivo tal cual (bytes): Java averigua si viene en UTF-8 o en ANSI de Excel
        app.post("/api/jugadores/importar", c -> c.json(ctx.importacion().importar(c.bodyAsBytes())));
        app.get("/api/jugadores/{id}", c -> c.json(jugadores.detalle(id(c))));
        app.post("/api/jugadores", c -> c.status(201).json(jugadores.crear(c.bodyAsClass(JugadorFormDto.class))));
        app.put("/api/jugadores/{id}/activo",
                c -> c.json(jugadores.cambiarActivo(id(c), c.bodyAsClass(ActivoDto.class).activo())));
        app.delete("/api/jugadores/{id}", c -> {
            jugadores.eliminar(id(c));
            c.status(204);
        });
        app.put("/api/jugadores/{id}", c -> c.json(jugadores.actualizar(id(c), c.bodyAsClass(JugadorFormDto.class))));
        // ?id=5 cuando se está editando (para no compararlo consigo mismo)
        app.post("/api/jugadores/duplicados", c -> c.json(jugadores.duplicados(
                c.queryParamAsClass("id", Long.class).allowNullable().get(), c.bodyAsClass(JugadorFormDto.class))));
    }

    /** El {id} de la ruta como número (si no es un número, Javalin responde 400 solo). */
    private static long id(io.javalin.http.Context c) {
        return c.pathParamAsClass("id", Long.class).get();
    }

    private static long jugadorId(io.javalin.http.Context c) {
        return c.pathParamAsClass("jugadorId", Long.class).get();
    }

    private static int numero(io.javalin.http.Context c) {
        return c.pathParamAsClass("numero", Integer.class).get();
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