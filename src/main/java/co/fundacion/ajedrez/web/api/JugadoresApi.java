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
import co.fundacion.ajedrez.domain.model.Sexo;
import co.fundacion.ajedrez.web.dto.DuplicadoDto;
import co.fundacion.ajedrez.web.dto.JugadorFormDto;
import java.time.format.DateTimeParseException;
import java.util.EnumMap;
import java.util.Map;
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
        return listar(false);
    }

    /** GET /api/jugadores?inactivos=true — también los desactivados (para poder reactivarlos) */
    public List<JugadorResumenDto> listar(boolean conInactivos) {
        return (conInactivos ? jugadores.listarTodos() : jugadores.listarActivos()).stream()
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
                j.fideId(), j.telefono(), j.activo(), j.categoria().toString(), j.nivel(), ratings, historial,
                jugadores.sePuedeEliminar(id));
    }

    /** GET /api/jugadores/clubes — los clubes ya escritos, para autocompletar el formulario */
    public List<String> clubes() {
        return jugadores.clubes();
    }

    /** PUT /api/jugadores/{id}/activo — reactivar (o desactivar) desde la ficha */
    public JugadorDetalleDto cambiarActivo(long id, boolean activo) {
        jugadores.cambiarActivo(id, activo);
        return detalle(id);
    }

    /** DELETE /api/jugadores/{id} — solo si nunca ha estado en un torneo */
    public void eliminar(long id) {
        jugadores.eliminar(id);
    }

    /**
     * POST /api/jugadores/duplicados — el formulario pregunta antes de guardar.
     *
     * @param id el jugador que se está editando (para no compararlo consigo mismo); null si es nuevo
     */
    public List<DuplicadoDto> duplicados(Long id, JugadorFormDto form) {
        return jugadores.buscarDuplicados(jugador(id, form)).stream()
                .map(d -> new DuplicadoDto(d.existente().id(), d.existente().nombreCompleto(), d.motivo(),
                        d.bloqueante()))
                .toList();
    }

    /** POST /api/jugadores — devuelve la ficha del jugador creado. */
    public JugadorDetalleDto crear(JugadorFormDto form) {
        Jugador creado = jugadores.crear(jugador(null, form), elos(form), form.confirmarDuplicados());
        return detalle(creado.id());
    }

    /** PUT /api/jugadores/{id} — devuelve la ficha actualizada. */
    public JugadorDetalleDto actualizar(long id, JugadorFormDto form) {
        jugadores.actualizar(jugador(id, form), elos(form), form.confirmarDuplicados());
        return detalle(id);
    }

    /** Formulario → modelo. Los textos vacíos se guardan como null. */
    private static Jugador jugador(Long id, JugadorFormDto f) {
        return new Jugador(id, f.nombres(), f.apellidos(), vacioANull(f.documento()), fecha(f.fechaNacimiento()),
                sexo(f.sexo()), vacioANull(f.club()), vacioANull(f.fideId()), vacioANull(f.telefono()), f.activo(),
                vacioANull(f.nivel()));
    }

    private static Map<Modalidad, Integer> elos(JugadorFormDto f) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        elos.put(Modalidad.CLASICO, f.clasico());
        elos.put(Modalidad.RAPIDO, f.rapido());
        elos.put(Modalidad.BLITZ, f.blitz());
        return elos;
    }

    private static LocalDate fecha(String texto) {
        if (vacioANull(texto) == null) {
            return null;
        }
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new ValidacionException(List.of("La fecha de nacimiento no es válida."));
        }
    }

    private static Sexo sexo(String texto) {
        if (vacioANull(texto) == null) {
            return null;
        }
        try {
            return Sexo.valueOf(texto.trim());
        } catch (IllegalArgumentException e) {
            throw new ValidacionException(List.of("El sexo debe ser M o F."));
        }
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
    /** También lo usa {@link InscripcionesApi} para la lista de disponibles. */
    static JugadorResumenDto resumen(JugadorConRatings jr) {
        Jugador j = jr.jugador();
        return new JugadorResumenDto(j.id(), j.nombreCompleto(), j.documento(), j.club(), j.categoria().toString(), j.nivel(),
                jr.elo(Modalidad.CLASICO), jr.elo(Modalidad.RAPIDO), jr.elo(Modalidad.BLITZ), j.activo());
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