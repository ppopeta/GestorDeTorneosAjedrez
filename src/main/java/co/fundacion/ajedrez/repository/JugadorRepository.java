package co.fundacion.ajedrez.repository;

import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Rating;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** SQL de jugadores y sus ratings. Solo lee y escribe: las reglas van en {@code JugadorService}. */
public class JugadorRepository {

    private static final String SELECT_CON_RATINGS = """
            SELECT j.*,
                   rc.elo AS c_elo, rc.partidas_jugadas AS c_pj, rc.elo_maximo AS c_max,
                   rr.elo AS r_elo, rr.partidas_jugadas AS r_pj, rr.elo_maximo AS r_max,
                   rb.elo AS b_elo, rb.partidas_jugadas AS b_pj, rb.elo_maximo AS b_max
            FROM jugador j
            LEFT JOIN rating rc ON rc.jugador_id = j.id AND rc.modalidad = 'CLASICO'
            LEFT JOIN rating rr ON rr.jugador_id = j.id AND rr.modalidad = 'RAPIDO'
            LEFT JOIN rating rb ON rb.jugador_id = j.id AND rb.modalidad = 'BLITZ'
            """;

    private final Database db;

    public JugadorRepository(Database db) {
        this.db = db;
    }

    /** Todos los jugadores (activos e inactivos) con sus ratings, ordenados por apellidos. */
    public List<JugadorConRatings> listar(boolean soloActivos) {
        String sql = SELECT_CON_RATINGS + (soloActivos ? " WHERE j.activo = 1" : "")
                + " ORDER BY j.apellidos COLLATE NOCASE, j.nombres COLLATE NOCASE";
        try (Connection con = db.abrir();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<JugadorConRatings> lista = new ArrayList<>();
            while (rs.next()) {
                lista.add(mapearConRatings(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DatosException("No se pudo listar los jugadores", e);
        }
    }

    public Optional<JugadorConRatings> buscarPorId(long id) {
        try (Connection con = db.abrir();
             PreparedStatement ps = con.prepareStatement(SELECT_CON_RATINGS + " WHERE j.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapearConRatings(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo leer el jugador " + id, e);
        }
    }

    /** Inserta el jugador y una fila de rating por modalidad. Devuelve el jugador con su id. */
    public Jugador insertar(Jugador j, Map<Modalidad, Integer> elosIniciales) {
        String sql = """
                INSERT INTO jugador (nombres, apellidos, documento, fecha_nacimiento, sexo, club, fide_id, telefono, activo, nivel)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id""";
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                llenar(ps, j);
                long id;
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    id = rs.getLong(1);
                }
                for (Modalidad m : Modalidad.values()) {
                    guardarRating(con, id, Rating.inicial(m, elosIniciales.get(m)));
                }
                con.commit();
                return j.conId(id);
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo guardar el jugador", e);
        }
    }

    /** Actualiza los datos personales (no toca el Elo). */
    public void actualizar(Jugador j) {
        String sql = """
                UPDATE jugador SET nombres = ?, apellidos = ?, documento = ?, fecha_nacimiento = ?, sexo = ?,
                                   club = ?, fide_id = ?, telefono = ?, activo = ?, nivel = ?
                WHERE id = ?""";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            llenar(ps, j);
            ps.setLong(11, j.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo actualizar el jugador", e);
        }
    }

    /** Los clubes ya escritos (sin repetir, ordenados), para autocompletar el campo Club. */
    public List<String> clubes() {
        String sql = "SELECT DISTINCT club FROM jugador WHERE club IS NOT NULL AND TRIM(club) <> '' ORDER BY club COLLATE NOCASE";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<String> clubes = new ArrayList<>();
            while (rs.next()) {
                clubes.add(rs.getString(1));
            }
            return clubes;
        } catch (SQLException e) {
            throw new DatosException("No se pudieron leer los clubes", e);
        }
    }

    /** Cambia el nivel de todos los que tienen {@code antes} (null en {@code despues} = sin nivel). */
    public void renombrarNivel(String antes, String despues) {
        try (Connection con = db.abrir();
             PreparedStatement ps = con.prepareStatement("UPDATE jugador SET nivel = ? WHERE nivel = ?")) {
            ps.setString(1, despues);
            ps.setString(2, antes);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatosException("No se pudo cambiar el nivel", e);
        }
    }

