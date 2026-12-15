package co.fundacion.ajedrez.repository;

import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.infra.DatosException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * SQL de la tabla configuracion (clave → valor, todo como texto). Las reglas y los valores por
 * defecto van en ConfiguracionService.
 */
public class ConfiguracionRepository {

    private final Database db;

    public ConfiguracionRepository(Database db) {
        this.db = db;
    }

    /** Todas las claves guardadas. Las que nunca se guardaron no aparecen. */
    public Map<String, String> leer() {
        Map<String, String> valores = new HashMap<>();
        try (Connection con = db.abrir();
             PreparedStatement ps = con.prepareStatement("SELECT clave, valor FROM configuracion");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                valores.put(rs.getString("clave"), rs.getString("valor"));
            }
            return valores;
        } catch (SQLException e) {
            throw new DatosException("No se pudo leer la configuración", e);
        }
    }

    /** Guarda varias claves a la vez (todas o ninguna). Un valor null borra la clave. */
    public void guardar(Map<String, String> valores) {
        String upsert = """
                INSERT INTO configuracion (clave, valor) VALUES (?, ?)
                ON CONFLICT (clave) DO UPDATE SET valor = excluded.valor""";
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try (PreparedStatement guardar = con.prepareStatement(upsert);
                 PreparedStatement borrar = con.prepareStatement("DELETE FROM configuracion WHERE clave = ?")) {
                for (Map.Entry<String, String> e : valores.entrySet()) {
                    if (e.getValue() == null) {
                        borrar.setString(1, e.getKey());
                        borrar.executeUpdate();
                    } else {
                        guardar.setString(1, e.getKey());
                        guardar.setString(2, e.getValue());
                        guardar.executeUpdate();
                    }
                }
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo guardar la configuración", e);
        }
    }
}
