package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Ronda;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.domain.pairing.HistorialJugador;
import co.fundacion.ajedrez.service.EloService;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.Respaldador;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.InscritoDto;
import co.fundacion.ajedrez.web.dto.RetiroDto;
import co.fundacion.ajedrez.web.dto.RondasDto;
import co.fundacion.ajedrez.web.dto.RondasDto.JugadorMesaDto;
import co.fundacion.ajedrez.web.dto.RondasDto.PartidaDto;
import co.fundacion.ajedrez.web.dto.RondasDto.RondaDto;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La pestaña "Rondas" de un torneo: iniciar, ver las mesas, registrar resultados, cerrar rondas,
 * emparejar la siguiente (suizo), el editor manual y los retiros.
 */
public class RondasApi {

    private final TorneoService torneos;
    private final RondaService rondas;
    private final InscripcionService inscripciones;
    /** Para corregir resultados de torneos con el Elo ya aplicado; null en los tests que no lo usan */
    private final EloService elo;
    private final Respaldador respaldos;

    /** Sin Elo ni copias de seguridad (lo usan los tests). */
    public RondasApi(TorneoService torneos, RondaService rondas, InscripcionService inscripciones) {
        this(torneos, rondas, inscripciones, null, Respaldador.NINGUNO);
    }

    /** @param respaldos se le pide una copia al cerrar una ronda y antes de corregir un resultado */
    public RondasApi(TorneoService torneos, RondaService rondas, InscripcionService inscripciones,
                     EloService elo, Respaldador respaldos) {
        this.torneos = torneos;
        this.rondas = rondas;
        this.inscripciones = inscripciones;
        this.elo = elo;
        this.respaldos = respaldos;
    }

    /** GET /api/torneos/{id}/rondas */
    public RondasDto rondas(long torneoId) {
        Torneo t = torneo(torneoId);
        List<Inscrito> inscritos = inscripciones.listar(torneoId);
        Map<Long, Inscrito> porId = inscritos.stream()
                .collect(Collectors.toMap(Inscrito::jugadorId, Function.identity()));
        List<Long> ids = inscritos.stream().map(Inscrito::jugadorId).toList();
        List<Partida> todas = rondas.listarPartidas(torneoId);

        List<RondaDto> lista = rondas.listarRondas(torneoId).stream()
                .sorted(Comparator.comparingInt(Ronda::numero))
                .map(r -> ronda(t, r, todas, ids, porId))
                .toList();
        boolean doble = t.sistema() == SistemaJuego.DOBLE_SUIZO || t.sistema() == SistemaJuego.DOBLE_ROUND_ROBIN;
        double victoria = t.puntuacion().victoria();
        return new RondasDto(t.estado().name(), t.sistema().esRoundRobin(), doble, t.rondas(),
                rondas.faltaEmparejar(torneoId), victoria, victoria * t.sistema().partidasPorRonda(), lista);
    }

    /** POST /api/torneos/{id}/iniciar */
    public RondasDto iniciar(long torneoId, boolean sortear) {
        rondas.iniciar(torneoId, sortear);
        return rondas(torneoId);
    }

    /** PUT /api/torneos/{id}/partidas/{partidaId}/resultado — codigo null borra el resultado */
    public RondasDto registrarResultado(long torneoId, long partidaId, String codigo) {
        rondas.registrarResultado(torneoId, partidaId, resultado(codigo));
        return rondas(torneoId);
    }

    /**
     * POST /api/torneos/{id}/partidas/{partidaId}/corregir — cambia el resultado de una partida de una
     * ronda YA CERRADA (se anotó mal). La clasificación se recalcula sola; los emparejamientos que ya
     * se hicieron no cambian. Si el Elo del torneo ya se aplicó, se ajusta solo la diferencia en el
     * Elo de los dos jugadores.
     */
    public RondasDto corregir(long torneoId, long partidaId, String codigo) {
        Resultado resultado = resultado(codigo);
        rondas.validarCorreccion(torneoId, partidaId, resultado); // antes de la copia: si no se puede, no se copia
        Torneo t = torneo(torneoId);
        respaldos.respaldar("Antes de corregir un resultado · " + t.nombre());
        if (t.estado() == EstadoTorneo.ELO_APLICADO) {
            if (elo == null) {
                throw new IllegalStateException("RondasApi sin EloService no puede corregir con el Elo aplicado");
            }
            elo.corregirResultado(torneoId, rondas.validarCorreccion(torneoId, partidaId, resultado), resultado);
        } else {
            rondas.corregirResultado(torneoId, partidaId, resultado);
        }
        return rondas(torneoId);
    }

    /** POST /api/torneos/{id}/rondas/{numero}/cerrar — si era la última, el torneo queda FINALIZADO */
    public RondasDto cerrar(long torneoId, int numero) {
        rondas.cerrarRonda(torneoId, numero);
        respaldos.respaldar("Cierre de ronda " + numero + " · " + torneo(torneoId).nombre());
        return rondas(torneoId);
    }

    /** POST /api/torneos/{id}/rondas/emparejar — suizo: la ronda siguiente */
    public RondasDto emparejarSiguiente(long torneoId) {
        rondas.emparejarSiguiente(torneoId);
        return rondas(torneoId);
    }

    /** POST /api/torneos/{id}/rondas/{numero}/revisar-intercambio — avisos, sin cambiar nada */
    public List<String> revisarIntercambio(long torneoId, int numero, long a, long b) {
        return rondas.revisarIntercambio(torneoId, numero, a, b);
    }