    /** true si el jugador aparece en algún torneo (inscrito, en una partida o en el historial de Elo). */
    public boolean tieneTorneos(long id) {
        String sql = """
                SELECT EXISTS (SELECT 1 FROM inscripcion WHERE jugador_id = ?)
                    OR EXISTS (SELECT 1 FROM partida WHERE blancas_id = ? OR negras_id = ?)
                    OR EXISTS (SELECT 1 FROM rating_historial WHERE jugador_id = ?)""";
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 1; i <= 4; i++) {
                ps.setLong(i, id);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo revisar el jugador", e);
        }
    }

    /** Borra el jugador y su Elo. Solo para jugadores sin torneos (lo controla el servicio). */
    public void eliminar(long id) {
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try (PreparedStatement r = con.prepareStatement("DELETE FROM rating WHERE jugador_id = ?");
                 PreparedStatement j = con.prepareStatement("DELETE FROM jugador WHERE id = ?")) {
                r.setLong(1, id);
                r.executeUpdate();
                j.setLong(1, id);
                j.executeUpdate();
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo eliminar el jugador", e);
        }
    }

    /**
     * Cambia el Elo de una modalidad manualmente (solo permitido mientras el jugador no tenga partidas
     * valederas en esa modalidad; lo controla el servicio).
     */
    public void fijarEloInicial(long jugadorId, Modalidad m, Integer elo) {
        try (Connection con = db.abrir()) {
            guardarRating(con, jugadorId, Rating.inicial(m, elo));
        } catch (SQLException e) {
            throw new DatosException("No se pudo guardar el Elo", e);
        }
    }

    private static void guardarRating(Connection con, long jugadorId, Rating r) throws SQLException {
        String sql = """
                INSERT INTO rating (jugador_id, modalidad, elo, partidas_jugadas, elo_maximo) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (jugador_id, modalidad) DO UPDATE
                SET elo = excluded.elo, partidas_jugadas = excluded.partidas_jugadas, elo_maximo = excluded.elo_maximo""";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, jugadorId);
            ps.setString(2, r.modalidad().name());
            setEntero(ps, 3, r.elo());
            ps.setInt(4, r.partidasJugadas());
            setEntero(ps, 5, r.eloMaximo());
            ps.executeUpdate();
        }
    }

    private static void llenar(PreparedStatement ps, Jugador j) throws SQLException {
        ps.setString(1, j.nombres());
        ps.setString(2, j.apellidos());
        ps.setString(3, vacioANull(j.documento()));
        ps.setString(4, j.fechaNacimiento() == null ? null : j.fechaNacimiento().toString());
        ps.setString(5, j.sexo() == null ? null : j.sexo().name());
        ps.setString(6, vacioANull(j.club()));
        ps.setString(7, vacioANull(j.fideId()));
        ps.setString(8, vacioANull(j.telefono()));
        ps.setInt(9, j.activo() ? 1 : 0);
        ps.setString(10, vacioANull(j.nivel()));
    }

    private static JugadorConRatings mapearConRatings(ResultSet rs) throws SQLException {
        String fecha = rs.getString("fecha_nacimiento");
        String sexo = rs.getString("sexo");
        Jugador j = new Jugador(
                rs.getLong("id"),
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
        Map<Modalidad, Rating> ratings = new EnumMap<>(Modalidad.class);
        ratings.put(Modalidad.CLASICO, rating(rs, Modalidad.CLASICO, "c"));
        ratings.put(Modalidad.RAPIDO, rating(rs, Modalidad.RAPIDO, "r"));
        ratings.put(Modalidad.BLITZ, rating(rs, Modalidad.BLITZ, "b"));
        return new JugadorConRatings(j, ratings);
    }

    private static Rating rating(ResultSet rs, Modalidad m, String p) throws SQLException {
        return new Rating(m, getEntero(rs, p + "_elo"), rs.getInt(p + "_pj"), getEntero(rs, p + "_max"));
    }

    private static Integer getEntero(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }

    private static void setEntero(PreparedStatement ps, int i, Integer v) throws SQLException {
        if (v == null) {
            ps.setNull(i, Types.INTEGER);
        } else {
            ps.setInt(i, v);
        }
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
