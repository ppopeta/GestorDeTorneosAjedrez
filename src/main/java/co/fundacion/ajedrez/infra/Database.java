package co.fundacion.ajedrez.infra;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Acceso a la base SQLite. Cada operación abre su conexión y la cierra al terminar
 * (con try-with-resources); para una app de un solo usuario es simple y suficientemente rápido.
 */
public final class Database {

    private final String url;

    public Database(Path archivo) {
        this.url = "jdbc:sqlite:" + archivo.toAbsolutePath();
    }

    public Connection abrir() {
        try {
            Connection con = DriverManager.getConnection(url);
            try (Statement st = con.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
                st.execute("PRAGMA busy_timeout = 5000");
            }
            return con;
        } catch (SQLException e) {
            throw new DatosException("No se pudo abrir la base de datos", e);
        }
    }

    /** Aplica las migraciones pendientes (crea las tablas la primera vez). */
    public void migrar() {
        new Migrador(this).migrar();
    }
}
