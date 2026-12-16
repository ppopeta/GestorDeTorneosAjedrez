package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.domain.elo.CambioElo;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.service.EloService;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.Respaldador;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.CierreEloDto;
import co.fundacion.ajedrez.web.dto.CierreEloDto.CambioDto;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** La pestaña "Cierre y Elo": vista previa de los cambios y aplicarlos. */
public class EloApi {

    private final TorneoService torneos;
    private final InscripcionService inscripciones;
    private final RondaService rondas;
    private final EloService elo;
    private final Respaldador respaldos;

    /** Sin copias de seguridad (lo usan los tests). */
    public EloApi(TorneoService torneos, InscripcionService inscripciones, RondaService rondas, EloService elo) {
        this(torneos, inscripciones, rondas, elo, Respaldador.NINGUNO);
    }

    /** @param respaldos se le pide una copia justo antes de aplicar el Elo */
    public EloApi(TorneoService torneos, InscripcionService inscripciones, RondaService rondas, EloService elo,
                  Respaldador respaldos) {
        this.torneos = torneos;
        this.inscripciones = inscripciones;
        this.rondas = rondas;
        this.elo = elo;
        this.respaldos = respaldos;
    }

    /** GET /api/torneos/{id}/elo — los cambios calculados con los resultados que hay hasta ahora */
    public CierreEloDto cierre(long torneoId) {
        Torneo t = torneos.buscar(torneoId)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo no existe.")));
        if (t.estado() == EstadoTorneo.BORRADOR) {
            return new CierreEloDto(t.estado().name(), t.valederoElo(), true, false, 0, List.of());
        }
        Map<Long, Inscrito> porId = inscripciones.listar(torneoId).stream()
                .collect(Collectors.toMap(Inscrito::jugadorId, Function.identity()));
        List<CambioDto> cambios = elo.vistaPrevia(torneoId).stream()
                .map(c -> cambio(c, porId.get(c.jugadorId())))
                .sorted(Comparator.comparingInt(CambioDto::variacion).reversed()
                        .thenComparing(CambioDto::nombre))
                .toList();
        int valederas = (int) rondas.listarPartidas(torneoId).stream()
                .filter(p -> !p.esBye() && p.resultado() != null && p.resultado().cuentaParaElo())
                .count();
        boolean puedeAplicar = t.estado() == EstadoTorneo.FINALIZADO && t.valederoElo();
        return new CierreEloDto(t.estado().name(), t.valederoElo(), t.estado() == EstadoTorneo.EN_CURSO,
                puedeAplicar, valederas, cambios);
    }

    /** POST /api/torneos/{id}/elo/aplicar — una sola vez; el torneo pasa a ELO_APLICADO */
    public CierreEloDto aplicar(long torneoId) {
        torneos.buscar(torneoId).ifPresent(t -> respaldos.respaldar("Antes de aplicar Elo · " + t.nombre()));
        elo.aplicar(torneoId);
        return cierre(torneoId);
    }

    private static CambioDto cambio(CambioElo c, Inscrito i) {
        return new CambioDto(c.jugadorId(), i == null ? null : i.numeroSalida(),
                i == null ? "?" : i.jugador().nombreCompleto(), c.eloAntes(), c.k(), c.partidas(), c.puntos(),
                c.esperado(), c.eloDespues(), c.variacion());
    }
}
