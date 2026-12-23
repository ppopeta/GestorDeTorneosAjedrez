package co.fundacion.ajedrez.infra;

import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.service.ImportacionJugadoresService;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.repository.TorneoRepository;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.repository.EloRepository;
import co.fundacion.ajedrez.service.EloService;
import co.fundacion.ajedrez.repository.ConfiguracionRepository;
import co.fundacion.ajedrez.service.ConfiguracionService;
import co.fundacion.ajedrez.service.RespaldoService;

/**
 * Arma los objetos compartidos de la aplicación (base de datos, repositorios, servicios) una sola vez.
 * Los controladores de pantalla los piden con {@code AppContext.get().jugadores()}.
 */
public final class AppContext {

    private static AppContext instancia;

    private final AppPaths paths;
    private final Database database;
    private final JugadorService jugadorService;
    private final ImportacionJugadoresService importacionService;
    private final TorneoService torneoService;
    private final InscripcionService inscripcionService;
    private final RondaService rondaService;
    private final EloService eloService;
    private final ConfiguracionService configuracionService;
    private final RespaldoService respaldoService;

    private AppContext(AppPaths paths) {
        this.paths = paths;
        this.database = new Database(paths.baseDeDatos());
        this.database.migrar();
        this.respaldoService = new RespaldoService(database, paths.respaldos());
        // Las reglas del Elo se leen de Configuración cada vez que se usan (configuracion::eloConfig)
        JugadorRepository jugadorRepo = new JugadorRepository(database);
        this.configuracionService = new ConfiguracionService(new ConfiguracionRepository(database), jugadorRepo);
        ConfiguracionService configuracion = this.configuracionService;
        TorneoRepository torneoRepo = new TorneoRepository(database);
        this.jugadorService = new JugadorService(jugadorRepo, configuracion::eloConfig);
        this.importacionService = new ImportacionJugadoresService(jugadorService);
        this.torneoService = new TorneoService(torneoRepo);
        InscripcionRepository inscripcionRepo = new InscripcionRepository(database);
        this.inscripcionService = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        RondaRepository rondaRepo = new RondaRepository(database);
        this.rondaService = new RondaService(torneoRepo, inscripcionRepo, inscripcionService, rondaRepo);
        this.eloService = new EloService(torneoRepo, inscripcionRepo, rondaRepo, jugadorRepo,
                new EloRepository(database), configuracion::eloConfig);
    }

    public static synchronized AppContext iniciar() {
        if (instancia == null) {
            instancia = new AppContext(AppPaths.desdeSistema());
        }
        return instancia;
    }

    public static AppContext get() {
        if (instancia == null) {
            throw new IllegalStateException("AppContext no se ha iniciado");
        }
        return instancia;
    }

    public AppPaths paths() {
        return paths;
    }

    public Database database() {
        return database;
    }

    public JugadorService jugadores() {
        return jugadorService;
    }
     
    public ImportacionJugadoresService importacion() {
        return importacionService;
    }

    public TorneoService torneos() {
       return torneoService;
    }

    public InscripcionService inscripciones() {
        return inscripcionService;
    }

    public RondaService rondas() {
        return rondaService;
    }
    public RespaldoService respaldos() {
        return respaldoService;
    }

    public ConfiguracionService configuracion() {
        return configuracionService;
    }

    public EloService elo() {
        return eloService;
    }
}
