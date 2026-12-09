package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Rating;
import co.fundacion.ajedrez.repository.EloRepository.RegistroElo;
import co.fundacion.ajedrez.service.EloService;
import co.fundacion.ajedrez.service.JugadorService;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.JugadorDetalleDto;
import co.fundacion.ajedrez.web.dto.JugadorDetalleDto.HistorialDto;
import co.fundacion.ajedrez.web.dto.JugadorDetalleDto.RatingDto;
import co.fundacion.ajedrez.web.dto.JugadorResumenDto;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Lo que la interfaz web pide sobre jugadores. Igual que {@link TorneosApi}: sin HTTP, con tests. */
public class JugadoresApi {

    private final JugadorService jugadores;
    private final EloService elo;

    public JugadoresApi(JugadorService jugadores, EloService elo) {
        this.jugadores = jugadores;
        this.elo = elo;
    }

    /** GET /api/jugadores — los activos, por apellido. */
    public List<JugadorResumenDto> listar() {
        return jugadores.listarActivos().stream()
                .sorted(Comparator.comparing((JugadorConRatings j) -> j.jugador().apellidos())
                        .thenComparing(j -> j.jugador().nombres()))
                .map(JugadoresApi::resumen)
                .toList();
    }

    /** GET /api/jugadores/{id} */
    public JugadorDetalleDto detalle(long id) {
        JugadorConRatings jr = jugadores.buscar(id)
                .orElseThrow(() -> new ValidacionException(List.of("El jugador no existe.")));
        Jugador j = jr.jugador();

        List<RatingDto> ratings = Arrays.stream(Modalidad.values())
                .map(m -> rating(jr.rating(m)))
                .toList();
        List<HistorialDto> historial = elo.historial(id).stream()
                .map(JugadoresApi::historial)
                .toList();

        return new JugadorDetalleDto(j.id(), j.nombres(), j.apellidos(), j.nombreCompleto(), j.documento(),
                texto(j.fechaNacimiento()), j.edad(), j.sexo() == null ? null : j.sexo().name(), j.club(),
                j.fideId(), j.telefono(), j.activo(), j.categoria().toString(), ratings, historial);
    }

    private static JugadorResumenDto resumen(JugadorConRatings jr) {
        Jugador j = jr.jugador();
        return new JugadorResumenDto(j.id(), j.nombreCompleto(), j.documento(), j.club(), j.categoria().toString(),
                jr.elo(Modalidad.CLASICO), jr.elo(Modalidad.RAPIDO), jr.elo(Modalidad.BLITZ));
    }

    private static RatingDto rating(Rating r) {
        return new RatingDto(r.modalidad().name(), r.modalidad().toString(), r.elo(), r.partidasJugadas(),
                r.eloMaximo());
    }

    private static HistorialDto historial(RegistroElo r) {
        return new HistorialDto(r.torneoId(), r.torneo(), r.modalidad().name(), texto(r.fecha()), r.eloAntes(),
                r.eloDespues(), r.variacion(), r.partidas(), r.puntos());
    }

    private static String texto(LocalDate fecha) {
        return fecha == null ? null : fecha.toString();
    }
}