package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.elo.CambioElo;
import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.Categoria;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.Sexo;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.repository.EloRepository;
import co.fundacion.ajedrez.repository.EloRepository.RegistroElo;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.repository.TorneoRepository;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EloServiceTest {

    @TempDir
    Path tmp;

    private EloService elo;
    private RondaService rondas;
    private InscripcionService inscripciones;
    private JugadorService jugadores;
    private TorneoService torneos;
    private TorneoRepository torneoRepo;
    private JugadorRepository jugadorRepo;

    @BeforeEach
    void preparar() {
        Database db = new Database(tmp.resolve("test.db"));
        db.migrar();
        jugadorRepo = new JugadorRepository(db);
        torneoRepo = new TorneoRepository(db);
        InscripcionRepository inscripcionRepo = new InscripcionRepository(db);
        RondaRepository rondaRepo = new RondaRepository(db);
        jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        torneos = new TorneoService(torneoRepo);
        inscripciones = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        rondas = new RondaService(torneoRepo, inscripcionRepo, inscripciones, rondaRepo);
        elo = new EloService(torneoRepo, inscripcionRepo, rondaRepo, jugadorRepo, new EloRepository(db),
                EloConfig.porDefecto());
    }

    private long torneo(boolean valedero) {
        return torneos.crear(new Torneo(null, "Abierto de diciembre", null, LocalDate.of(2026, 12, 12), null,
                SistemaJuego.ROUND_ROBIN, Modalidad.RAPIDO, "15+10", 0, valedero, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(SistemaJuego.ROUND_ROBIN), EstadoTorneo.BORRADOR)).id();
    }

    /** 4 jugadores con Elo 1800, 1790, 1780, 1770, inscritos y presentes; el torneo queda iniciado. */
    private List<Long> iniciarConCuatro(long t) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
            elos.put(Modalidad.RAPIDO, 1800 - i * 10);
            long id = jugadores.crear(new Jugador(null, "Jugador", "N" + i, null, null, null, null, null, null, true),
                    elos, true).id();
            inscripciones.inscribir(t, id);
            inscripciones.marcarPresente(t, id, true);
            ids.add(id);
        }
        rondas.iniciar(t);
        return ids;
    }

    /** Juega todas las rondas (gana siempre blancas) hasta terminar el torneo. */
    private void jugarTodo(long t) {
        for (int ronda = 1; ronda <= 3; ronda++) {
            for (Partida p : rondas.listarPartidas(t)) {
                if (p.numeroRonda() == ronda && p.pendiente()) {
                    rondas.registrarResultado(t, p.id(), Resultado.GANAN_BLANCAS);
                }
            }
            rondas.cerrarRonda(t, ronda);
        }
    }

    private int eloHoy(long jugadorId) {
        return jugadorRepo.buscarPorId(jugadorId).orElseThrow().elo(Modalidad.RAPIDO);
    }

    @Test
    void aplicarActualizaElEloYGuardaElHistorial() {
        long t = torneo(true);
        List<Long> ids = iniciarConCuatro(t);
        jugarTodo(t);

        List<CambioElo> cambios = elo.aplicar(t);

        assertEquals(4, cambios.size());
        assertEquals(EstadoTorneo.ELO_APLICADO, torneoRepo.buscarPorId(t).orElseThrow().estado());
        for (CambioElo c : cambios) {
            assertEquals(c.eloDespues(), eloHoy(c.jugadorId()));
            List<RegistroElo> historial = elo.historial(c.jugadorId());
            assertEquals(1, historial.size());
            assertEquals(c.eloAntes(), historial.get(0).eloAntes());
            assertEquals(c.eloDespues(), historial.get(0).eloDespues());
            assertEquals(3, historial.get(0).partidas());
            assertEquals("Abierto de diciembre", historial.get(0).torneo());
        }
        // El de 1800 usa K 20; los demás, K 40
        assertEquals(20, cambios.stream().filter(c -> c.jugadorId() == ids.get(0)).findFirst().orElseThrow().k());
        assertEquals(40, cambios.stream().filter(c -> c.jugadorId() == ids.get(1)).findFirst().orElseThrow().k());
    }

    @Test
    void noSeAplicaDosVeces() {
        long t = torneo(true);
        iniciarConCuatro(t);
        jugarTodo(t);
        elo.aplicar(t);
        ValidacionException e = assertThrows(ValidacionException.class, () -> elo.aplicar(t));
        assertTrue(e.errores().get(0).contains("ya se aplicó"));
    }

    @Test
    void noSeAplicaSiElTorneoNoHaTerminado() {
        long t = torneo(true);
        iniciarConCuatro(t);
        assertThrows(ValidacionException.class, () -> elo.aplicar(t));
    }

    @Test
    void noSeAplicaSiNoEsValedero() {
        long t = torneo(false);
        List<Long> ids = iniciarConCuatro(t);
        jugarTodo(t);
        assertThrows(ValidacionException.class, () -> elo.aplicar(t));
        assertEquals(1800, eloHoy(ids.get(0))); // nada cambió
    }

    @Test
    void quienNoJugoNingunaPartidaNoCambiaNiQuedaEnElHistorial() {
        long t = torneo(true);
        List<Long> ids = iniciarConCuatro(t);
        long retirado = ids.get(3);
        rondas.retirar(t, retirado); // todas sus partidas quedan como incomparecencias
        jugarTodo(t);

        List<CambioElo> cambios = elo.aplicar(t);
        assertEquals(3, cambios.size());
        assertEquals(1770, eloHoy(retirado));
        assertTrue(elo.historial(retirado).isEmpty());
    }

    @Test
    void elCambioSeSumaAlEloQueElJugadorTieneHoy() {
        long t = torneo(true);
        List<Long> ids = iniciarConCuatro(t);
        jugarTodo(t);
        int variacion = elo.vistaPrevia(t).get(0).variacion(); // el n.º 1
        // Mientras tanto se aplicó otro torneo y el n.º 1 quedó con 1850
        jugadorRepo.fijarEloInicial(ids.get(0), Modalidad.RAPIDO, 1850);

        elo.aplicar(t);
        assertEquals(1850 + variacion, eloHoy(ids.get(0)));
        assertEquals(1850, elo.historial(ids.get(0)).get(0).eloAntes());
    }
    // ------------------------------------------------------------- ranking

    /** Crea un jugador con Elo en rápido (sin partidas jugadas). */
    private long jugador(String apellido, int eloRapido, Sexo sexo, LocalDate nacimiento, boolean activo) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.RAPIDO, eloRapido);
        return jugadores.crear(new Jugador(null, "Jugador", apellido, null, nacimiento, sexo, null, null, null, activo),
                elos, true).id();
    }

    private List<String> apellidos(List<FilaRanking> filas) {
        return filas.stream().map(f -> f.jugador().apellidos()).toList();
    }

    @Test
    void elRankingOrdenaPorEloYLosEmpatadosCompartenPosicion() {
        jugador("Daza", 1600, null, null, true);
        jugador("Bravo", 1750, null, null, true);
        jugador("Arias", 1900, null, null, true);
        jugador("Cruz", 1750, null, null, true);

        List<FilaRanking> r = elo.ranking(Modalidad.RAPIDO, null, null, false);
        assertEquals(List.of("Arias", "Bravo", "Cruz", "Daza"), apellidos(r)); // Bravo y Cruz por apellido
        assertEquals(List.of(1, 2, 2, 4), r.stream().map(FilaRanking::posicion).toList());
    }

    @Test
    void elRankingFiltraPorSexoYCategoriaYNoMuestraInactivos() {
        LocalDate nina = LocalDate.of(2016, 3, 10);
        LocalDate adulto = LocalDate.of(1990, 3, 10);
        jugador("Paz", 1700, Sexo.F, nina, true);
        jugador("Rios", 1800, Sexo.M, nina, true);
        jugador("Mora", 1650, Sexo.F, adulto, true);
        jugador("Lara", 2000, Sexo.F, nina, false); // inactiva

        assertEquals(List.of("Paz", "Mora"), apellidos(elo.ranking(Modalidad.RAPIDO, null, Sexo.F, false)));
        Categoria infantil = Categoria.de(nina);
        assertEquals(List.of("Rios", "Paz"), apellidos(elo.ranking(Modalidad.RAPIDO, infantil, null, false)));
        assertEquals(List.of("Paz"), apellidos(elo.ranking(Modalidad.RAPIDO, infantil, Sexo.F, false)));
    }

    @Test
    void soloConPartidasMuestraSoloAQuienesYaJugaronEnLaFundacion() {
        long t = torneo(true);
        iniciarConCuatro(t); // 4 jugadores que van a jugar
        jugador("Nuevo", 1600, null, null, true); // nunca ha jugado
        jugarTodo(t);
        elo.aplicar(t);

        List<FilaRanking> conPartidas = elo.ranking(Modalidad.RAPIDO, null, null, true);
        assertEquals(4, conPartidas.size());
        assertTrue(conPartidas.stream().allMatch(f -> f.partidas() == 3));
        assertEquals(5, elo.ranking(Modalidad.RAPIDO, null, null, false).size());
    }
}