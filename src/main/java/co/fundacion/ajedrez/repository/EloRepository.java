package co.fundacion.ajedrez.repository;

import co.fundacion.ajedrez.domain.elo.AjusteElo;
import co.fundacion.ajedrez.domain.elo.CambioElo;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.infra.DatosException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Guarda los cambios de Elo de un torneo y su historial. */
public class EloRepository {

    /** Una línea del historial de Elo de un jugador. */
    public record RegistroElo(long torneoId, String torneo, Modalidad modalidad, Integer eloAntes, int eloDespues,
                              int partidas, double puntos, Integer k, LocalDate fecha) {

        public int variacion() {
            return eloDespues - (eloAntes == null ? eloDespues : eloAntes);
        }
    }

    private final Database db;

    public EloRepository(Database db) {
        this.db = db;
    }

    /**
     * Aplica el Elo de un torneo en UNA transacción: actualiza el rating de cada jugador, escribe su
     * línea en el historial y pasa el torneo a ELO_APLICADO. Si algo falla, no queda nada a medias.
     * Los jugadores sin partidas que cuenten para Elo no se tocan.
     */
    public void aplicar(long torneoId, Modalidad modalidad, LocalDate fecha, List<CambioElo> cambios) {
        String sqlRating = """
                INSERT INTO rating (jugador_id, modalidad, elo, partidas_jugadas, elo_maximo) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (jugador_id, modalidad) DO UPDATE
                SET elo = excluded.elo,
                    partidas_jugadas = rating.partidas_jugadas + excluded.partidas_jugadas,
                    elo_maximo = MAX(COALESCE(rating.elo_maximo, 0), excluded.elo_maximo)""";
        String sqlHistorial = """
                INSERT INTO rating_historial
                  (jugador_id, torneo_id, modalidad, elo_antes, elo_despues, partidas, puntos, k_aplicado, fecha)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""";
        String sqlTorneo = "UPDATE torneo SET estado = 'ELO_APLICADO' WHERE id = ?";
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try (PreparedStatement psRating = con.prepareStatement(sqlRating);
                 PreparedStatement psHistorial = con.prepareStatement(sqlHistorial);
                 PreparedStatement psTorneo = con.prepareStatement(sqlTorneo)) {
                for (CambioElo c : cambios) {
                    if (c.partidas() == 0) {
                        continue;
                    }
                    psRating.setLong(1, c.jugadorId());
                    psRating.setString(2, modalidad.name());
                    psRating.setInt(3, c.eloDespues());
                    psRating.setInt(4, c.partidas());
                    psRating.setInt(5, c.eloDespues());
                    psRating.addBatch();

                    psHistorial.setLong(1, c.jugadorId());
                    psHistorial.setLong(2, torneoId);
                    psHistorial.setString(3, modalidad.name());
                    psHistorial.setInt(4, c.eloAntes());
                    psHistorial.setInt(5, c.eloDespues());
                    psHistorial.setInt(6, c.partidas());
                    psHistorial.setDouble(7, c.puntos());
                    psHistorial.setInt(8, c.k());
                    psHistorial.setString(9, fecha.toString());
                    psHistorial.addBatch();
                }
                psRating.executeBatch();
                psHistorial.executeBatch();
                psTorneo.setLong(1, torneoId);
                psTorneo.executeUpdate();
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo aplicar el Elo del torneo", e);
        }
    }

