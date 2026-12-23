package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.Ronda;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.domain.pairing.Emparejamiento;
import co.fundacion.ajedrez.domain.pairing.RondaGenerada;
import co.fundacion.ajedrez.domain.pairing.TablasBerger;
import co.fundacion.ajedrez.repository.InscripcionRepository;
import co.fundacion.ajedrez.repository.RondaRepository;
import co.fundacion.ajedrez.repository.RondaRepository.PartidaNueva;
import co.fundacion.ajedrez.repository.RondaRepository.RondaNueva;
import co.fundacion.ajedrez.repository.TorneoRepository;
import co.fundacion.ajedrez.domain.pairing.Color;
import co.fundacion.ajedrez.domain.pairing.EmparejadorSuizo;
import co.fundacion.ajedrez.domain.pairing.HistorialJugador;
import co.fundacion.ajedrez.repository.RondaRepository.CambioJugadores;
import co.fundacion.ajedrez.domain.clasificacion.Clasificacion;
import co.fundacion.ajedrez.domain.clasificacion.FilaClasificacion;
import java.util.HashMap;
import java.util.Objects;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Iniciar el torneo, emparejar rondas (round robin y suizo), resultados y consultas. */
public class RondaService {

    public static final int MINIMO_JUGADORES = 2;

    private final TorneoRepository torneos;
    private final InscripcionRepository inscripciones;
    private final InscripcionService inscripcionService;
    private final RondaRepository rondas;

    public RondaService(TorneoRepository torneos, InscripcionRepository inscripciones,
                        InscripcionService inscripcionService, RondaRepository rondas) {
        this.torneos = torneos;
        this.inscripciones = inscripciones;
        this.inscripcionService = inscripcionService;
        this.rondas = rondas;
    }

    /** Inscritos que NO marcaron asistencia: al iniciar se sacarán del torneo. */
    public List<Inscrito> ausentes(long torneoId) {
        return inscripciones.listar(torneoId).stream().filter(i -> !i.presente()).toList();
    }

    /**
     * Inicia un torneo:
     *   1. quita a los inscritos ausentes, toma su Elo de hoy y los numera (por Elo o sorteo);
     *   2. round robin: genera TODAS las rondas con las tablas de Berger;
     *      suizo: empareja solo la ronda 1 (las demás, con {@link #emparejarSiguiente});
     *   3. las guarda y pasa el torneo a EN_CURSO (todo en una transacción).
     */
    public void iniciar(long torneoId) {
        iniciar(torneoId, false, new Random());
    }

    /** @param sortear true = números de salida por sorteo; false = por Elo (de mayor a menor) */
    public void iniciar(long torneoId, boolean sortear) {
        iniciar(torneoId, sortear, new Random());
    }

