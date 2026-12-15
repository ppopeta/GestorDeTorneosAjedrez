package co.fundacion.ajedrez.web.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Sexo;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.EloRepository;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.repository.TorneoRepository;
import co.fundacion.ajedrez.service.EloService;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.RankingDto;
import co.fundacion.ajedrez.web.dto.RondasDto;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RankingApiTest {

    @TempDir
    Path tmp;

    private RankingApi api;
    private JugadorService jugadores;
    private long ana;
    private long beto;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        JugadorRepository jugadorRepo = new JugadorRepository(db);
        TorneoRepository torneoRepo = new TorneoRepository(db);
        InscripcionRepository inscripcionRepo = new InscripcionRepository(db);
        RondaRepository rondaRepo = new RondaRepository(db);
        jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        TorneoService torneos = new TorneoService(torneoRepo);
        InscripcionService inscripciones = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        RondaService rondas = new RondaService(torneoRepo, inscripcionRepo, inscripciones, rondaRepo);
        EloService elo = new EloService(torneoRepo, inscripcionRepo, rondaRepo, jugadorRepo, new EloRepository(db),
                EloConfig.porDefecto());
        api = new RankingApi(elo);

        ana = jugador("Ana", Sexo.F, 1660);
        beto = jugador("Beto", Sexo.M, 1650);
        jugador("Caro", Sexo.F, 1600); // no juega el torneo

        // Un duelo de rápido que gana Beto, con el Elo aplicado
        long t = torneos.crear(new Torneo(null, "Duelo de diciembre", null, LocalDate.of(2026, 12, 20), null,
                SistemaJuego.ROUND_ROBIN, Modalidad.RAPIDO, "15+10", 0, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN), EstadoTorneo.BORRADOR)).id();
        for (long id : List.of(ana, beto)) {
            inscripciones.inscribir(t, id);
            inscripciones.marcarPresente(t, id, true);
        }
        RondasApi rondasApi = new RondasApi(torneos, rondas, inscripciones);
        RondasDto r = rondasApi.iniciar(t, false);
        rondasApi.registrarResultado(t, r.rondas().get(0).partidas().get(0).id(), "GANAN_NEGRAS"); // Ana tiene blancas
        rondasApi.cerrar(t, 1);
        elo.aplicar(t);
    }

    private long jugador(String nombre, Sexo sexo, int rapido) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.RAPIDO, rapido);
        return jugadores.crear(new Jugador(null, nombre, "Paz", null, null, sexo, "Fundación", null, null, true),
                elos, true).id();
    }

    @Test
    void conPartidasMuestraElUltimoTorneoYSuVariacion() {
        RankingDto r = api.ranking("RAPIDO", null, null, true);

        assertEquals("Duelo de diciembre", r.actualizadoCon());
        assertEquals(2, r.filas().size()); // Caro no ha jugado
        RankingDto.FilaDto primero = r.filas().get(0);
        assertEquals(1, primero.posicion());
        assertEquals("Beto Paz", primero.nombre()); // ganó: ahora tiene más Elo que Ana
        assertEquals(1, primero.partidas());
        assertEquals("Duelo de diciembre", primero.ultimoTorneo());
        assertEquals(primero.elo() - 1650, primero.ultimaVariacion());
    }

    @Test
    void sinElFiltroDePartidasAparecenTodosYSeFiltraPorSexo() {
        assertEquals(3, api.ranking("RAPIDO", "", "", false).filas().size());

        RankingDto mujeres = api.ranking("RAPIDO", null, "F", false);

        assertEquals(List.of("Ana Paz", "Caro Paz"), mujeres.filas().stream().map(RankingDto.FilaDto::nombre).toList());
        assertNull(mujeres.filas().get(1).ultimaVariacion()); // Caro nunca jugó
    }

    @Test
    void sinModalidadOConUnValorRaroEsUnErrorDeValidacion() {
        assertThrows(ValidacionException.class, () -> api.ranking(null, null, null, true));
        assertThrows(ValidacionException.class, () -> api.ranking("RAPIDO", "SUB_99", null, true));
    }
}