    /**
     * Corrige un resultado de un torneo con el Elo ya aplicado, en UNA transacción: cambia la partida,
     * suma la diferencia al Elo de hoy de cada jugador afectado (sin bajar del piso) y deja su línea del
     * historial de ese torneo como habría quedado con el resultado bueno.
     *
     * @param ajustes lo calculado por EloService (solo los dos jugadores de la partida)
     */
    public void corregir(long partidaId, Resultado nuevo, long torneoId, Modalidad modalidad, LocalDate fecha,
                         int piso, List<AjusteElo> ajustes) {
        String sqlPartida = "UPDATE partida SET resultado = ? WHERE id = ?";
        String sqlRating = """
                UPDATE rating
                SET elo = MAX(?, COALESCE(elo, 0) + ?),
                    partidas_jugadas = partidas_jugadas + ?,
                    elo_maximo = MAX(COALESCE(elo_maximo, 0), MAX(?, COALESCE(elo, 0) + ?))
                WHERE jugador_id = ? AND modalidad = ?""";
        String sqlActualizar = """
                UPDATE rating_historial SET elo_despues = ?, partidas = ?, puntos = ?, k_aplicado = ?
                WHERE jugador_id = ? AND torneo_id = ?""";
        String sqlBorrar = "DELETE FROM rating_historial WHERE jugador_id = ? AND torneo_id = ?";
        String sqlInsertar = """
                INSERT INTO rating_historial
                  (jugador_id, torneo_id, modalidad, elo_antes, elo_despues, partidas, puntos, k_aplicado, fecha)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""";
        try (Connection con = db.abrir()) {
            con.setAutoCommit(false);
            try {
                try (PreparedStatement ps = con.prepareStatement(sqlPartida)) {
                    ps.setString(1, nuevo.codigo());
                    ps.setLong(2, partidaId);
                    ps.executeUpdate();
                }
                for (AjusteElo a : ajustes) {
                    CambioElo c = a.cambioCorregido();
                    try (PreparedStatement ps = con.prepareStatement(sqlRating)) {
                        ps.setInt(1, piso);
                        ps.setInt(2, a.diferencia());
                        ps.setInt(3, a.partidasDeMas());
                        ps.setInt(4, piso);
                        ps.setInt(5, a.diferencia());
                        ps.setLong(6, a.jugadorId());
                        ps.setString(7, modalidad.name());
                        ps.executeUpdate();
                    }
                    if (c.partidas() == 0) {
                        // Ya no le cuenta ninguna partida de ese torneo (p. ej. pasó a incomparecencia)
                        try (PreparedStatement ps = con.prepareStatement(sqlBorrar)) {
                            ps.setLong(1, a.jugadorId());
                            ps.setLong(2, torneoId);
                            ps.executeUpdate();
                        }
                        continue;
                    }
                    int filas;
                    try (PreparedStatement ps = con.prepareStatement(sqlActualizar)) {
                        ps.setInt(1, c.eloDespues());
                        ps.setInt(2, c.partidas());
                        ps.setDouble(3, c.puntos());
                        ps.setInt(4, c.k());
                        ps.setLong(5, a.jugadorId());
                        ps.setLong(6, torneoId);
                        filas = ps.executeUpdate();
                    }
                    if (filas == 0) {
                        // Antes no tenía partidas valederas en ese torneo: ahora sí, se agrega su línea
                        try (PreparedStatement ps = con.prepareStatement(sqlInsertar)) {
                            ps.setLong(1, a.jugadorId());
                            ps.setLong(2, torneoId);
                            ps.setString(3, modalidad.name());
                            ps.setInt(4, c.eloAntes());
                            ps.setInt(5, c.eloDespues());
                            ps.setInt(6, c.partidas());
                            ps.setDouble(7, c.puntos());
                            ps.setInt(8, c.k());
                            ps.setString(9, fecha.toString());
                            ps.executeUpdate();
                        }
                    }
                }
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo corregir el resultado", e);
        }
    }

    /** Historial de un jugador, del más reciente al más antiguo. */
    public List<RegistroElo> historial(long jugadorId) {
        String sql = """
                SELECT h.torneo_id, t.nombre, h.modalidad, h.elo_antes, h.elo_despues, h.partidas, h.puntos,
                       h.k_aplicado, h.fecha
                FROM rating_historial h JOIN torneo t ON t.id = h.torneo_id
                WHERE h.jugador_id = ?
                ORDER BY h.fecha DESC, h.id DESC""";
        List<RegistroElo> lista = new ArrayList<>();
        try (Connection con = db.abrir(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, jugadorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new RegistroElo(rs.getLong(1), rs.getString(2), Modalidad.valueOf(rs.getString(3)),
                            (Integer) rs.getObject(4), rs.getInt(5), rs.getInt(6), rs.getDouble(7),
                            (Integer) rs.getObject(8), LocalDate.parse(rs.getString(9))));
                }
            }
        } catch (SQLException e) {
            throw new DatosException("No se pudo leer el historial de Elo", e);
        }
        return lista;
    }
}