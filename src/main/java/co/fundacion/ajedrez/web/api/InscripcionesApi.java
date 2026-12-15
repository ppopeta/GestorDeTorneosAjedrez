package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.domain.model.Inscrito;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.web.dto.InscritoDto;
import co.fundacion.ajedrez.web.dto.JugadorResumenDto;
import java.util.Comparator;
import java.util.List;

/**
 * La pestaña "Inscritos" de un torneo. Cada acción devuelve la lista actualizada: así la pantalla
 * siempre muestra lo que quedó guardado (con los números de salida que recalcula el servicio).
 */
public class InscripcionesApi {

    private final InscripcionService inscripciones;

    public InscripcionesApi(InscripcionService inscripciones) {
        this.inscripciones = inscripciones;
    }

    /** GET /api/torneos/{id}/inscritos — por número de salida. */
    public List<InscritoDto> listar(long torneoId) {
        return inscripciones.listar(torneoId).stream()
                .sorted(Comparator.comparing(Inscrito::numeroSalida, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(InscripcionesApi::inscrito)
                .toList();
    }

    /** GET /api/torneos/{id}/disponibles — jugadores activos que aún no están inscritos. */
    public List<JugadorResumenDto> disponibles(long torneoId) {
        return inscripciones.disponibles(torneoId).stream()
                .map(JugadoresApi::resumen)
                .toList();
    }

    /** POST /api/torneos/{id}/inscritos */
    public List<InscritoDto> inscribir(long torneoId, long jugadorId) {
        inscripciones.inscribir(torneoId, jugadorId);
        return listar(torneoId);
    }

    /** DELETE /api/torneos/{id}/inscritos/{jugadorId} */
    public List<InscritoDto> quitar(long torneoId, long jugadorId) {
        inscripciones.quitar(torneoId, jugadorId);
        return listar(torneoId);
    }

    /** PUT /api/torneos/{id}/inscritos/{jugadorId}/presente */
    public List<InscritoDto> marcarPresente(long torneoId, long jugadorId, boolean presente) {
        inscripciones.marcarPresente(torneoId, jugadorId, presente);
        return listar(torneoId);
    }

    /** PUT /api/torneos/{id}/inscritos/presentes — todos a la vez */
    public List<InscritoDto> marcarTodos(long torneoId, boolean presente) {
        inscripciones.marcarTodos(torneoId, presente);
        return listar(torneoId);
    }

    private static InscritoDto inscrito(Inscrito i) {
        Jugador j = i.jugador();
        return new InscritoDto(j.id(), i.numeroSalida(), j.nombreCompleto(), j.club(), j.categoria().toString(),
                i.eloAlInscribir(), i.presente(), i.retirado());
    }
}