    /** Versión con el {@link Random} explícito, para poder probar el sorteo con una semilla fija. */
    void iniciar(long torneoId, boolean sortear, Random azar) {
        Torneo t = torneos.buscarPorId(torneoId)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
        if (t.estado() != EstadoTorneo.BORRADOR) {
            throw new ValidacionException(List.of("El torneo ya fue iniciado."));
        }
        long presentes = inscripciones.listar(torneoId).stream().filter(Inscrito::presente).count();
        if (presentes < MINIMO_JUGADORES) {
            throw new ValidacionException(List.of("Se necesitan al menos " + MINIMO_JUGADORES
                    + " jugadores presentes para iniciar (hay " + presentes + ")."));
        }
        if (!t.sistema().esRoundRobin() && t.rondas() > presentes - 1) {
            throw new ValidacionException(List.of("Con " + presentes + " jugadores un suizo puede tener como "
                    + "máximo " + (presentes - 1) + " rondas (cada uno tiene " + (presentes - 1)
                    + " rivales posibles). Edita el torneo y baja el número de rondas."));
        }

        // 1) Fuera los ausentes, foto del Elo de HOY y números 1..n (por Elo o por sorteo)
        for (Inscrito ausente : ausentes(torneoId)) {
            inscripciones.quitar(torneoId, ausente.jugadorId());
        }
        inscripcionService.actualizarElos(torneoId);
        if (sortear) {
            inscripcionService.sortearNumeros(torneoId, azar);
        } else {
            inscripcionService.renumerar(torneoId);
        }
        List<Inscrito> jugadores = inscripciones.listar(torneoId); // ya ordenados por número de salida

        // 2) Round robin: todas las rondas de una vez (tablas de Berger, con números de salida)
        if (t.sistema().esRoundRobin()) {
            List<RondaNueva> nuevas = new ArrayList<>();
            for (RondaGenerada rg : TablasBerger.generar(jugadores.size(), false)) {
                nuevas.add(aRondaNueva(rg, jugadores, t));
            }
            rondas.guardarInicio(torneoId, nuevas.size(), nuevas);
            return;
        }
        // 2) Suizo: solo la ronda 1. El color del número 1 se sortea, como en FIDE
        Color colorDelPrimero = azar.nextBoolean() ? Color.BLANCAS : Color.NEGRAS;
        RondaGenerada r1 = emparejarSuizo(t, jugadores, jugadores, List.of(), 1, colorDelPrimero);
        rondas.guardarInicio(torneoId, t.rondas(), List.of(aRondaNueva(r1, jugadores, t)));
    }

    /**
     * Suizo: empareja la siguiente ronda a partir de los resultados de las anteriores.
     * Exige que todas las rondas jugadas estén cerradas y que todavía falten rondas.
     *
     * @return el número de la ronda emparejada
     */
    public int emparejarSiguiente(long torneoId) {
        Torneo t = torneoEnCurso(torneoId);
        if (t.sistema().esRoundRobin()) {
            throw new ValidacionException(List.of("En round robin todas las rondas se emparejan al iniciar."));
        }
        List<Ronda> lista = rondas.listarRondas(torneoId);
        if (!lista.stream().allMatch(Ronda::cerrada)) {
            throw new ValidacionException(List.of("Primero hay que cerrar la ronda en juego."));
        }
        if (lista.size() >= t.rondas()) {
            throw new ValidacionException(List.of("Ya se emparejaron las " + t.rondas() + " rondas del torneo."));
        }
        int numero = lista.size() + 1;
            List<Inscrito> todos = inscripciones.listar(torneoId);
        List<Inscrito> activos = todos.stream().filter(i -> !i.retirado()).toList(); // los retirados no juegan
        if (activos.size() < MINIMO_JUGADORES) {
            throw new ValidacionException(List.of("Quedan menos de " + MINIMO_JUGADORES + " jugadores activos."));
        }
        RondaGenerada rg = emparejarSuizo(t, todos, activos, rondas.listarPartidas(torneoId), numero, Color.BLANCAS);
        rondas.agregarRonda(torneoId, aRondaNueva(rg, activos, t));
        return numero;
    }

    /** ¿Hay que emparejar otra ronda del suizo? (todas las jugadas cerradas y faltan rondas) */
    public boolean faltaEmparejar(long torneoId) {
        Torneo t = torneos.buscarPorId(torneoId).orElse(null);
        if (t == null || t.estado() != EstadoTorneo.EN_CURSO || t.sistema().esRoundRobin()) {
            return false;
        }
        List<Ronda> lista = rondas.listarRondas(torneoId);
        return lista.size() < t.rondas() && lista.stream().allMatch(Ronda::cerrada);
    }

