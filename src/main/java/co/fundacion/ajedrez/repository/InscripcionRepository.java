package co.fundacion.ajedrez.repository;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Sexo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.infra.DatosException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** SQL de la tabla inscripcion (qué jugadores están en qué torneo). */
public class InscripcionRepository {

    private final Database db;

    public InscripcionRepository(Database db) {
        this.db = db;
    }

    /** Inscritos del torneo con sus datos de jugador, ordenados por número de salida. */
    public List<Inscrito> listar(long torneoId) {
        String sql = """
                SELECT i.*, j.*
                FROM inscripcion i
                JOIN jugador j ON j.id = i.jugador_id
                WHERE i.torneo_id = ?
                ORDER BY i.numero_salida IS NULL, i.numero_salida, j.apellidos COLLATE NOCASE""";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, torneoId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Inscrito> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo listar los inscritos", e);
        }
    }

    public boolean estaInscrito(long torneoId, long jugadorId) {
        String sql = "SELECT 1 FROM inscripcion WHERE torneo_id = ? AND jugador_id = ?";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, torneoId);
            ps.setLong(2, jugadorId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo consultar la inscripción", e);
        }
    }

    public void inscribir(long torneoId, long jugadorId, Integer elo) {
        String sql = "INSERT INTO inscripcion (torneo_id, jugador_id, elo_al_inscribir) VALUES (?, ?, ?)";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, torneoId);
            ps.setLong(2, jugadorId);
            if (elo == null) {
                ps.setNull(3, Types.INTEGER);
            } else {
                ps.setInt(3, elo);
            }
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo inscribir al jugador", e);
        }
    }

    public void quitar(long torneoId, long jugadorId) {
        String sql = "DELETE FROM inscripcion WHERE torneo_id = ? AND jugador_id = ?";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, torneoId);
            ps.setLong(2, jugadorId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo quitar la inscripción", e);
        }
    }

    /** Marca a un inscrito como retirado (o lo vuelve a activar). */
    public void marcarRetirado(long torneoId, long jugadorId, boolean retirado) {
        String sql = "UPDATE inscripcion SET estado = ? WHERE torneo_id = ? AND jugador_id = ?";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, retirado ? "RETIRADO" : "ACTIVO");
            ps.setLong(2, torneoId);
            ps.setLong(3, jugadorId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo cambiar el estado del inscrito", e);
        }
    }
    public void marcarPresente(long torneoId, long jugadorId, boolean presente) {
        String sql = "UPDATE inscripcion SET presente = ? WHERE torneo_id = ? AND jugador_id = ?";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, presente ? 1 : 0);
            ps.setLong(2, torneoId);
            ps.setLong(3, jugadorId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo marcar la asistencia", e);
        }
    }

    /**
     * Guarda los números de salida de todos los inscritos a la vez, en una transacción:
     * o se guardan todos o ninguno.
     */
    public void guardarNumeros(long torneoId, Map<Long, Integer> numeroPorJugador) {
        String sql = "UPDATE inscripcion SET numero_salida = ? WHERE torneo_id = ? AND jugador_id = ?";
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                for (Map.Entry<Long, Integer> e : numeroPorJugador.entrySet()) {
                    ps.setInt(1, e.getValue());
                    ps.setLong(2, torneoId);
                    ps.setLong(3, e.getKey());
                    ps.addBatch();
                }
                ps.executeBatch();
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo numerar a los inscritos", e);
        }
    }

    /**
     * Vuelve a tomar la "foto" del Elo de todos los inscritos (al iniciar el torneo), en una transacción.
     * Un valor null significa "sin Elo".
     */
    public void actualizarElos(long torneoId, Map<Long, Integer> eloPorJugador) {
        String sql = "UPDATE inscripcion SET elo_al_inscribir = ? WHERE torneo_id = ? AND jugador_id = ?";
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                for (Map.Entry<Long, Integer> e : eloPorJugador.entrySet()) {
                    if (e.getValue() == null) {
                        ps.setNull(1, Types.INTEGER);
                    } else {
                        ps.setInt(1, e.getValue());
                    }
                    ps.setLong(2, torneoId);
                    ps.setLong(3, e.getKey());
                    ps.addBatch();
                }
                ps.executeBatch();
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo actualizar el Elo de los inscritos", e);
        }
    }

    private static Inscrito mapear(ResultSet rs) throws SQLException {
        String fecha = rs.getString("fecha_nacimiento");
        String sexo = rs.getString("sexo");
        Jugador j = new Jugador(
                rs.getLong("jugador_id"),
                rs.getString("nombres"),
                rs.getString("apellidos"),
                rs.getString("documento"),
                fecha == null ? null : LocalDate.parse(fecha),
                sexo == null ? null : Sexo.valueOf(sexo),
                rs.getString("club"),
                rs.getString("fide_id"),
                rs.getString("telefono"),
                rs.getInt("activo") == 1,
                rs.getString("nivel"));
        int numero = rs.getInt("numero_salida");
        Integer numeroSalida = rs.wasNull() ? null : numero;
        int elo = rs.getInt("elo_al_inscribir");
        Integer eloAlInscribir = rs.wasNull() ? null : elo;
        return new Inscrito(
                rs.getLong("torneo_id"),
                j,
                numeroSalida,
                eloAlInscribir,
                rs.getInt("presente") == 1,
                "RETIRADO".equals(rs.getString("estado")));
    }
}