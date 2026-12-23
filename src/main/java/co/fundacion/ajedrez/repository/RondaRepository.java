package co.fundacion.ajedrez.repository;

import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.Ronda;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.infra.DatosException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** SQL de las tablas ronda y partida. */
public class RondaRepository {

    /** Una partida lista para guardar: ids de jugadores reales (no números de salida). */
    public record PartidaNueva(int mesa, int juego, long blancasId, Long negrasId, Resultado resultado) {
    }
    /** Nuevos jugadores de una partida ya guardada (editor manual de emparejamientos). */
    public record CambioJugadores(long partidaId, long blancasId, Long negrasId) {
    }

    /** Una ronda lista para guardar, con sus partidas. */
    public record RondaNueva(int numero, List<PartidaNueva> partidas) {
    }

    private final Database db;

    public RondaRepository(Database db) {
        this.db = db;
    }

    /**
     * Inicia el torneo en UNA sola transacción: guarda las rondas que ya se conocen con sus partidas
     * y pasa el torneo a EN_CURSO. Si algo falla, no queda nada a medias.
     *
     * @param totalRondas cuántas rondas tendrá el torneo en total. En round robin son todas las que
     *                    se guardan; en suizo solo se guarda la 1 y las demás se agregan después
     */
    public void guardarInicio(long torneoId, int totalRondas, List<RondaNueva> rondas) {
        String sqlTorneo = "UPDATE torneo SET estado = 'EN_CURSO', rondas = ? WHERE id = ?";
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try (PreparedStatement psTorneo = con.prepareStatement(sqlTorneo)) {
                for (RondaNueva r : rondas) {
                    insertarRonda(con, torneoId, r);
                }
                psTorneo.setInt(1, totalRondas);
                psTorneo.setLong(2, torneoId);
                psTorneo.executeUpdate();
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo iniciar el torneo", e);
        }
    }

    /** Agrega UNA ronda nueva (suizo: la siguiente ronda emparejada), en una transacción. */
    public void agregarRonda(long torneoId, RondaNueva ronda) {
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try {
                insertarRonda(con, torneoId, ronda);
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo guardar la ronda " + ronda.numero(), e);
        }
    }

    /** Inserta una ronda y sus partidas usando la conexión (y la transacción) de quien llama. */
    private static void insertarRonda(Connection con, long torneoId, RondaNueva r) throws SQLException {
        String sqlRonda = "INSERT INTO ronda (torneo_id, numero) VALUES (?, ?) RETURNING id";
        String sqlPartida = """
                INSERT INTO partida (ronda_id, mesa, juego, blancas_id, negras_id, resultado)
                VALUES (?, ?, ?, ?, ?, ?)""";
        long rondaId;
        try (PreparedStatement psRonda = con.prepareStatement(sqlRonda)) {
            psRonda.setLong(1, torneoId);
            psRonda.setInt(2, r.numero());
            try (ResultSet rs = psRonda.executeQuery()) {
                rs.next();
                rondaId = rs.getLong(1);
            }
        }
        try (PreparedStatement psPartida = con.prepareStatement(sqlPartida)) {
            for (PartidaNueva p : r.partidas()) {
                psPartida.setLong(1, rondaId);
                psPartida.setInt(2, p.mesa());
                psPartida.setInt(3, p.juego());
                psPartida.setLong(4, p.blancasId());
                if (p.negrasId() == null) {
                    psPartida.setNull(5, Types.INTEGER);
                } else {
                    psPartida.setLong(5, p.negrasId());
                }
                psPartida.setString(6, p.resultado() == null ? null : p.resultado().codigo());
                psPartida.addBatch();
            }
            psPartida.executeBatch();
        }
    }