    /**
     * Historial + emparejador; si no hay forma de emparejar, lo convierte en un aviso para el árbitro.
     *
     * @param todos   todos los inscritos: el historial necesita a los retirados (jugaron partidas)
     * @param activos los que se emparejan en esta ronda, por número de salida
     */
    private static RondaGenerada emparejarSuizo(Torneo t, List<Inscrito> todos, List<Inscrito> activos,List<Partida> jugadas, int numero, Color colorDelPrimero) {
        List<Long> idsTodos = todos.stream().map(Inscrito::jugadorId).toList();
        List<Long> idsActivos = activos.stream().map(Inscrito::jugadorId).toList();
        Map<Long, HistorialJugador> historial = HistorialJugador.calcular(idsTodos, jugadas, t.puntuacion());
        try {
            return EmparejadorSuizo.emparejar(idsActivos, historial, numero, colorDelPrimero);
        } catch (IllegalStateException e) {
            throw new ValidacionException(List.of(e.getMessage()
                    + " Puedes dar el torneo por terminado o emparejar a mano."));
        }
    }

    /**
     * Convierte números de salida en ids reales. En los sistemas "doble" cada mesa juega ida y vuelta
     * en la misma ronda: 2 partidas, la segunda con los colores invertidos. El bye vale por las dos.
     */
    private static RondaNueva aRondaNueva(RondaGenerada rg, List<Inscrito> jugadores, Torneo t) {
        int partidasPorMesa = t.sistema().partidasPorRonda();
        List<PartidaNueva> partidas = new ArrayList<>();
        for (Emparejamiento e : rg.mesas()) {
            long blancas = jugadores.get(e.blancas() - 1).jugadorId();
            Long negras = e.esBye() ? null : jugadores.get(e.negras() - 1).jugadorId();
            for (int juego = 1; juego <= partidasPorMesa; juego++) {
                if (e.esBye()) {
                    partidas.add(new PartidaNueva(e.mesa(), juego, blancas, null, Resultado.BYE));
                } else if (juego == 1) {
                    partidas.add(new PartidaNueva(e.mesa(), 1, blancas, negras, null));
                } else {
                    partidas.add(new PartidaNueva(e.mesa(), 2, negras, blancas, null)); // la vuelta
                }
            }
        }
        return new RondaNueva(rg.numero(), partidas);
    }
    // ------------------------------------------------------------- resultados
    /**
     * Registra el resultado de una partida (o lo borra si {@code resultado} es null).
     * Solo en torneos en curso y en rondas que no estén cerradas.
     */
    public void registrarResultado(long torneoId, long partidaId, Resultado resultado) {
        torneoEnCurso(torneoId);
        Partida p = rondas.listarPartidas(torneoId).stream()
                .filter(x -> x.id() == partidaId).findFirst()
                .orElseThrow(() -> new ValidacionException(List.of("La partida no pertenece a este torneo.")));
        if (p.esBye()) {
            throw new ValidacionException(List.of("Un descanso (bye) no lleva resultado."));
        }
        if (resultado == Resultado.BYE) {
            throw new ValidacionException(List.of("«Bye» no es un resultado válido para una partida con rival."));
        }
        Ronda ronda = ronda(torneoId, p.numeroRonda());
        if (ronda.cerrada()) {
            throw new ValidacionException(List.of("La ronda " + ronda.numero() + " ya está cerrada."));
        }
        rondas.actualizarResultado(partidaId, resultado);
    }

    /**
     * Revisa que se pueda corregir el resultado de una partida de una ronda YA CERRADA (por ejemplo,
     * si se anotó mal). No cambia nada: devuelve la partida para que quien corrige la use.
     * Sirve en torneos en curso, finalizados o con el Elo aplicado (ese caso lo termina EloService).
     */
    public Partida validarCorreccion(long torneoId, long partidaId, Resultado resultado) {
        Torneo t = torneos.buscarPorId(torneoId)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
        if (t.estado() == EstadoTorneo.BORRADOR) {
            throw new ValidacionException(List.of("El torneo todavía no ha empezado."));
        }
        Partida p = rondas.listarPartidas(torneoId).stream()
                .filter(x -> x.id() == partidaId).findFirst()
                .orElseThrow(() -> new ValidacionException(List.of("La partida no pertenece a este torneo.")));
        if (p.esBye()) {
            throw new ValidacionException(List.of("Un descanso (bye) no lleva resultado."));
        }
        if (resultado == null || resultado == Resultado.BYE) {
            throw new ValidacionException(List.of("Elige el resultado correcto de la partida."));
        }
        if (!ronda(torneoId, p.numeroRonda()).cerrada()) {
            throw new ValidacionException(List.of("La ronda " + p.numeroRonda()
                    + " sigue abierta: el resultado se cambia con los botones normales."));
        }
        if (resultado == p.resultado()) {
            throw new ValidacionException(List.of("La partida ya tiene ese resultado."));
        }
        return p;
    }

