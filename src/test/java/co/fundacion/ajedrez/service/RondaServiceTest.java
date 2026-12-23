package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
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
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RondaServiceTest {

    @TempDir
    Path tmp;

    private RondaService service;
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
        InscripcionRepository inscripcionRepo = new InscripcionRepository(db);
        torneoRepo = new TorneoRepository(db);
        jugadores = new JugadorService(jugadorRepo, EloConfig.porDefecto());
        torneos = new TorneoService(torneoRepo);
        inscripciones = new InscripcionService(inscripcionRepo, torneoRepo, jugadorRepo);
        service = new RondaService(torneoRepo, inscripcionRepo, inscripciones, new RondaRepository(db));
    }

    private long torneo(SistemaJuego sistema) {
        return torneos.crear(new Torneo(null, "Torneo", null, LocalDate.of(2026, 11, 14), null, sistema,
                Modalidad.RAPIDO, "15+10", 5, true, Puntuacion.CLASICA,
                Torneo.desempatesPorDefecto(sistema), EstadoTorneo.BORRADOR)).id();
    }

    /** Crea n jugadores (Elo 1800, 1790, ...), los inscribe y marca presentes a los primeros {@code presentes}. */
    private List<Long> inscribir(long torneoId, int n, int presentes) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
            elos.put(Modalidad.RAPIDO, 1800 - i * 10);
            long id = jugadores.crear(new Jugador(null, "Jugador", "N" + i, null, null, null, null, null, null, true),
                    elos, true).id();
            inscripciones.inscribir(torneoId, id);
            if (i < presentes) {
                inscripciones.marcarPresente(torneoId, id, true);
            }
            ids.add(id);
        }
        return ids;
    }

    @Test
    void roundRobinDeCuatroGeneraTresRondasYSeisPartidas() {
        long t = torneo(SistemaJuego.ROUND_ROBIN);
        List<Long> ids = inscribir(t, 4, 4);
        service.iniciar(t);

        Torneo iniciado = torneoRepo.buscarPorId(t).orElseThrow();
        assertEquals(EstadoTorneo.EN_CURSO, iniciado.estado());
        assertEquals(3, iniciado.rondas());
        assertEquals(3, service.listarRondas(t).size());

        List<Partida> partidas = service.listarPartidas(t);
        assertEquals(6, partidas.size());
        // Ronda 1, mesa 1 de Berger es 1-4: el n.º 1 (mayor Elo) contra el n.º 4
        Partida primera = partidas.get(0);
        assertEquals(1, primera.numeroRonda());
        assertEquals(ids.get(0), primera.blancasId());
        assertEquals(ids.get(3), primera.negrasId());
        assertTrue(partidas.stream().allMatch(Partida::pendiente));
    }

    @Test
    void losAusentesSalenDelTorneo() {
        long t = torneo(SistemaJuego.ROUND_ROBIN);
        inscribir(t, 5, 4); // el quinto no llegó
        assertEquals(1, service.ausentes(t).size());

        service.iniciar(t);
        assertEquals(4, inscripciones.listar(t).size());
        assertEquals(3, service.listarRondas(t).size()); // 4 jugadores → 3 rondas, sin byes
    }

    @Test
    void conImparesLosByesYaTienenResultado() {
        long t = torneo(SistemaJuego.ROUND_ROBIN);
        inscribir(t, 5, 5);
        service.iniciar(t);

        List<Partida> byes = service.listarPartidas(t).stream().filter(Partida::esBye).toList();
        assertEquals(5, byes.size()); // uno por ronda
        assertTrue(byes.stream().allMatch(p -> p.resultado() == Resultado.BYE));
        assertTrue(byes.stream().allMatch(p -> p.negrasId() == null));
    }

    @Test
    void dobleRoundRobinJuegaIdaYVueltaEnLaMismaRonda() {
        long t = torneo(SistemaJuego.DOBLE_ROUND_ROBIN);
        inscribir(t, 4, 4);
        service.iniciar(t);

        assertEquals(3, service.listarRondas(t).size());          // mismas rondas que el sencillo
        List<Partida> partidas = service.listarPartidas(t);
        assertEquals(12, partidas.size());                         // 3 rondas × 2 mesas × 2 juegos

        Partida ida = partidas.get(0);
        Partida vuelta = partidas.get(1);
        assertEquals(1, ida.mesa());
        assertEquals(1, vuelta.mesa());                            // misma mesa...
        assertEquals(1, ida.juego());
        assertEquals(2, vuelta.juego());
        assertEquals(ida.blancasId(), vuelta.negrasId());          // ...con los colores invertidos
        assertEquals(ida.negrasId(), vuelta.blancasId());
    }

    @Test
    void enElDobleElByeValePorLasDosPartidas() {
        long t = torneo(SistemaJuego.DOBLE_ROUND_ROBIN);
        inscribir(t, 3, 3);
        service.iniciar(t);

        List<Partida> ronda1 = service.listarPartidas(t).stream().filter(p -> p.numeroRonda() == 1).toList();
        assertEquals(4, ronda1.size()); // 1 mesa real × 2 + bye × 2
        List<Partida> byes = ronda1.stream().filter(Partida::esBye).toList();
        assertEquals(2, byes.size());
        assertTrue(byes.stream().allMatch(p -> p.resultado() == Resultado.BYE));
        assertEquals(byes.get(0).blancasId(), byes.get(1).blancasId()); // el mismo jugador descansa
    }

    @Test
    void cadaJugadorTieneUnaBlancaYUnaNegraPorRonda() {
        long t = torneo(SistemaJuego.DOBLE_ROUND_ROBIN);
        List<Long> ids = inscribir(t, 6, 6);
        service.iniciar(t);

        for (int ronda = 1; ronda <= 5; ronda++) {
            final int r = ronda;
            List<Partida> deRonda = service.listarPartidas(t).stream().filter(p -> p.numeroRonda() == r).toList();
            for (long id : ids) {
                long blancas = deRonda.stream().filter(p -> p.blancasId() == id).count();
                long negras = deRonda.stream().filter(p -> !p.esBye() && p.negrasId() == id).count();
                assertEquals(1, blancas, "blancas del jugador " + id + " en la ronda " + r);
                assertEquals(1, negras, "negras del jugador " + id + " en la ronda " + r);
            }
        }
    }

    @Test
    void validaAntesDeIniciar() {
        long suizo = torneo(SistemaJuego.SUIZO);
        inscribir(suizo, 4, 4);
        assertThrows(ValidacionException.class, () -> service.iniciar(suizo));

        long pocos = torneo(SistemaJuego.ROUND_ROBIN);
        inscribir(pocos, 3, 1);
        assertThrows(ValidacionException.class, () -> service.iniciar(pocos));

        long rr = torneo(SistemaJuego.ROUND_ROBIN);
        inscribir(rr, 4, 4);
        service.iniciar(rr);
        assertThrows(ValidacionException.class, () -> service.iniciar(rr)); // dos veces no
    }

    @Test
    void resultadosConocenSusPuntos() {
        assertEquals(0.5, Resultado.TABLAS.puntosNegras());
        assertEquals(1.0, Resultado.INCOMPARECENCIA_BLANCAS.puntosNegras());
        assertEquals(0.0, Resultado.DOBLE_INCOMPARECENCIA.puntosNegras());
        assertEquals(Resultado.TABLAS, Resultado.desdeCodigo("1/2"));
        assertNull(Resultado.desdeCodigo(null));
        assertTrue(Resultado.GANAN_BLANCAS.cuentaParaElo());
        assertTrue(!Resultado.BYE.cuentaParaElo());
    }

    @Test
    void invertirUnResultadoDosVecesDaElMismo() {
        assertEquals(Resultado.GANAN_NEGRAS, Resultado.GANAN_BLANCAS.invertido());
        assertEquals(Resultado.INCOMPARECENCIA_BLANCAS, Resultado.INCOMPARECENCIA_NEGRAS.invertido());
        assertEquals(Resultado.TABLAS, Resultado.TABLAS.invertido());
        for (Resultado r : Resultado.values()) {
            assertEquals(r, r.invertido().invertido());
        }
    }

    @Test
    void alIniciarSeUsaElEloDeHoyYNoElDeLaInscripcion() {
        long t = torneo(SistemaJuego.ROUND_ROBIN);
        List<Long> ids = inscribir(t, 3, 3); // Elo 1800, 1790, 1780 → números 1, 2, 3
        // Entre la inscripción y el torneo, al tercero le corrigen el Elo a 1900
        jugadorRepo.fijarEloInicial(ids.get(2), Modalidad.RAPIDO, 1900);

        service.iniciar(t);

        Inscrito tercero = inscripciones.listar(t).stream()
                .filter(i -> i.jugadorId() == ids.get(2)).findFirst().orElseThrow();
        assertEquals(1900, tercero.eloAlInscribir());
        assertEquals(1, tercero.numeroSalida()); // ahora es el de mayor Elo
    }

    @Test
    void elSorteoDaLosNumerosDel1AlNSinRepetirYConLaMismaSemillaSaleIgual() {
        long t1 = torneo(SistemaJuego.ROUND_ROBIN);
        inscribir(t1, 6, 6);
        service.iniciar(t1, true, new Random(42));
        List<Integer> numeros = inscripciones.listar(t1).stream().map(Inscrito::numeroSalida).sorted().toList();
        assertEquals(List.of(1, 2, 3, 4, 5, 6), numeros);

        // Misma semilla → mismo orden de apellidos (el sorteo es reproducible en los tests)
        long t2 = torneo(SistemaJuego.ROUND_ROBIN);
        inscribir(t2, 6, 6);
        service.iniciar(t2, true, new Random(42));
        assertEquals(apellidosEnOrden(t1), apellidosEnOrden(t2));
    }

    @Test
    void elSorteoNoSiempreCoincideConElOrdenPorElo() {
        long porElo = torneo(SistemaJuego.ROUND_ROBIN);
        inscribir(porElo, 6, 6);
        service.iniciar(porElo);
        List<String> ordenElo = apellidosEnOrden(porElo); // N0, N1, ..., N5

        boolean algunoDistinto = false;
        for (int semilla = 1; semilla <= 5 && !algunoDistinto; semilla++) {
            long t = torneo(SistemaJuego.ROUND_ROBIN);
            inscribir(t, 6, 6);
            service.iniciar(t, true, new Random(semilla));
            algunoDistinto = !apellidosEnOrden(t).equals(ordenElo);
        }
        assertTrue(algunoDistinto);
    }

    private List<String> apellidosEnOrden(long torneoId) {
        return inscripciones.listar(torneoId).stream().map(i -> i.jugador().apellidos()).toList();
    }

    // ------------------------------------------------------------- suizo

    /** Pone resultado a todas las partidas pendientes de la ronda (gana siempre el de blancas) y la cierra. */
    private boolean jugarYCerrar(long t, int ronda) {
        for (Partida p : service.listarPartidas(t)) {
            if (p.numeroRonda() == ronda && p.pendiente()) {
                service.registrarResultado(t, p.id(), Resultado.GANAN_BLANCAS);
            }
        }
        return service.cerrarRonda(t, ronda);
    }

    @Test
    void elSuizoIniciaSoloConLaRonda1() {
        long t = torneo(SistemaJuego.SUIZO); // 5 rondas
        inscribir(t, 7, 7);
        service.iniciar(t);

        assertEquals(1, service.listarRondas(t).size());
        assertEquals(4, service.listarPartidas(t).size()); // 3 mesas + 1 bye
        Torneo leido = torneoRepo.buscarPorId(t).orElseThrow();
        assertEquals(EstadoTorneo.EN_CURSO, leido.estado());
        assertEquals(5, leido.rondas()); // NO se cambia a 1: el torneo sigue teniendo 5 rondas
    }

    @Test
    void elSuizoSeEmparejaRondaPorRondaHastaTerminarSinRepetirRivales() {
        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 8, 8);
        service.iniciar(t);

        for (int ronda = 1; ronda <= 5; ronda++) {
            assertFalse(service.faltaEmparejar(t)); // con la ronda abierta no se empareja la siguiente
            boolean termino = jugarYCerrar(t, ronda);
            assertEquals(ronda == 5, termino);
            if (!termino) {
                assertTrue(service.faltaEmparejar(t));
                assertEquals(ronda + 1, service.emparejarSiguiente(t));
            }
        }
        assertEquals(EstadoTorneo.FINALIZADO, torneoRepo.buscarPorId(t).orElseThrow().estado());

        Set<String> cruces = new HashSet<>();
        for (Partida p : service.listarPartidas(t)) {
            String cruce = Math.min(p.blancasId(), p.negrasId()) + "-" + Math.max(p.blancasId(), p.negrasId());
            assertTrue(cruces.add(cruce), "Se repitió el cruce " + cruce);
        }
        assertEquals(20, cruces.size()); // 5 rondas × 4 mesas
    }

    @Test
    void noSeEmparejaLaSiguienteConLaRondaAbierta() {
        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 6, 6);
        service.iniciar(t);
        assertThrows(ValidacionException.class, () -> service.emparejarSiguiente(t));
    }

    @Test
    void unSuizoNoPuedeTenerMasRondasQueRivales() {
        long t = torneo(SistemaJuego.SUIZO); // 5 rondas
        inscribir(t, 5, 5);                  // solo 4 rivales posibles por jugador
        ValidacionException e = assertThrows(ValidacionException.class, () -> service.iniciar(t));
        assertTrue(e.errores().get(0).contains("máximo 4 rondas"));
    }

    @Test
    void elDobleSuizoJuegaIdaYVueltaEnCadaRonda() {
        long t = torneo(SistemaJuego.DOBLE_SUIZO);
        inscribir(t, 6, 6);
        service.iniciar(t);
        List<Partida> r1 = service.listarPartidas(t);
        assertEquals(6, r1.size()); // 3 mesas × 2 partidas
        Partida ida = r1.get(0);
        Partida vuelta = r1.get(1);
        assertEquals(ida.mesa(), vuelta.mesa());
        assertEquals(ida.blancasId(), (long) vuelta.negrasId()); // en la vuelta se cambian los colores
    }

    @Test
    void unDobleSuizoCompletoSeJuegaDeIdaYVueltaSinRepetirRival() {
        long t = torneo(SistemaJuego.DOBLE_SUIZO); // 5 rondas
        inscribir(t, 7, 7);                         // impar: cada ronda hay un bye
        service.iniciar(t);
        for (int ronda = 1; ronda <= 5; ronda++) {
            boolean termino = jugarYCerrar(t, ronda);
            if (!termino) {
                service.emparejarSiguiente(t);
            }
        }
        assertEquals(EstadoTorneo.FINALIZADO, torneoRepo.buscarPorId(t).orElseThrow().estado());

        Map<String, Integer> vecesPorCruce = new HashMap<>();
        Map<Long, Integer> byes = new HashMap<>();
        for (Partida p : service.listarPartidas(t)) {
            if (p.esBye()) {
                byes.merge(p.blancasId(), 1, Integer::sum);
                continue;
            }
            String cruce = Math.min(p.blancasId(), p.negrasId()) + "-" + Math.max(p.blancasId(), p.negrasId());
            vecesPorCruce.merge(cruce, 1, Integer::sum);
        }
        // Cada pareja se enfrentó exactamente 2 veces (la ida y la vuelta de UNA ronda)
        assertTrue(vecesPorCruce.values().stream().allMatch(v -> v == 2), vecesPorCruce.toString());
        // 5 byes, cada uno guardado como 2 partidas BYE, y nadie repitió bye
        assertEquals(5, byes.size());
        assertTrue(byes.values().stream().allMatch(v -> v == 2));
    }
    // ------------------------------------------------------------- retiros

    @Test
    void unRetiradoNoSeEmparejaEnLasRondasSiguientes() {
        long t = torneo(SistemaJuego.SUIZO);
        List<Long> ids = inscribir(t, 8, 8);
        service.iniciar(t);
        jugarYCerrar(t, 1);

        long retirado = ids.get(0);
        service.retirar(t, retirado);
        service.emparejarSiguiente(t);

        List<Partida> ronda2 = service.listarPartidas(t).stream().filter(p -> p.numeroRonda() == 2).toList();
        assertEquals(4, ronda2.size()); // 7 jugadores: 3 mesas + 1 bye
        assertTrue(ronda2.stream().noneMatch(p -> p.blancasId() == retirado
                || (p.negrasId() != null && p.negrasId() == retirado)));
        assertTrue(inscripciones.listar(t).stream().anyMatch(i -> i.jugadorId() == retirado && i.retirado()));
    }

    @Test
    void alRetirarseSusPartidasPendientesSeDanPorPerdidas() {
        long t = torneo(SistemaJuego.ROUND_ROBIN);
        List<Long> ids = inscribir(t, 4, 4); // 3 rondas: el jugador tiene 3 partidas pendientes
        service.iniciar(t);

        long retirado = ids.get(0);
        assertEquals(3, service.retirar(t, retirado));
        for (Partida p : service.listarPartidas(t)) {
            if (p.blancasId() == retirado) {
                assertEquals(Resultado.INCOMPARECENCIA_BLANCAS, p.resultado()); // gana el rival (negras)
            } else if (p.negrasId() == retirado) {
                assertEquals(Resultado.INCOMPARECENCIA_NEGRAS, p.resultado());
            }
        }
    }

    @Test
    void lasPartidasYaJugadasDelRetiradoNoCambian() {
        long t = torneo(SistemaJuego.SUIZO);
        List<Long> ids = inscribir(t, 6, 6);
        service.iniciar(t);
        jugarYCerrar(t, 1); // gana siempre blancas
        service.retirar(t, ids.get(0));
        List<Partida> ronda1 = service.listarPartidas(t).stream().filter(p -> p.numeroRonda() == 1).toList();
        assertTrue(ronda1.stream().allMatch(p -> p.resultado() == Resultado.GANAN_BLANCAS));
    }

    @Test
    void unReincorporadoVuelveASerEmparejado() {
        long t = torneo(SistemaJuego.SUIZO);
        List<Long> ids = inscribir(t, 6, 6);
        service.iniciar(t);
        jugarYCerrar(t, 1);
        long jugador = ids.get(3);
        service.retirar(t, jugador);
        service.reincorporar(t, jugador);
        service.emparejarSiguiente(t);
        List<Partida> ronda2 = service.listarPartidas(t).stream().filter(p -> p.numeroRonda() == 2).toList();
        assertTrue(ronda2.stream().anyMatch(p -> p.blancasId() == jugador
                || (p.negrasId() != null && p.negrasId() == jugador)));
    }

    @Test
    void soloSeRetiraEnUnTorneoEnCurso() {
        long t = torneo(SistemaJuego.SUIZO);
        List<Long> ids = inscribir(t, 6, 6);
        assertThrows(ValidacionException.class, () -> service.retirar(t, ids.get(0))); // en borrador: «Quitar»
    }
    // ------------------------------------------------------------- editor manual

    /** Las partidas de una ronda, como texto "blancas-negras" con los ids (o "id-bye"). */
    private List<String> mesas(long t, int ronda) {
        return service.listarPartidas(t).stream().filter(p -> p.numeroRonda() == ronda && p.juego() == 1)
                .map(p -> p.blancasId() + "-" + (p.esBye() ? "bye" : p.negrasId())).toList();
    }

    @Test
    void intercambiarDosJugadoresDeMesasDistintas() {
        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 6, 6);
        service.iniciar(t);
        Partida m1 = service.listarPartidas(t).get(0);
        Partida m2 = service.listarPartidas(t).get(1);
        long a = m1.blancasId();
        long b = m2.blancasId();

        service.intercambiar(t, 1, a, b);

        Partida nueva1 = service.listarPartidas(t).get(0);
        Partida nueva2 = service.listarPartidas(t).get(1);
        assertEquals(b, nueva1.blancasId());           // b ocupa el lugar de a...
        assertEquals(m1.negrasId(), nueva1.negrasId());
        assertEquals(a, nueva2.blancasId());           // ...y a el de b
        assertEquals(m2.negrasId(), nueva2.negrasId());
    }

    @Test
    void intercambiarALosDosDeUnaMesaInvierteLosColores() {
        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 6, 6);
        service.iniciar(t);
        Partida m1 = service.listarPartidas(t).get(0);
        service.intercambiar(t, 1, m1.blancasId(), m1.negrasId());
        Partida nueva = service.listarPartidas(t).get(0);
        assertEquals(m1.negrasId(), nueva.blancasId());
        assertEquals(m1.blancasId(), (long) nueva.negrasId());
    }

    @Test
    void elByeTambienSePuedeMover() {
        long t = torneo(SistemaJuego.SUIZO);
        List<Long> ids = inscribir(t, 7, 7);
        service.iniciar(t);
        Partida bye = service.listarPartidas(t).stream().filter(Partida::esBye).findFirst().orElseThrow();
        long conBye = bye.blancasId();
        long otro = ids.get(0);
        service.intercambiar(t, 1, conBye, otro);
        Partida nuevoBye = service.listarPartidas(t).stream().filter(Partida::esBye).findFirst().orElseThrow();
        assertEquals(otro, nuevoBye.blancasId());
        assertEquals(Resultado.BYE, nuevoBye.resultado());
    }

    @Test
    void avisaSiElIntercambioProvocaUnaRevancha() {
        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 6, 6);
        service.iniciar(t);
        List<Partida> r1 = service.listarPartidas(t);
        jugarYCerrar(t, 1);
        service.emparejarSiguiente(t);

        // En la ronda 2, pongo a los rivales de la mesa 1 de la ronda 1 frente a frente otra vez
        long x = r1.get(0).blancasId();
        long y = r1.get(0).negrasId();
        Partida mesaDeX = service.listarPartidas(t).stream()
                .filter(p -> p.numeroRonda() == 2 && (p.blancasId() == x || p.negrasId() == x)).findFirst().orElseThrow();
        long rivalDeX = mesaDeX.blancasId() == x ? mesaDeX.negrasId() : mesaDeX.blancasId();

        List<String> avisos = service.revisarIntercambio(t, 2, rivalDeX, y);
        assertTrue(avisos.stream().anyMatch(a -> a.contains("ya jugaron")), avisos.toString());
        assertTrue(service.revisarIntercambio(t, 2, x, rivalDeX).isEmpty()); // invertir colores: sin avisos
    }

    @Test
    void conResultadosOEnRoundRobinNoSeEdita() {
        long rr = torneo(SistemaJuego.ROUND_ROBIN);
        inscribir(rr, 4, 4);
        service.iniciar(rr);
        assertFalse(service.sePuedeEditar(rr, 1));

        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 6, 6);
        service.iniciar(t);
        assertTrue(service.sePuedeEditar(t, 1));
        Partida p = service.listarPartidas(t).get(0);
        service.registrarResultado(t, p.id(), Resultado.TABLAS);
        assertFalse(service.sePuedeEditar(t, 1));
        assertThrows(ValidacionException.class, () -> service.intercambiar(t, 1, p.blancasId(), p.negrasId()));
    }

    @Test
    void enElDobleSuizoSeCambianLaIdaYLaVuelta() {
        long t = torneo(SistemaJuego.DOBLE_SUIZO);
        inscribir(t, 6, 6);
        service.iniciar(t);
        List<String> antes = mesas(t, 1);
        Partida m1 = service.listarPartidas(t).get(0);
        Partida m2 = service.listarPartidas(t).get(2); // mesa 2, juego 1
        service.intercambiar(t, 1, m1.negrasId(), m2.negrasId());

        List<Partida> despues = service.listarPartidas(t);
        assertEquals(m2.negrasId(), despues.get(0).negrasId());     // ida de la mesa 1
        assertEquals(m2.negrasId(), (Long) despues.get(1).blancasId()); // vuelta de la mesa 1
        assertEquals(3, mesas(t, 1).size());
        assertFalse(antes.equals(mesas(t, 1)));
    }
    // ------------------------------------------------------------- clasificación

    @Test
    void laClasificacionOrdenaPorPuntosEIncluyeALosRetirados() {
        long t = torneo(SistemaJuego.SUIZO);
        List<Long> ids = inscribir(t, 6, 6);
        service.iniciar(t);
        jugarYCerrar(t, 1); // gana siempre blancas
        service.retirar(t, ids.get(5));

        var tabla = service.clasificacion(t);
        assertEquals(6, tabla.size()); // el retirado sigue en la tabla
        for (int i = 1; i < tabla.size(); i++) {
            assertTrue(tabla.get(i - 1).puntos() >= tabla.get(i).puntos());
        }
        assertEquals(3, tabla.stream().filter(f -> f.puntos() == 1.0).count()); // 3 ganadores de la ronda 1
    }

    // ---------------------------------------------------------------- entrada tarde y byes del árbitro

    private long nuevoJugador(String apellido) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.RAPIDO, 1500);
        return jugadores.crear(new Jugador(null, "Tarde", apellido, null, null, null, null, null, null, true),
                elos, true).id();
    }

    private double puntosDe(long t, long jugadorId) {
        return service.clasificacion(t).stream().filter(f -> f.jugadorId() == jugadorId).findFirst()
                .orElseThrow().puntos();
    }

    @Test
    void quienEntraEnLaRonda3RecibeSusPuntosComoByesYJuegaDesdeLaSiguiente() {
        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 8, 8);
        service.iniciar(t);
        jugarYCerrar(t, 1);
        service.emparejarSiguiente(t);
        jugarYCerrar(t, 2);
        service.emparejarSiguiente(t); // la ronda 3 ya está emparejada cuando llega
        long tarde = nuevoJugador("Llegó");

        service.entrarTarde(t, tarde, 1.5);

        Inscrito inscrito = inscripciones.listar(t).stream().filter(i -> i.jugadorId() == tarde).findFirst().orElseThrow();
        assertEquals(9, inscrito.numeroSalida()); // nadie más cambia de número
        List<Partida> suyas = service.listarPartidas(t).stream().filter(p -> p.blancasId() == tarde).toList();
        assertEquals(2, suyas.size());
        assertEquals(1.0, suyas.get(0).puntosBye()); // ronda 1
        assertEquals(0.5, suyas.get(1).puntosBye()); // ronda 2
        assertTrue(suyas.stream().allMatch(Partida::byeDelArbitro));
        assertEquals(1.5, puntosDe(t, tarde));

        // Llegó a tiempo para la ronda 3: el árbitro le da medio punto, que cuenta al cerrar la ronda
        service.darBye(t, 3, tarde, 0.5);
        assertEquals(1.5, puntosDe(t, tarde));
        jugarYCerrar(t, 3);
        assertEquals(2.0, puntosDe(t, tarde));

        service.emparejarSiguiente(t);
        assertTrue(service.listarPartidas(t).stream()
                .anyMatch(p -> p.numeroRonda() == 4 && (p.blancasId() == tarde || Long.valueOf(tarde).equals(p.negrasId()))));
    }

    @Test
    void elAusenteQueSeQuitoAlIniciarPuedeEntrarDespues() {
        long t = torneo(SistemaJuego.SUIZO);
        List<Long> ids = inscribir(t, 8, 7);
        service.iniciar(t);
        long ausente = ids.get(7);
        assertFalse(inscripciones.listar(t).stream().anyMatch(i -> i.jugadorId() == ausente));

        service.entrarTarde(t, ausente, 0);

        assertTrue(inscripciones.listar(t).stream().anyMatch(i -> i.jugadorId() == ausente));
        assertEquals(0.0, puntosDe(t, ausente));
        assertThrows(ValidacionException.class, () -> service.entrarTarde(t, ausente, 0)); // ya está
    }

    @Test
    void entrarTardeTieneLimitesYNoAplicaEnRoundRobin() {
        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 8, 8);
        service.iniciar(t);
        jugarYCerrar(t, 1);
        long tarde = nuevoJugador("Llegó");
        assertThrows(ValidacionException.class, () -> service.entrarTarde(t, tarde, 1.5)); // 1 ronda: máx. 1
        assertThrows(ValidacionException.class, () -> service.entrarTarde(t, tarde, -1));
        assertFalse(inscripciones.listar(t).stream().anyMatch(i -> i.jugadorId() == tarde)); // no quedó a medias

        long rr = torneo(SistemaJuego.ROUND_ROBIN);
        inscribir(rr, 4, 4);
        service.iniciar(rr);
        assertThrows(ValidacionException.class, () -> service.entrarTarde(rr, tarde, 0));
    }

    @Test
    void elArbitroPuedeCambiarOQuitarElByeDeLaRondaAbierta() {
        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 7, 7);
        service.iniciar(t);
        Partida bye = service.listarPartidas(t).stream().filter(Partida::esBye).findFirst().orElseThrow();

        service.cambiarBye(t, bye.id(), 0.5);
        assertThrows(ValidacionException.class, () -> service.cambiarBye(t, bye.id(), 2)); // más que una victoria
        Partida cambiado = service.listarPartidas(t).stream().filter(Partida::esBye).findFirst().orElseThrow();
        assertEquals(0.5, cambiado.puntosBye());
        assertFalse(cambiado.byeDelArbitro()); // sigue siendo el bye del emparejador: ya "tuvo bye"
        jugarYCerrar(t, 1);
        assertEquals(0.5, puntosDe(t, bye.blancasId()));
        assertThrows(ValidacionException.class, () -> service.quitarBye(t, bye.id())); // ronda cerrada

        service.emparejarSiguiente(t);
        Partida bye2 = service.listarPartidas(t).stream()
                .filter(p -> p.numeroRonda() == 2 && p.esBye()).findFirst().orElseThrow();
        assertTrue(bye2.blancasId() != bye.blancasId());
        service.quitarBye(t, bye2.id());
        assertFalse(service.listarPartidas(t).stream().anyMatch(p -> p.numeroRonda() == 2 && p.esBye()));
    }

    @Test
    void noSeDaByeAQuienYaTienePartidaEnLaRonda() {
        long t = torneo(SistemaJuego.SUIZO);
        List<Long> ids = inscribir(t, 8, 8);
        service.iniciar(t);
        assertThrows(ValidacionException.class, () -> service.darBye(t, 1, ids.get(0), 1));
    }

    @Test
    void enElDobleSuizoElValorDelByeVaEnLaPrimeraPartida() {
        long t = torneo(SistemaJuego.DOBLE_SUIZO);
        inscribir(t, 7, 7);
        service.iniciar(t);
        Partida bye = service.listarPartidas(t).stream().filter(Partida::esBye).findFirst().orElseThrow();

        service.cambiarBye(t, bye.id(), 1.5); // en el doble una ronda da hasta 2 puntos
        assertThrows(ValidacionException.class, () -> service.cambiarBye(t, bye.id(), 2.5));
        jugarYCerrar(t, 1);

        assertEquals(1.5, puntosDe(t, bye.blancasId()));
    }

    @Test
    void elByeDelArbitroPuedeLlegarHastaLoQueTendriaGanandoTodo() {
        long t = torneo(SistemaJuego.SUIZO);
        inscribir(t, 8, 8);
        service.iniciar(t);
        jugarYCerrar(t, 1);
        service.emparejarSiguiente(t);
        jugarYCerrar(t, 2);
        service.emparejarSiguiente(t);
        long tarde = nuevoJugador("Llegó");
        service.entrarTarde(t, tarde, 0.5); // le dieron solo medio punto al entrar

        // En la ronda 3 puede llegar a 3 en total: le faltan 2,5
        assertThrows(ValidacionException.class, () -> service.darBye(t, 3, tarde, 3));
        service.darBye(t, 3, tarde, 2.5);
        jugarYCerrar(t, 3);
        assertEquals(3.0, puntosDe(t, tarde));
    }
}
