package co.fundacion.ajedrez.web.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.repository.TorneoRepository;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.RetiroDto;
import co.fundacion.ajedrez.web.dto.RondasDto;
import co.fundacion.ajedrez.web.dto.RondasDto.PartidaDto;
import co.fundacion.ajedrez.web.dto.RondasDto.RondaDto;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RondasApiTest {

    @TempDir
    Path tmp;

    private RondasApi api;
    private JugadorService jugadores;
    private TorneoService torneos;
    private InscripcionService inscripciones;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        JugadorRepository jugadorRepo = new JugadorRepository(db);
        TorneoRepository torneoRepo = new TorneoRepository(db);
        InscripcionRepository inscripcionRepo = new InscripcionRepository(db);
        jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        torneos = new TorneoService(torneoRepo);
        inscripciones = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        RondaService rondas = new RondaService(torneoRepo, inscripcionRepo, inscripciones, new RondaRepository(db));
        api = new RondasApi(torneos, rondas, inscripciones);
    }

    /** Torneo en borrador con n jugadores presentes (Elo 1900, 1800, 1700...). */
    private long torneo(SistemaJuego sistema, int rondas, int n) {
        long t = torneos.crear(new Torneo(null, "Prueba", null, LocalDate.of(2026, 12, 20), null, sistema,
                Modalidad.RAPIDO, "15+10", rondas, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(sistema), EstadoTorneo.BORRADOR)).id();
        for (int i = 0; i < n; i++) {
            Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
            elos.put(Modalidad.RAPIDO, 1900 - 100 * i);
            long id = jugadores.crear(new Jugador(null, "Jugador" + (char) ('A' + i), "Paz", null, null, null,
                    null, null, null, true), elos, true).id();
            inscripciones.inscribir(t, id);
            inscripciones.marcarPresente(t, id, true);
        }
        return t;
    }

    private static RondaDto ultima(RondasDto r) {
        return r.rondas().get(r.rondas().size() - 1);
    }

    @Test
    void iniciarUnRoundRobinTraeTodasLasRondasConNombresYPuntosEnCero() {
        long t = torneo(SistemaJuego.ROUND_ROBIN, 0, 4);

        RondasDto r = api.iniciar(t, false);

        assertEquals("EN_CURSO", r.estadoCodigo());
        assertTrue(r.roundRobin());
        assertEquals(3, r.rondas().size());
        RondaDto r1 = r.rondas().get(0);
        assertEquals(2, r1.partidasConRival());
        assertEquals(2, r1.pendientes());
        assertFalse(r1.editable()); // en round robin no se edita
        PartidaDto mesa1 = r1.partidas().get(0);
        assertTrue(mesa1.blancas().nombre().startsWith("Jugador"));
        assertEquals(0.0, mesa1.blancas().puntos());
        assertNull(mesa1.resultado());
    }

    @Test
    void resultadosCerrarYLosPuntosDeLaRondaSiguiente() {
        long t = torneo(SistemaJuego.ROUND_ROBIN, 0, 4);
        RondasDto r = api.iniciar(t, false);
        for (PartidaDto p : r.rondas().get(0).partidas()) {
            r = api.registrarResultado(t, p.id(), "GANAN_BLANCAS");
        }
        assertEquals(0, r.rondas().get(0).pendientes());
        assertEquals("1-0", r.rondas().get(0).partidas().get(0).resultadoTexto());

        r = api.cerrar(t, 1);

        assertTrue(r.rondas().get(0).cerrada());
        // En la ronda 2 cada jugador muestra los puntos que traía: dos con 1 y dos con 0
        double suma = r.rondas().get(1).partidas().stream()
                .mapToDouble(p -> p.blancas().puntos() + p.negras().puntos()).sum();
        assertEquals(2.0, suma);
    }

    @Test
    void borrarUnResultadoYUnCodigoDesconocido() {
        long t = torneo(SistemaJuego.ROUND_ROBIN, 0, 2);
        RondasDto r = api.iniciar(t, false);
        long partida = r.rondas().get(0).partidas().get(0).id();

        api.registrarResultado(t, partida, "TABLAS");
        r = api.registrarResultado(t, partida, null);

        assertNull(r.rondas().get(0).partidas().get(0).resultado());
        assertThrows(ValidacionException.class, () -> api.registrarResultado(t, partida, "GANA_EL_MEJOR"));
    }

    @Test
    void suizoEmparejaLaSiguienteYElEditorIntercambia() {
        long t = torneo(SistemaJuego.SUIZO, 3, 4);
        RondasDto r = api.iniciar(t, false);
        assertEquals(1, r.rondas().size());
        assertTrue(ultima(r).editable());

        // Intercambiar a dos jugadores de mesas distintas: avisos vacíos en la ronda 1
        PartidaDto m1 = ultima(r).partidas().get(0);
        PartidaDto m2 = ultima(r).partidas().get(1);
        long a = m1.blancas().id();
        long b = m2.blancas().id();
        assertTrue(api.revisarIntercambio(t, 1, a, b).isEmpty());
        r = api.intercambiar(t, 1, a, b);
        assertEquals(b, ultima(r).partidas().get(0).blancas().id());

        for (PartidaDto p : ultima(r).partidas()) {
            r = api.registrarResultado(t, p.id(), "TABLAS");
        }
        assertFalse(ultima(r).editable()); // con resultados ya no se edita
        r = api.cerrar(t, 1);
        assertTrue(r.faltaEmparejar());

        r = api.emparejarSiguiente(t);

        assertEquals(2, r.rondas().size());
        assertFalse(r.faltaEmparejar());
    }

    @Test
    void retirarDaPorPerdidasLasPendientesYReincorporarLoDeshace() {
        long t = torneo(SistemaJuego.ROUND_ROBIN, 0, 4);
        RondasDto r = api.iniciar(t, false);
        long jugador = r.rondas().get(0).partidas().get(0).blancas().id();

        RetiroDto retiro = api.retirar(t, jugador);

        assertEquals(3, retiro.partidasPerdidas()); // sus 3 partidas del round robin
        assertTrue(retiro.inscritos().stream().filter(i -> i.jugadorId() == jugador).findFirst()
                .orElseThrow().retirado());
        assertTrue(api.rondas(t).rondas().get(0).partidas().get(0).blancas().retirado());

        RetiroDto vuelta = api.reincorporar(t, jugador);
        assertFalse(vuelta.inscritos().stream().filter(i -> i.jugadorId() == jugador).findFirst()
                .orElseThrow().retirado());
    }

    @Test
    void cerrarLaUltimaRondaFinalizaElTorneo() {
        long t = torneo(SistemaJuego.ROUND_ROBIN, 0, 2);
        RondasDto r = api.iniciar(t, false);
        r = api.registrarResultado(t, r.rondas().get(0).partidas().get(0).id(), "GANAN_NEGRAS");

        r = api.cerrar(t, 1);

        assertEquals("FINALIZADO", r.estadoCodigo());
    }
}