    /**
     * Corrige el resultado de una partida de una ronda cerrada, en un torneo en curso o finalizado
     * (sin Elo aplicado). La clasificación se recalcula sola; los emparejamientos de las rondas que
     * ya se hicieron NO cambian (así lo hacen también los árbitros: no se re-empareja hacia atrás).
     */
    public void corregirResultado(long torneoId, long partidaId, Resultado resultado) {
        validarCorreccion(torneoId, partidaId, resultado);
        Torneo t = torneos.buscarPorId(torneoId).orElseThrow();
        if (t.estado() == EstadoTorneo.ELO_APLICADO) {
            throw new ValidacionException(List.of("El Elo de este torneo ya se aplicó: la corrección ajusta el Elo."));
        }
        rondas.actualizarResultado(partidaId, resultado);
    }

    /**
     * Cierra una ronda: exige que todas sus partidas tengan resultado y que las anteriores estén cerradas.
     * Si es la última ronda, el torneo pasa a FINALIZADO.
     *
     * @return true si con esto el torneo terminó
     */
    public boolean cerrarRonda(long torneoId, int numero) {
        Torneo t = torneoEnCurso(torneoId);
        List<Ronda> lista = rondas.listarRondas(torneoId);
        Ronda ronda = ronda(torneoId, numero);
        if (ronda.cerrada()) {
            throw new ValidacionException(List.of("La ronda " + numero + " ya está cerrada."));
        }
        boolean anterioresCerradas = lista.stream().filter(r -> r.numero() < numero).allMatch(Ronda::cerrada);
        if (!anterioresCerradas) {
            throw new ValidacionException(List.of("Primero hay que cerrar las rondas anteriores."));
        }
        long pendientes = rondas.listarPartidas(torneoId).stream()
                .filter(p -> p.numeroRonda() == numero && p.pendiente()).count();
        if (pendientes > 0) {
            throw new ValidacionException(List.of("Faltan " + pendientes + " resultados en la ronda " + numero + "."));
        }
        rondas.cambiarEstadoRonda(ronda.id(), "CERRADA");

        boolean eraLaUltima = numero >= t.rondas(); // en suizo las rondas siguientes aún no existen
        if (eraLaUltima) {
            torneos.cambiarEstado(torneoId, EstadoTorneo.FINALIZADO);
        }
        return eraLaUltima;
    }

    // ------------------------------------------------------------- editor manual

    /** ¿Se pueden editar los emparejamientos de esta ronda? (suizo, en curso, ronda abierta y sin resultados) */
    public boolean sePuedeEditar(long torneoId, int numero) {
        try {
            partidasEditables(torneoId, numero);
            return true;
        } catch (ValidacionException e) {
            return false;
        }
    }

    /**
     * Revisa un intercambio SIN hacerlo: devuelve avisos para el árbitro (revanchas, bye repetido).
     * Lista vacía = el intercambio cumple las reglas.
     */
    public List<String> revisarIntercambio(long torneoId, int numero, long a, long b) {
        List<Partida> deLaRonda = partidasEditables(torneoId, numero);
        validarJugadores(deLaRonda, a, b);
        List<Partida> anteriores = rondas.listarPartidas(torneoId).stream()
                .filter(p -> p.numeroRonda() < numero).toList();
        Map<Long, String> nombres = new HashMap<>();
        inscripciones.listar(torneoId).forEach(i -> nombres.put(i.jugadorId(), i.jugador().nombreCompleto()));

        List<String> avisos = new ArrayList<>();
        for (Partida p : deLaRonda) {
            if (p.juego() != 1) {
                continue; // en los dobles, la vuelta tiene a los mismos dos jugadores
            }
            long blancas = cambiar(p.blancasId(), a, b);
            Long negras = p.negrasId() == null ? null : cambiar(p.negrasId(), a, b);
            if (negras == null && tuvoBye(anteriores, blancas)) {
                avisos.add(nombres.get(blancas) + " ya tuvo bye en una ronda anterior.");
            } else if (negras != null && yaJugaron(anteriores, blancas, negras)) {
                avisos.add(nombres.get(blancas) + " y " + nombres.get(negras) + " ya jugaron entre sí.");
            }
        }
        return avisos;
    }

