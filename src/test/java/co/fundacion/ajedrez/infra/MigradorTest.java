package co.fundacion.ajedrez.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Simula el PC de la fundación: una base que solo tiene la V1 y ya tiene datos.
 * Al arrancar la versión nueva, la migración V2 debe agregar la columna sin perder nada.
 */
class MigradorTest {

    @TempDir
    Path tmp;

    @Test
    void unaBaseViejaSeActualizaSinPerderDatos() throws Exception {
        Database db = new Database(tmp.resolve("vieja.db"));

        // 1) Crear la base "como estaba antes": solo V1, con una partida guardada
        try (Connection con = db.abrir(); Statement st = con.createStatement()) {
            st.execute("CREATE TABLE schema_version (version INTEGER PRIMARY KEY, descripcion TEXT NOT NULL, aplicada TEXT NOT NULL)");
            for (String sql : Migrador.dividir(leer("/db/migration/V1__esquema_inicial.sql"))) {
                st.execute(sql);
            }
            st.execute("INSERT INTO schema_version VALUES (1, 'esquema inicial', '2026-11-01')");
            st.execute("INSERT INTO jugador (nombres, apellidos) VALUES ('Ana', 'Paz'), ('Beto', 'Ríos')");
            st.execute("""
                    INSERT INTO torneo (nombre, fecha_inicio, sistema, modalidad, rondas, desempates)
                    VALUES ('Viejo', '2026-11-01', 'ROUND_ROBIN', 'RAPIDO', 1, 'SONNEBORN_BERGER')""");
            st.execute("INSERT INTO ronda (torneo_id, numero) VALUES (1, 1)");
            st.execute("INSERT INTO partida (ronda_id, mesa, blancas_id, negras_id, resultado) VALUES (1, 1, 1, 2, '1-0')");
        }

        // 2) Arranca la versión nueva del programa
        db.migrar();

        // 3) La partida sigue ahí, ahora con juego = 1, y la base quedó en la última versión (3)
        try (Connection con = db.abrir(); Statement st = con.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT resultado, juego FROM partida")) {
                rs.next();
                assertEquals("1-0", rs.getString("resultado"));
                assertEquals(1, rs.getInt("juego"));
            }
            try (ResultSet rs = st.executeQuery("SELECT MAX(version) FROM schema_version")) {
                rs.next();
                assertEquals(3, rs.getInt(1));
            }
        }
    }

    @Test
    void migrarDosVecesNoFalla() throws SQLException {
        Database db = new Database(tmp.resolve("nueva.db"));
        db.migrar();
        db.migrar();
        try (Connection con = db.abrir(); Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM schema_version")) {
            rs.next();
            assertEquals(3, rs.getInt(1));
        }
    }

    private static String leer(String recurso) throws IOException {
        try (InputStream in = MigradorTest.class.getResourceAsStream(recurso)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}