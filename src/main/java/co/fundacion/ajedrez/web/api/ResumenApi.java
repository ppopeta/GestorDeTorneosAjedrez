package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Ronda;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.service.InscripcionService;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.service.RondaService;
import co.fundacion.ajedrez.service.TorneoService;
import co.fundacion.ajedrez.web.dto.ResumenDto;
import co.fundacion.ajedrez.web.dto.ResumenDto.EnCursoDto;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** GET /api/resumen: las tarjetas de cifras y el torneo en curso de la pantalla Torneos. */
public class ResumenApi {

    private final TorneoService torneos;
    private final InscripcionService inscripciones;
    private final RondaService rondas;
    private final JugadorService jugadores;

    public ResumenApi(TorneoService torneos, InscripcionService inscripciones, RondaService rondas,
                      JugadorService jugadores) {
        this.torneos = torneos;
        this.inscripciones = inscripciones;
        this.rondas = rondas;
        this.jugadores = jugadores;
    }

    /** @param hoy se recibe (en vez de usar LocalDate.now() aquí) para poder probarlo con cualquier fecha */
    public ResumenDto resumen(LocalDate hoy) {
        List<Torneo> todos = torneos.listar();
        int torneosDelAnio = (int) todos.stream().filter(t -> t.fechaInicio().getYear() == hoy.getYear()).count();

        // Cada partida valedera suma 1 a cada uno de los dos jugadores: por eso se divide entre 2
        int sumaPartidas = jugadores.listarTodos().stream()
                .mapToInt(ResumenApi::partidasDe)
                .sum();

        EnCursoDto enCurso = todos.stream()
                .filter(t -> t.estado() == EstadoTorneo.EN_CURSO)
                .max(Comparator.comparing(Torneo::fechaInicio))
                .map(this::enCurso)
                .orElse(null);

        return new ResumenDto(hoy.getYear(), jugadores.listarActivos().size(), torneosDelAnio, sumaPartidas / 2,
                enCurso);
    }

    private static int partidasDe(JugadorConRatings j) {
        return Arrays.stream(Modalidad.values()).mapToInt(m -> j.rating(m).partidasJugadas()).sum();
    }

    private EnCursoDto enCurso(Torneo t) {
        // En round robin todas las rondas se generan al iniciar: la actual es la primera sin cerrar.
        // En suizo se generan de una en una: la primera sin cerrar es la última emparejada.
        // Si todas están cerradas (suizo esperando la siguiente), se muestra la última.
        List<Ronda> lista = rondas.listarRondas(t.id());
        int rondaActual = lista.stream().filter(r -> !r.cerrada()).mapToInt(Ronda::numero).min()
                .orElse(lista.stream().mapToInt(Ronda::numero).max().orElse(0));
        List<Partida> deLaRonda = rondas.listarPartidas(t.id()).stream()
                .filter(p -> p.numeroRonda() == rondaActual && !p.esBye())
                .toList();
        int resultados = (int) deLaRonda.stream().filter(p -> !p.pendiente()).count();

        return new EnCursoDto(t.id(), t.nombre(), t.lugar(), t.sistema().toString(), t.modalidad().toString(),
                t.ritmo(), inscripciones.listar(t.id()).size(), t.rondas(), rondaActual, resultados,
                deLaRonda.size());
    }
}