    /**
     * Intercambia el lugar de dos jugadores en una ronda: cada uno pasa a la mesa y al color del otro.
     * Si están en la misma mesa, equivale a invertir los colores. El bye también se puede mover.
     * No revisa las reglas: eso lo hace {@link #revisarIntercambio} (el árbitro decide).
     */
    public void intercambiar(long torneoId, int numero, long a, long b) {
        List<Partida> deLaRonda = partidasEditables(torneoId, numero);
        validarJugadores(deLaRonda, a, b);
        List<CambioJugadores> cambios = new ArrayList<>();
        for (Partida p : deLaRonda) {
            long blancas = cambiar(p.blancasId(), a, b);
            Long negras = p.negrasId() == null ? null : cambiar(p.negrasId(), a, b);
            if (blancas != p.blancasId() || !Objects.equals(negras, p.negrasId())) {
                cambios.add(new CambioJugadores(p.id(), blancas, negras));
            }
        }
        rondas.cambiarJugadores(cambios);
    }

    /** Partidas de una ronda que se puede editar; si no se puede, explica por qué. */
    private List<Partida> partidasEditables(long torneoId, int numero) {
        Torneo t = torneoEnCurso(torneoId);
        if (t.sistema().esRoundRobin()) {
            throw new ValidacionException(List.of(
                    "En round robin los emparejamientos salen de las tablas de Berger y no se editan."));
        }
        if (ronda(torneoId, numero).cerrada()) {
            throw new ValidacionException(List.of("La ronda " + numero + " ya está cerrada."));
        }
        List<Partida> deLaRonda = rondas.listarPartidas(torneoId).stream()
                .filter(p -> p.numeroRonda() == numero).toList();
        if (deLaRonda.stream().anyMatch(p -> !p.esBye() && !p.pendiente())) {
            throw new ValidacionException(List.of("Ya hay resultados en la ronda " + numero
                    + ". Bórralos antes de cambiar los emparejamientos."));
        }
        return deLaRonda;
    }

    private static void validarJugadores(List<Partida> deLaRonda, long a, long b) {
        if (a == b) {
            throw new ValidacionException(List.of("Elige dos jugadores distintos."));
        }
        for (long id : List.of(a, b)) {
            boolean juega = deLaRonda.stream().anyMatch(p -> p.blancasId() == id
                    || (p.negrasId() != null && p.negrasId() == id));
            if (!juega) {
                throw new ValidacionException(List.of("Uno de los jugadores no está en esta ronda."));
            }
        }
    }

    /** a ↔ b; cualquier otro id queda igual. */
    private static long cambiar(long id, long a, long b) {
        return id == a ? b : id == b ? a : id;
    }

    private static boolean yaJugaron(List<Partida> partidas, long x, long y) {
        return partidas.stream().anyMatch(p -> !p.esBye() && p.resultado() != null && p.resultado().cuentaParaElo()
                && ((p.blancasId() == x && p.negrasId() == y) || (p.blancasId() == y && p.negrasId() == x)));
    }

    private static boolean tuvoBye(List<Partida> partidas, long id) {
        return partidas.stream().anyMatch(p -> p.esBye() && p.blancasId() == id);
    }
    
    
    // ------------------------------------------------------------- entrada tarde y byes del árbitro

