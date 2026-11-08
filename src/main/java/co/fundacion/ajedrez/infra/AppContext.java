package co.fundacion.ajedrez.infra;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.repository.TorneoRepository;
import co.fundacion.ajedrez.service.TorneoService;

/**
 * Arma los objetos compartidos de la aplicación (base de datos, repositorios, servicios) una sola vez.
 * Los controladores de pantalla los piden con {@code AppContext.get().jugadores()}.
 */
public final class AppContext {

    private static AppContext instancia;

    private final AppPaths paths;
    private final Database database;
    private final JugadorService jugadorService;
    private final TorneoService torneoService;

    private AppContext(AppPaths paths) {
        this.paths = paths;
        this.database = new Database(paths.baseDeDatos());
        this.database.migrar();
        this.jugadorService = new JugadorService(new JugadorRepository(database), EloConfig.porDefecto());
        this.torneoService = new TorneoService(new TorneoRepository(database));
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
     
    public TorneoService torneos() {
       return torneoService;
    }
}
