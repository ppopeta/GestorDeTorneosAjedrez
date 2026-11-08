package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.repository.TorneoRepository;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Registrar resultados, cerrar rondas y finalizar el torneo. */
class ResultadosTest {

    @TempDir
    Path tmp;

    private RondaService rondas;
    private TorneoRepository torneoRepo;
    private long torneoId;

    /** Prepara un round robin iniciado con {@code n} jugadores presentes. */
    private void iniciarRoundRobin(int n) {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        JugadorRepository jugadorRepo = new JugadorRepository(db);
        InscripcionRepository inscripcionRepo = new InscripcionRepository(db);
        torneoRepo = new TorneoRepository(db);
        JugadorService jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        InscripcionService inscripciones = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        rondas = new RondaService(torneoRepo, inscripcionRepo, inscripciones, new RondaRepository(db));

        torneoId = new TorneoService(torneoRepo).crear(new Torneo(null, "RR", null, LocalDate.of(2026, 11, 14),
                null, SistemaJuego.ROUND_ROBIN, Modalidad.RAPIDO, "15+10", 0, true, Puntuacion.INFANTIL,
                Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN), EstadoTorneo.BORRADOR)).id();
        for (int i = 0; i < n; i++) {
            Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
            elos.put(Modalidad.RAPIDO, 1700 - i * 20);
            long id = jugadores.crear(new Jugador(null, "J", "N" + i, null, null, null, null, null, null, true),
                    elos, true).id();
            inscripciones.inscribir(torneoId, id);
            inscripciones.marcarPresente(torneoId, id, true);
        }
        rondas.iniciar(torneoId);
    }

    private List<Partida> deRonda(int numero) {
        return rondas.listarPartidas(torneoId).stream().filter(p -> p.numeroRonda() == numero).toList();
    }

    /** Pone "1-0" a todas las partidas pendientes de la ronda. */
    private void completarRonda(int numero) {
        for (Partida p : deRonda(numero)) {
            if (p.pendiente()) {
                rondas.registrarResultado(torneoId, p.id(), Resultado.GANAN_BLANCAS);
            }
        }
    }

    @BeforeEach
    void preparar() {
        iniciarRoundRobin(4); // 3 rondas, 2 mesas por ronda
    }

    @Test
    void registraCorrigeYBorraUnResultado() {
        Partida p = deRonda(1).get(0);
        rondas.registrarResultado(torneoId, p.id(), Resultado.TABLAS);
        assertEquals(Resultado.TABLAS, deRonda(1).get(0).resultado());

        rondas.registrarResultado(torneoId, p.id(), Resultado.GANAN_NEGRAS); // corregir
        assertEquals(Resultado.GANAN_NEGRAS, deRonda(1).get(0).resultado());

        rondas.registrarResultado(torneoId, p.id(), null); // borrar
        assertNull(deRonda(1).get(0).resultado());
    }

    @Test
    void noSeCierraConResultadosPendientes() {
        rondas.registrarResultado(torneoId, deRonda(1).get(0).id(), Resultado.GANAN_BLANCAS);
        ValidacionException e = assertThrows(ValidacionException.class, () -> rondas.cerrarRonda(torneoId, 1));
        assertTrue(e.getMessage().contains("Faltan 1"));
    }

    @Test
    void lasRondasSeCierranEnOrden() {
        completarRonda(2);
        assertThrows(ValidacionException.class, () -> rondas.cerrarRonda(torneoId, 2));
    }

    @Test
    void unaRondaCerradaNoAceptaCambios() {
        completarRonda(1);
        rondas.cerrarRonda(torneoId, 1);
        long id = deRonda(1).get(0).id();
        assertThrows(ValidacionException.class, () -> rondas.registrarResultado(torneoId, id, Resultado.TABLAS));
    }

    @Test
    void cerrarLaUltimaRondaFinalizaElTorneo() {
        completarRonda(1);
        assertFalse(rondas.cerrarRonda(torneoId, 1));
        completarRonda(2);
        assertFalse(rondas.cerrarRonda(torneoId, 2));
        completarRonda(3);
        assertTrue(rondas.cerrarRonda(torneoId, 3));

        assertEquals(EstadoTorneo.FINALIZADO, torneoRepo.buscarPorId(torneoId).orElseThrow().estado());
        // y ya no se puede registrar nada
        long id = deRonda(3).get(0).id();
        assertThrows(ValidacionException.class, () -> rondas.registrarResultado(torneoId, id, Resultado.TABLAS));
    }

    @Test
    void elByeNoLlevaResultadoYNoBloqueaElCierre() {
        iniciarRoundRobin(3); // impar: hay un bye por ronda
        Partida bye = deRonda(1).stream().filter(Partida::esBye).findFirst().orElseThrow();
        assertThrows(ValidacionException.class,
                () -> rondas.registrarResultado(torneoId, bye.id(), Resultado.GANAN_BLANCAS));

        completarRonda(1); // solo la partida real; el bye ya tiene resultado BYE
        rondas.cerrarRonda(torneoId, 1);
    }

    @Test
    void incomparecenciasSeRegistranComoCualquierResultado() {
        Partida p = deRonda(1).get(1);
        rondas.registrarResultado(torneoId, p.id(), Resultado.INCOMPARECENCIA_BLANCAS);
        assertEquals(Resultado.INCOMPARECENCIA_BLANCAS, deRonda(1).get(1).resultado());
        assertThrows(ValidacionException.class,
                () -> rondas.registrarResultado(torneoId, p.id(), Resultado.BYE));
    }
}