    /**
     * Mete en un suizo ya iniciado a alguien que llegó tarde (o a quien se marcó ausente al iniciar).
     * Recibe el siguiente número de salida y, si el árbitro quiere, puntos por las rondas cerradas que
     * se perdió: se reparten como byes, como mucho lo que da ganar una ronda (1,5 en partidas a 1 punto
     * = 1 en la ronda 1 y 0,5 en la ronda 2). En la ronda abierta no juega: si llegó a tiempo, el
     * árbitro le puede dar un bye con {@link #darBye}; desde la siguiente ronda ya se le empareja.
     *
     * @param puntos total a repartir, en puntos del torneo (0 = sin puntos por lo perdido)
     */
    public void entrarTarde(long torneoId, long jugadorId, double puntos) {
        Torneo t = torneoEnCurso(torneoId);
        if (t.sistema().esRoundRobin()) {
            throw new ValidacionException(List.of("En round robin el calendario se arma al iniciar: "
                    + "no se puede agregar a nadie después."));
        }
        List<Ronda> cerradas = rondas.listarRondas(torneoId).stream().filter(Ronda::cerrada).toList();
        double maximo = cerradas.size() * maximoBye(t);
        if (puntos < 0 || puntos > maximo + 1e-9) {
            throw new ValidacionException(List.of(cerradas.isEmpty()
                    ? "Todavía no hay rondas cerradas: no hay puntos que darle por rondas perdidas."
                    : "Por " + cerradas.size() + (cerradas.size() == 1 ? " ronda perdida" : " rondas perdidas")
                    + " se le pueden dar entre 0 y " + numero(maximo) + " puntos."));
        }
        inscripcionService.inscribirEnCurso(t, jugadorId);
        double quedan = puntos;
        for (Ronda r : cerradas) {
            if (quedan <= 1e-9) {
                break;
            }
            double estaRonda = Math.min(quedan, maximoBye(t));
            rondas.insertarBye(r.id(), siguienteMesa(torneoId, r.numero()), jugadorId, estaRonda);
            quedan -= estaRonda;
        }
    }

    /**
     * Bye a criterio del árbitro en la ronda abierta (alguien que llegó tarde y ya estaban emparejados,
     * por ejemplo), con el valor que él quiera. Solo a quien no tenga partida en esa ronda.
     */
    public void darBye(long torneoId, int numero, long jugadorId, double puntos) {
        Torneo t = torneoEnCurso(torneoId);
        Ronda r = rondaAbierta(torneoId, numero);
        Inscrito i = inscrito(torneoId, jugadorId);
        // Puede valer hasta lo que el jugador podría tener tras esta ronda si las hubiera ganado todas
        // (sirve para quien llegó tarde y no recibió puntos por las rondas que se perdió)
        double tope = maximoBye(t) * numero - puntosAntesDe(torneoId, t, numero, jugadorId);
        if (puntos < 0 || puntos > tope + 1e-9) {
            throw new ValidacionException(List.of("A " + i.jugador().nombreCompleto() + " se le pueden dar entre 0 y "
                    + numero(Math.max(tope, 0)) + " puntos en la ronda " + numero + "."));
        }
        if (i.retirado()) {
            throw new ValidacionException(List.of(i.jugador().nombreCompleto() + " está retirado: primero "
                    + "reincorpóralo."));
        }
        boolean tienePartida = rondas.listarPartidas(torneoId).stream()
                .anyMatch(p -> p.numeroRonda() == numero && juega(p, jugadorId));
        if (tienePartida) {
            throw new ValidacionException(List.of(i.jugador().nombreCompleto() + " ya tiene partida o bye en la "
                    + "ronda " + numero + "."));
        }
        rondas.insertarBye(r.id(), siguienteMesa(torneoId, numero), jugadorId, puntos);
    }

