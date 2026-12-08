package co.fundacion.ajedrez.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.RondaRepository.PartidaNueva;
import co.fundacion.ajedrez.repository.RondaRepository.RondaNueva;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RondaRepositoryTest {

    @TempDir
    Path tmp;

    @Test
    void guardaYLeeElNumeroDeJuego() throws Exception {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        try (Connection con = db.abrir(); Statement st = con.createStatement()) {
            st.execute("INSERT INTO jugador (nombres, apellidos) VALUES ('Ana', 'Paz'), ('Beto', 'Ríos')");
            st.execute("""
                    INSERT INTO torneo (nombre, fecha_inicio, sistema, modalidad, rondas, desempates)
                    VALUES ('Doble', '2026-11-14', 'DOBLE_ROUND_ROBIN', 'RAPIDO', 0, 'SONNEBORN_BERGER')""");
        }
        RondaRepository repo = new RondaRepository(db);

        // Mesa 1 con ida (Ana blancas) y vuelta (Beto blancas)
        repo.guardarInicio(1, 1, List.of(new RondaNueva(1, List.of(
                new PartidaNueva(1, 1, 1, 2L, null),
                new PartidaNueva(1, 2, 2, 1L, Resultado.TABLAS)))));

        List<Partida> partidas = repo.listarPartidas(1);
        assertEquals(2, partidas.size());
        assertEquals(1, partidas.get(0).juego());
        assertEquals(2, partidas.get(1).juego());
        assertEquals(2, partidas.get(1).blancasId()); // en la vuelta, Beto lleva blancas
        assertEquals(Resultado.TABLAS, partidas.get(1).resultado());
    }
}