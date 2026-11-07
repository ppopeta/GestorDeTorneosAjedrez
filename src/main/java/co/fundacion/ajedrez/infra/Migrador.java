package co.fundacion.ajedrez.infra;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Migraciones de esquema, al estilo Flyway pero mínimo.
 *
 * <p>Los scripts viven en {@code src/main/resources/db/migration/} con nombre {@code V<n>__descripcion.sql}
 * y deben estar listados, en orden, en {@code db/migration/migraciones.txt}. Al arrancar se ejecutan los que
 * aún no estén en la tabla {@code schema_version}. Una migración ya publicada NUNCA se edita: los cambios van
 * en un archivo nuevo (V2, V3...).
 */
final class Migrador {

    private static final String CARPETA = "/db/migration/";
    private static final Pattern NOMBRE = Pattern.compile("V(\\d+)__(.+)\\.sql");

    private final Database db;

    Migrador(Database db) {
        this.db = db;
    }

    void migrar() {
        try (Connection con = db.abrir()) {
            crearTablaVersiones(con);
            int actual = versionActual(con);
            for (String archivo : listar()) {
                Matcher m = NOMBRE.matcher(archivo);
                if (!m.matches()) {
                    throw new IllegalStateException("Nombre de migración inválido: " + archivo);
                }
                int version = Integer.parseInt(m.group(1));
                if (version > actual) {
                    aplicar(con, version, m.group(2).replace('_', ' '), leer(archivo));
                }
            }
        } catch (SQLException e) {
            throw new DatosException("Falló la migración de la base de datos", e);
        }
    }

    private static void crearTablaVersiones(Connection con) throws SQLException {
        try (Statement st = con.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS schema_version (
                      version     INTEGER PRIMARY KEY,
                      descripcion TEXT NOT NULL,
                      aplicada    TEXT NOT NULL
                    )""");
        }
    }

    private static int versionActual(Connection con) throws SQLException {
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void aplicar(Connection con, int version, String descripcion, String sql) throws SQLException {
        con.setAutoCommit(false);
        try (Statement st = con.createStatement()) {
            for (String sentencia : dividir(sql)) {
                st.execute(sentencia);
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO schema_version (version, descripcion, aplicada) VALUES (?, ?, ?)")) {
                ps.setInt(1, version);
                ps.setString(2, descripcion);
                ps.setString(3, LocalDateTime.now().toString());
                ps.executeUpdate();
            }
            con.commit();
        } catch (SQLException e) {
            con.rollback();
            throw e;
        } finally {
            con.setAutoCommit(true);
        }
    }

    /** Separa el script por ';' al final de línea e ignora comentarios "--". */
    static List<String> dividir(String sql) {
        String sinComentarios = sql.lines()
                .map(l -> {
                    int i = l.indexOf("--");
                    return i >= 0 ? l.substring(0, i) : l;
                })
                .collect(Collectors.joining("\n"));
        List<String> sentencias = new ArrayList<>();
        for (String parte : sinComentarios.split(";\\s*(\\n|$)")) {
            if (!parte.isBlank()) {
                sentencias.add(parte.trim());
            }
        }
        return sentencias;
    }

    private static List<String> listar() {
        return leer("migraciones.txt").lines()
                .map(String::trim)
                .filter(l -> !l.isEmpty() && !l.startsWith("#"))
                .toList();
    }

    private static String leer(String archivo) {
        try (InputStream in = Migrador.class.getResourceAsStream(CARPETA + archivo)) {
            if (in == null) {
                throw new IllegalStateException("No se encontró " + CARPETA + archivo);
            }
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                return r.lines().collect(Collectors.joining("\n"));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
