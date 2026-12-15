package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Resultado;
import co.fundacion.ajedrez.domain.model.Ronda;
import co.fundacion.ajedrez.domain.model.SistemaJuego;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.domain.pairing.HistorialJugador;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.Respaldador;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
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
    private final Respaldador respaldos;

    /** Sin copias de seguridad (lo usan los tests). */
    public RondasApi(TorneoService torneos, RondaService rondas, InscripcionService inscripciones) {
        this(torneos, rondas, inscripciones, Respaldador.NINGUNO);
    }

    /** @param respaldos se le pide una copia cada vez que se cierra una ronda */
    public RondasApi(TorneoService torneos, RondaService rondas, InscripcionService inscripciones,
                     Respaldador respaldos) {
        this.torneos = torneos;
        this.rondas = rondas;
        this.inscripciones = inscripciones;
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
        return new RondasDto(t.estado().name(), t.sistema().esRoundRobin(), doble, t.rondas(),
                rondas.faltaEmparejar(torneoId), lista);
    }

    /** POST /api/torneos/{id}/iniciar */
    public RondasDto iniciar(long torneoId, boolean sortear) {
        rondas.iniciar(torneoId, sortear);
        return rondas(torneoId);
    }

    /** PUT /api/torneos/{id}/partidas/{partidaId}/resultado — codigo null borra el resultado */
    public RondasDto registrarResultado(long torneoId, long partidaId, String codigo) {
        Resultado resultado;
        try {
            resultado = codigo == null || codigo.isBlank() ? null : Resultado.valueOf(codigo);
        } catch (IllegalArgumentException e) {
            throw new ValidacionException(List.of("Resultado desconocido: " + codigo));
        }
        rondas.registrarResultado(torneoId, partidaId, resultado);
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
                        p.resultado() == null ? null : p.resultado().toString()))
                .toList();
        int conRival = (int) deLaRonda.stream().filter(p -> !p.esBye()).count();
        int pendientes = (int) deLaRonda.stream().filter(p -> !p.esBye() && p.pendiente()).count();
        boolean editable = !r.cerrada() && rondas.sePuedeEditar(t.id(), r.numero());
        return new RondaDto(r.numero(), r.cerrada(), editable, pendientes, conRival, partidas);
    }

    private static JugadorMesaDto jugador(long id, Map<Long, Inscrito> porId, Map<Long, HistorialJugador> historial) {
        Inscrito i = porId.get(id);
        HistorialJugador h = historial.get(id);
        return new JugadorMesaDto(id, i == null ? null : i.numeroSalida(),
                i == null ? "?" : i.jugador().nombreCompleto(), i == null ? null : i.eloAlInscribir(),
                h == null ? 0 : h.puntos(), i != null && i.retirado());
    }

    private Torneo torneo(long id) {
        return torneos.buscar(id).orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
    }
}
