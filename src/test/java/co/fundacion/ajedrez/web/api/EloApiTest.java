package co.fundacion.ajedrez.web.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Puntuacion;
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
import co.fundacion.ajedrez.service.Respaldador;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.CierreEloDto;
import co.fundacion.ajedrez.web.dto.RondasDto;
import co.fundacion.ajedrez.web.dto.RondasDto.PartidaDto;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EloApiTest {

    @TempDir
    Path tmp;

    private EloApi api;
    private RondasApi rondasApi;
    private JugadorService jugadores;
    private TorneoService torneos;
    private InscripcionService inscripciones;
    private long torneo;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        JugadorRepository jugadorRepo = new JugadorRepository(db);
        TorneoRepository torneoRepo = new TorneoRepository(db);
        InscripcionRepository inscripcionRepo = new InscripcionRepository(db);
        RondaRepository rondaRepo = new RondaRepository(db);
        jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        torneos = new TorneoService(torneoRepo);
        inscripciones = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        RondaService rondas = new RondaService(torneoRepo, inscripcionRepo, inscripciones, rondaRepo);
        EloService elo = new EloService(torneoRepo, inscripcionRepo, rondaRepo, jugadorRepo,
                new EloRepository(db), EloConfig.porDefecto());
        api = new EloApi(torneos, inscripciones, rondas, elo);
        rondasApi = new RondasApi(torneos, rondas, inscripciones, elo, Respaldador.NINGUNO);

        torneo = torneos.crear(new Torneo(null, "Duelo", null, LocalDate.of(2026, 12, 20), null,
                SistemaJuego.ROUND_ROBIN, Modalidad.RAPIDO, "15+10", 0, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN), EstadoTorneo.BORRADOR)).id();
        for (String nombre : List.of("Ana", "Beto")) {
            Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
            elos.put(Modalidad.RAPIDO, 1600);
            long id = jugadores.crear(new Jugador(null, nombre, "Paz", null, null, null, null, null, null, true),
                    elos, true).id();
            inscripciones.inscribir(torneo, id);
            inscripciones.marcarPresente(torneo, id, true);
        }
    }

    @Test
    void enBorradorNoHayCambios() {
        CierreEloDto c = api.cierre(torneo);
        assertTrue(c.cambios().isEmpty());
        assertFalse(c.puedeAplicar());
    }

    @Test
    void enCursoEsProvisionalYNoSePuedeAplicar() {
        RondasDto r = rondasApi.iniciar(torneo, false);
        rondasApi.registrarResultado(torneo, r.rondas().get(0).partidas().get(0).id(), "GANAN_BLANCAS");

        CierreEloDto c = api.cierre(torneo);

        assertTrue(c.provisional());
        assertFalse(c.puedeAplicar());
        assertEquals(1, c.partidasValederas());
        assertEquals(20, c.cambios().get(0).variacion()); // mismo Elo, K 40: gana 40 × 0,5
        assertEquals(-20, c.cambios().get(1).variacion()); // el que gana va primero
        assertThrows(ValidacionException.class, () -> api.aplicar(torneo));
    }

    @Test
    void finalizadoSeAplicaUnaSolaVez() {
        RondasDto r = rondasApi.iniciar(torneo, false);
        rondasApi.registrarResultado(torneo, r.rondas().get(0).partidas().get(0).id(), "TABLAS");
        rondasApi.cerrar(torneo, 1);
        assertTrue(api.cierre(torneo).puedeAplicar());

        CierreEloDto aplicado = api.aplicar(torneo);

        assertEquals("ELO_APLICADO", aplicado.estadoCodigo());
        assertFalse(aplicado.puedeAplicar());
        assertThrows(ValidacionException.class, () -> api.aplicar(torneo));
    }

    @Test
    void corregirEnUnaRondaCerradaCambiaLaClasificacionSinTocarElElo() {
        RondasDto r = rondasApi.iniciar(torneo, false);
        long partida = r.rondas().get(0).partidas().get(0).id();
        rondasApi.registrarResultado(torneo, partida, "GANAN_BLANCAS");
        rondasApi.cerrar(torneo, 1);
        // Con la ronda cerrada, los botones normales ya no sirven: se corrige
        assertThrows(ValidacionException.class, () -> rondasApi.registrarResultado(torneo, partida, "TABLAS"));

        RondasDto corregido = rondasApi.corregir(torneo, partida, "TABLAS");

        assertEquals("TABLAS", corregido.rondas().get(0).partidas().get(0).resultado());
        assertEquals(0, api.cierre(torneo).cambios().get(0).variacion()); // tablas entre iguales: 0
    }

    @Test
    void corregirConElEloAplicadoAjustaSoloLaDiferencia() {
        RondasDto r = rondasApi.iniciar(torneo, false);
        PartidaDto p = r.rondas().get(0).partidas().get(0);
        rondasApi.registrarResultado(torneo, p.id(), "GANAN_BLANCAS");
        rondasApi.cerrar(torneo, 1);
        api.aplicar(torneo);
        assertEquals(1620, eloRapido(p.blancas().id())); // +20 por ganar

        rondasApi.corregir(torneo, p.id(), "GANAN_NEGRAS");

        assertEquals(1580, eloRapido(p.blancas().id())); // ahora −20: se le restan 40
        assertEquals(1620, eloRapido(p.negras().id()));
        assertEquals(1, jugadores.buscar(p.blancas().id()).orElseThrow().rating(Modalidad.RAPIDO).partidasJugadas());
    }

    @Test
    void noSeCorrigeUnaRondaAbiertaNiConElMismoResultado() {
        RondasDto r = rondasApi.iniciar(torneo, false);
        long partida = r.rondas().get(0).partidas().get(0).id();
        rondasApi.registrarResultado(torneo, partida, "TABLAS");

        assertThrows(ValidacionException.class, () -> rondasApi.corregir(torneo, partida, "GANAN_BLANCAS"));
        rondasApi.cerrar(torneo, 1);
        assertThrows(ValidacionException.class, () -> rondasApi.corregir(torneo, partida, "TABLAS"));
    }

    private int eloRapido(long jugadorId) {
        return jugadores.buscar(jugadorId).orElseThrow().elo(Modalidad.RAPIDO);
    }
}