    /** POST /api/torneos/{id}/rondas/{numero}/intercambiar */
    public RondasDto intercambiar(long torneoId, int numero, long a, long b) {
        rondas.intercambiar(torneoId, numero, a, b);
        return rondas(torneoId);
    }

    /** POST /api/torneos/{id}/inscritos/tarde — mete a alguien en un suizo ya iniciado */
    public List<InscritoDto> entrarTarde(long torneoId, long jugadorId, double puntos) {
        rondas.entrarTarde(torneoId, jugadorId, puntos);
        return new InscripcionesApi(inscripciones).listar(torneoId);
    }

    /** POST /api/torneos/{id}/rondas/{numero}/bye — bye a criterio del árbitro en la ronda abierta */
    public RondasDto darBye(long torneoId, int numero, long jugadorId, double puntos) {
        rondas.darBye(torneoId, numero, jugadorId, puntos);
        return rondas(torneoId);
    }

    /** PUT /api/torneos/{id}/partidas/{partidaId}/bye — cambia lo que vale un bye de la ronda abierta */
    public RondasDto cambiarBye(long torneoId, long partidaId, double puntos) {
        rondas.cambiarBye(torneoId, partidaId, puntos);
        return rondas(torneoId);
    }

    /** DELETE /api/torneos/{id}/partidas/{partidaId}/bye */
    public RondasDto quitarBye(long torneoId, long partidaId) {
        rondas.quitarBye(torneoId, partidaId);
        return rondas(torneoId);
    }

    /** POST /api/torneos/{id}/inscritos/{jugadorId}/retirar */
    public RetiroDto retirar(long torneoId, long jugadorId) {
        int perdidas = rondas.retirar(torneoId, jugadorId);
        return new RetiroDto(perdidas, new InscripcionesApi(inscripciones).listar(torneoId));
    }

    /** POST /api/torneos/{id}/inscritos/{jugadorId}/reincorporar */
    public RetiroDto reincorporar(long torneoId, long jugadorId) {
        rondas.reincorporar(torneoId, jugadorId);
        return new RetiroDto(0, new InscripcionesApi(inscripciones).listar(torneoId));
    }

    private RondaDto ronda(Torneo t, Ronda r, List<Partida> todas, List<Long> ids, Map<Long, Inscrito> porId) {
        // Puntos de cada jugador al empezar esta ronda: con las partidas de las rondas anteriores
        List<Partida> anteriores = todas.stream().filter(p -> p.numeroRonda() < r.numero()).toList();
        Map<Long, HistorialJugador> historial = HistorialJugador.calcular(ids, anteriores, t.puntuacion());

        List<Partida> deLaRonda = todas.stream()
                .filter(p -> p.numeroRonda() == r.numero())
                .sorted(Comparator.comparingInt(Partida::mesa).thenComparingInt(Partida::juego))
                .toList();
        List<PartidaDto> partidas = deLaRonda.stream()
                .map(p -> new PartidaDto(p.id(), p.mesa(), p.juego(),
                        jugador(p.blancasId(), porId, historial),
                        p.negrasId() == null ? null : jugador(p.negrasId(), porId, historial),
                        p.resultado() == null ? null : p.resultado().name(),
                        p.resultado() == null ? null : p.resultado().toString(),
                        p.esBye() ? p.valorBye(t.puntuacion()) : null,
                        p.esBye() && p.byeDelArbitro()))
                .toList();
        int conRival = (int) deLaRonda.stream().filter(p -> !p.esBye()).count();
        int pendientes = (int) deLaRonda.stream().filter(p -> !p.esBye() && p.pendiente()).count();
        boolean editable = !r.cerrada() && rondas.sePuedeEditar(t.id(), r.numero());
        List<JugadorMesaDto> sinPartida = new java.util.ArrayList<>();
        if (!r.cerrada() && !t.sistema().esRoundRobin()) {
            for (Inscrito i : porId.values()) {
                long id = i.jugadorId();
                boolean juega = deLaRonda.stream()
                        .anyMatch(p -> p.blancasId() == id || (p.negrasId() != null && p.negrasId() == id));
                if (!juega && !i.retirado()) {
                    sinPartida.add(jugador(id, porId, historial));
                }
            }
            sinPartida.sort(Comparator.comparing(JugadorMesaDto::numero, Comparator.nullsLast(Comparator.naturalOrder())));
        }
        return new RondaDto(r.numero(), r.cerrada(), editable, pendientes, conRival, partidas, sinPartida);
    }

    private static JugadorMesaDto jugador(long id, Map<Long, Inscrito> porId, Map<Long, HistorialJugador> historial) {
        Inscrito i = porId.get(id);
        HistorialJugador h = historial.get(id);
        return new JugadorMesaDto(id, i == null ? null : i.numeroSalida(),
                i == null ? "?" : i.jugador().nombreCompleto(), i == null ? null : i.eloAlInscribir(),
                h == null ? 0 : h.puntos(), i != null && i.retirado());
    }

    /** "GANAN_BLANCAS" → Resultado; null o vacío → null (borrar el resultado) */
    private static Resultado resultado(String codigo) {
        try {
            return codigo == null || codigo.isBlank() ? null : Resultado.valueOf(codigo);
        } catch (IllegalArgumentException e) {
            throw new ValidacionException(List.of("Resultado desconocido: " + codigo));
        }
    }

    private Torneo torneo(long id) {
        return torneos.buscar(id).orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
    }
}