    public List<Ronda> listarRondas(long torneoId) {
        String sql = "SELECT * FROM ronda WHERE torneo_id = ? ORDER BY numero";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, torneoId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Ronda> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(new Ronda(rs.getLong("id"), rs.getLong("torneo_id"),
                            rs.getInt("numero"), rs.getString("estado")));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo listar las rondas", e);
        }
    }

    /** Todas las partidas del torneo, ordenadas por ronda, mesa y juego. */
    public List<Partida> listarPartidas(long torneoId) {
        String sql = """
                SELECT p.*, r.numero AS numero_ronda
                FROM partida p
                JOIN ronda r ON r.id = p.ronda_id
                WHERE r.torneo_id = ?
                ORDER BY r.numero, p.mesa, p.juego""";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, torneoId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Partida> lista = new ArrayList<>();
                while (rs.next()) {
                    long negras = rs.getLong("negras_id");
                    Long negrasId = rs.wasNull() ? null : negras;
                    lista.add(new Partida(
                            rs.getLong("id"),
                            rs.getLong("ronda_id"),
                            rs.getInt("numero_ronda"),
                            rs.getInt("mesa"),
                            rs.getInt("juego"),
                            rs.getLong("blancas_id"),
                            negrasId,
                            Resultado.desdeCodigo(rs.getString("resultado")),
                            puntosBye(rs),
                            rs.getInt("bye_arbitro") == 1));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo listar las partidas", e);
        }
    }

    private static Double puntosBye(ResultSet rs) throws SQLException {
        double puntos = rs.getDouble("puntos_bye");
        return rs.wasNull() ? null : puntos;
    }

    /** Agrega un bye con el valor que puso el árbitro, en la mesa indicada de una ronda. */
    public void insertarBye(long rondaId, int mesa, long jugadorId, double puntos) {
        String sql = """
                INSERT INTO partida (ronda_id, mesa, juego, blancas_id, negras_id, resultado, puntos_bye, bye_arbitro)
                VALUES (?, ?, 1, ?, NULL, ?, ?, 1)""";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, rondaId);
            ps.setInt(2, mesa);
            ps.setLong(3, jugadorId);
            ps.setString(4, Resultado.BYE.codigo());
            ps.setDouble(5, puntos);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo guardar el bye", e);
        }
    }

    /** Cambia lo que vale un bye (null = el valor normal del torneo). */
    public void cambiarPuntosBye(long partidaId, Double puntos) {
        try (Connection con = db.abrir();
             PreparedStatement ps = con.prepareStatement("UPDATE partida SET puntos_bye = ? WHERE id = ?")) {
            if (puntos == null) {
                ps.setNull(1, Types.REAL);
            } else {
                ps.setDouble(1, puntos);
            }
            ps.setLong(2, partidaId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo cambiar el bye", e);
        }
    }

    /** Borra partidas (para quitar un bye). */
    public void eliminarPartidas(List<Long> ids) {
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement("DELETE FROM partida WHERE id = ?")) {
            for (long id : ids) {
                ps.setLong(1, id);
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            throw new DatosException("No se pudo quitar el bye", e);
        }
    }

    /** Guarda (o borra, si es null) el resultado de una partida. */
    public void actualizarResultado(long partidaId, Resultado resultado) {
        String sql = "UPDATE partida SET resultado = ? WHERE id = ?";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, resultado == null ? null : resultado.codigo());
            ps.setLong(2, partidaId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo guardar el resultado", e);
        }
    }
    /** Cambia quién juega en varias partidas a la vez, en una transacción (o todas o ninguna). */
    public void cambiarJugadores(List<CambioJugadores> cambios) {
        String sql = "UPDATE partida SET blancas_id = ?, negras_id = ? WHERE id = ?";
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                for (CambioJugadores c : cambios) {
                    ps.setLong(1, c.blancasId());
                    if (c.negrasId() == null) {
                        ps.setNull(2, Types.INTEGER);
                    } else {
                        ps.setLong(2, c.negrasId());
                    }
                    ps.setLong(3, c.partidaId());
                    ps.addBatch();
                }
                ps.executeBatch();
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudieron cambiar los emparejamientos", e);
        }
    }

    public void cambiarEstadoRonda(long rondaId, String estado) {
        String sql = "UPDATE ronda SET estado = ? WHERE id = ?";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, estado);
            ps.setLong(2, rondaId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo cambiar el estado de la ronda", e);
        }
    }
}