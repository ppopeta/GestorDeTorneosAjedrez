package co.fundacion.ajedrez.repository;

import co.fundacion.ajedrez.domain.model.Desempate;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.infra.DatosException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** SQL de la tabla torneo. Solo guarda y lee: las reglas van en TorneoService. */
public class TorneoRepository {

    private final Database db;

    public TorneoRepository(Database db) {
        this.db = db;
    }

    /** Inserta el torneo y lo devuelve con el id que le asignó la base de datos. */
    public Torneo insertar(Torneo t) {
        String sql = """
                INSERT INTO torneo (nombre, lugar, fecha_inicio, fecha_fin, sistema, modalidad, ritmo, rondas,
                                    valedero_elo, pts_victoria, pts_tablas, pts_derrota, pts_bye, desempates, estado)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id""";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            llenar(ps, t);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return t.conId(rs.getLong(1));
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo guardar el torneo", e);
        }
    }

    public void actualizar(Torneo t) {
        String sql = """
                UPDATE torneo SET nombre = ?, lugar = ?, fecha_inicio = ?, fecha_fin = ?, sistema = ?, modalidad = ?,
                                  ritmo = ?, rondas = ?, valedero_elo = ?, pts_victoria = ?, pts_tablas = ?,
                                  pts_derrota = ?, pts_bye = ?, desempates = ?, estado = ?
                WHERE id = ?""";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            llenar(ps, t);
            ps.setLong(16, t.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo actualizar el torneo", e);
        }
    }

    public Optional<Torneo> buscarPorId(long id) {
        try (Connection con = db.abrir();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM torneo WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo leer el torneo " + id, e);
        }
    }

    /** Todos los torneos, del más reciente al más antiguo. */
    public List<Torneo> listar() {
        String sql = "SELECT * FROM torneo ORDER BY fecha_inicio DESC, id DESC";
        try (Connection con = db.abrir();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Torneo> lista = new ArrayList<>();
            while (rs.next()) {
                lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DatosException("No se pudo listar los torneos", e);
        }
    }

    public void cambiarEstado(long id, EstadoTorneo estado) {
        try (Connection con = db.abrir();
             PreparedStatement ps = con.prepareStatement("UPDATE torneo SET estado = ? WHERE id = ?")) {
            ps.setString(1, estado.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo cambiar el estado del torneo", e);
        }
    }

    /**
     * Borra un torneo con sus inscripciones (y rondas, si las hubiera), todo o nada. El servicio solo lo
     * permite en borrador, cuando todavía no hay partidas ni Elo aplicado.
     */
    public void eliminar(long id) {
        String[] sentencias = {
            "DELETE FROM partida WHERE ronda_id IN (SELECT id FROM ronda WHERE torneo_id = ?)",
            "DELETE FROM ronda WHERE torneo_id = ?",
            "DELETE FROM inscripcion WHERE torneo_id = ?",
            "DELETE FROM torneo WHERE id = ?",
        };
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try {
                for (String sql : sentencias) {
                    try (PreparedStatement ps = con.prepareStatement(sql)) {
                        ps.setLong(1, id);
                        ps.executeUpdate();
                    }
                }
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo eliminar el torneo", e);
        }
    }

    /** Pasa los datos del objeto Java a los "?" del SQL, en el mismo orden de las columnas. */
    private static void llenar(PreparedStatement ps, Torneo t) throws SQLException {
        ps.setString(1, t.nombre());
        ps.setString(2, t.lugar());
        ps.setString(3, t.fechaInicio().toString());
        ps.setString(4, t.fechaFin() == null ? null : t.fechaFin().toString());
        ps.setString(5, t.sistema().name());
        ps.setString(6, t.modalidad().name());
        ps.setString(7, t.ritmo());
        ps.setInt(8, t.rondas());
        ps.setInt(9, t.valederoElo() ? 1 : 0);
        Puntuacion p = t.puntuacion();
        ps.setDouble(10, p.victoria());
        ps.setDouble(11, p.tablas());
        ps.setDouble(12, p.derrota());
        ps.setDouble(13, p.bye());
        ps.setString(14, t.desempates().stream().map(Desempate::name).collect(Collectors.joining(",")));
        ps.setString(15, t.estado().name());
    }

    /** Lo contrario de llenar: convierte una fila de la tabla en un objeto Torneo. */
    private static Torneo mapear(ResultSet rs) throws SQLException {
        String fin = rs.getString("fecha_fin");
        String des = rs.getString("desempates");
        List<Desempate> desempates = des == null || des.isBlank()
                ? List.of()
                : Arrays.stream(des.split(",")).map(String::trim).map(Desempate::valueOf).toList();
        Puntuacion puntuacion = new Puntuacion(
                rs.getDouble("pts_victoria"), rs.getDouble("pts_tablas"),
                rs.getDouble("pts_derrota"), rs.getDouble("pts_bye"));
        return new Torneo(
                rs.getLong("id"),
                rs.getString("nombre"),
                rs.getString("lugar"),
                LocalDate.parse(rs.getString("fecha_inicio")),
                fin == null ? null : LocalDate.parse(fin),
                SistemaJuego.valueOf(rs.getString("sistema")),
                Modalidad.valueOf(rs.getString("modalidad")),
                rs.getString("ritmo"),
                rs.getInt("rondas"),
                rs.getInt("valedero_elo") == 1,
                puntuacion,
                desempates,
                EstadoTorneo.valueOf(rs.getString("estado")));
    }
}