    /**
     * Cambia lo que vale un bye de la ronda abierta (el del emparejador o uno del árbitro). En los
     * sistemas dobles el bye ocupa dos partidas: el valor se pone en la primera y la otra queda en 0.
     */
    public void cambiarBye(long torneoId, long partidaId, double puntos) {
        Torneo t = torneoEnCurso(torneoId);
        validarValorBye(t, puntos);
        List<Partida> delBye = partidasDelBye(torneoId, partidaId);
        for (int k = 0; k < delBye.size(); k++) {
            rondas.cambiarPuntosBye(delBye.get(k).id(), k == 0 ? puntos : 0.0);
        }
    }

    /** Quita un bye de la ronda abierta: ese jugador queda sin partida ni puntos en la ronda. */
    public void quitarBye(long torneoId, long partidaId) {
        torneoEnCurso(torneoId);
        rondas.eliminarPartidas(partidasDelBye(torneoId, partidaId).stream().map(Partida::id).toList());
    }

    /** El bye (sus 1 o 2 partidas, por juego) de esa partida, comprobando que esté en una ronda abierta. */
    private List<Partida> partidasDelBye(long torneoId, long partidaId) {
        List<Partida> todas = rondas.listarPartidas(torneoId);
        Partida p = todas.stream().filter(x -> x.id() == partidaId).findFirst()
                .orElseThrow(() -> new ValidacionException(List.of("La partida no existe en este torneo.")));
        if (!p.esBye()) {
            throw new ValidacionException(List.of("Esa partida no es un bye."));
        }
        rondaAbierta(torneoId, p.numeroRonda());
        return todas.stream()
                .filter(x -> x.esBye() && x.numeroRonda() == p.numeroRonda() && x.blancasId() == p.blancasId())
                .sorted(java.util.Comparator.comparingInt(Partida::juego).thenComparingLong(Partida::id))
                .toList();
    }

    private Ronda rondaAbierta(long torneoId, int numero) {
        Ronda r = ronda(torneoId, numero);
        if (r.cerrada()) {
            throw new ValidacionException(List.of("La ronda " + numero + " ya está cerrada."));
        }
        return r;
    }

    /** Los puntos del jugador (en la escala del torneo) en las rondas anteriores a esta. */
    private double puntosAntesDe(long torneoId, Torneo t, int numero, long jugadorId) {
        List<Partida> antes = rondas.listarPartidas(torneoId).stream()
                .filter(p -> p.numeroRonda() < numero && p.resultado() != null).toList();
        List<Long> ids = inscripciones.listar(torneoId).stream().map(Inscrito::jugadorId).toList();
        HistorialJugador h = HistorialJugador.calcular(ids, antes, t.puntuacion()).get(jugadorId);
        return h == null ? 0 : h.puntos();
    }

    /**
     * Lo más que puede valer un bye: ganar la ronda (en los dobles, las dos partidas). Un bye del árbitro
     * con «+ Agregar bye» puede valer más ({@link #darBye}).
     */
    private static double maximoBye(Torneo t) {
        return t.puntuacion().victoria() * t.sistema().partidasPorRonda();
    }

    private static void validarValorBye(Torneo t, double puntos) {
        if (puntos < 0 || puntos > maximoBye(t) + 1e-9) {
            throw new ValidacionException(List.of("Un bye puede valer entre 0 y " + numero(maximoBye(t))
                    + " (lo que da ganar la ronda en este torneo)."));
        }
    }

    private int siguienteMesa(long torneoId, int numero) {
        return rondas.listarPartidas(torneoId).stream().filter(p -> p.numeroRonda() == numero)
                .mapToInt(Partida::mesa).max().orElse(0) + 1;
    }

    private static boolean juega(Partida p, long id) {
        return p.blancasId() == id || (p.negrasId() != null && p.negrasId() == id);
    }

    private static String numero(double x) {
        return x == Math.floor(x) ? String.valueOf((long) x) : String.valueOf(x).replace('.', ',');
    }

    // ------------------------------------------------------------- retiros

    /**
     * Retira a un jugador de un torneo en curso. Sus partidas ya jugadas siguen contando; las que
     * tenga pendientes (rondas abiertas, o todas las que faltan en un round robin) se dan por
     * perdidas por incomparecencia, y en el suizo ya no se le empareja.
     *
     * @return cuántas partidas pendientes se le dieron por perdidas
     */
    public int retirar(long torneoId, long jugadorId) {
        torneoEnCurso(torneoId);
        Inscrito inscrito = inscrito(torneoId, jugadorId);
        if (inscrito.retirado()) {
            throw new ValidacionException(List.of(inscrito.jugador().nombreCompleto() + " ya está retirado."));
        }
        int perdidas = 0;
        for (Partida p : rondas.listarPartidas(torneoId)) {
            if (!p.pendiente() || p.esBye()) {
                continue;
            }
            if (p.blancasId() == jugadorId) {
                rondas.actualizarResultado(p.id(), Resultado.INCOMPARECENCIA_BLANCAS);
                perdidas++;
            } else if (p.negrasId() == jugadorId) {
                rondas.actualizarResultado(p.id(), Resultado.INCOMPARECENCIA_NEGRAS);
                perdidas++;
            }
        }
        inscripciones.marcarRetirado(torneoId, jugadorId, true);
        return perdidas;
    }

    /**
     * Deshace un retiro: en el suizo vuelve a ser emparejado desde la próxima ronda. Las partidas que
     * se le dieron por perdidas NO se cambian solas: si estaban en una ronda abierta, el árbitro las
     * puede corregir a mano.
     */
    public void reincorporar(long torneoId, long jugadorId) {
        torneoEnCurso(torneoId);
        if (!inscrito(torneoId, jugadorId).retirado()) {
            throw new ValidacionException(List.of("El jugador no está retirado."));
        }
        inscripciones.marcarRetirado(torneoId, jugadorId, false);
    }

    private Inscrito inscrito(long torneoId, long jugadorId) {
        return inscripciones.listar(torneoId).stream().filter(i -> i.jugadorId() == jugadorId).findFirst()
                .orElseThrow(() -> new ValidacionException(List.of("El jugador no está inscrito en este torneo.")));
    }
    private Torneo torneoEnCurso(long torneoId) {
        Torneo t = torneos.buscarPorId(torneoId)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
        if (t.estado() != EstadoTorneo.EN_CURSO) {
            throw new ValidacionException(List.of("El torneo no está en curso (estado: " + t.estado() + ")."));
        }
        return t;
    }

    private Ronda ronda(long torneoId, int numero) {
        return rondas.listarRondas(torneoId).stream().filter(r -> r.numero() == numero).findFirst()
                .orElseThrow(() -> new ValidacionException(List.of("No existe la ronda " + numero + ".")));
    }

    // ------------------------------------------------------------- consultas

    public List<Ronda> listarRondas(long torneoId) {
        return rondas.listarRondas(torneoId);
    }

    public List<Partida> listarPartidas(long torneoId) {
        return rondas.listarPartidas(torneoId);
    }
    
    /**
     * Tabla de posiciones con las rondas CERRADAS (la ronda en juego no cuenta hasta que se cierre, así
     * un bye o un resultado a medio registrar no mueve la tabla). Incluye a los retirados: sus partidas
     * jugadas siguen valiendo.
     */
    public List<FilaClasificacion> clasificacion(long torneoId) {
        Torneo t = torneos.buscarPorId(torneoId)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
        List<Long> ids = inscripciones.listar(torneoId).stream().map(Inscrito::jugadorId).toList();
        java.util.Set<Integer> cerradas = new java.util.HashSet<>();
        for (Ronda r : rondas.listarRondas(torneoId)) {
            if (r.cerrada()) {
                cerradas.add(r.numero());
            }
        }
        List<Partida> partidas = rondas.listarPartidas(torneoId).stream()
                .filter(p -> cerradas.contains(p.numeroRonda())).toList();
        return Clasificacion.calcular(ids, partidas, t.puntuacion(), t.desempates());
    }


}