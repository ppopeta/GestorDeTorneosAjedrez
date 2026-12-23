package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.model.Desempate;
import co.fundacion.ajedrez.domain.model.EstadoTorneo;
import co.fundacion.ajedrez.domain.model.Torneo;
import co.fundacion.ajedrez.repository.TorneoRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Casos de uso de torneos: crear, editar, eliminar (en borrador) y consultar, con sus reglas. */
public class TorneoService {

    public static final int MAX_RONDAS_SUIZO = 15;
    private static final String PATRON_RITMO = "\\d{1,3}(\\+\\d{1,3})?"; // "90", "15+10", "3+2"

    private final TorneoRepository repo;

    public TorneoService(TorneoRepository repo) {
        this.repo = repo;
    }

    public List<Torneo> listar() {
        return repo.listar();
    }

    public Optional<Torneo> buscar(long id) {
        return repo.buscarPorId(id);
    }

    /**
     * Crea un torneo nuevo. Siempre empieza en BORRADOR.
     * En round robin las rondas se guardan en 0: se calculan al iniciar, cuando se sabe cuántos jugadores hay.
     */
    public Torneo crear(Torneo t) {
        Torneo limpio = normalizar(t, EstadoTorneo.BORRADOR);
        validar(limpio);
        return repo.insertar(limpio);
    }

    /**
     * Elimina un torneo que todavía está en borrador (con sus inscripciones; los jugadores no se tocan).
     * Uno ya iniciado no se puede eliminar: tiene partidas y puede tener Elo aplicado.
     */
    public void eliminar(long id) {
        Torneo t = repo.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException(List.of("El torneo ya no existe.")));
        if (t.estado() != EstadoTorneo.BORRADOR) {
            throw new ValidacionException(List.of("Solo se pueden eliminar torneos en borrador: «"
                    + t.nombre() + "» ya se inició."));
        }
        repo.eliminar(id);
    }

    /**
     * Edita un torneo. En BORRADOR se puede cambiar todo; después de iniciado solo
     * nombre, lugar, fechas y ritmo (cambiar el sistema o la puntuación a mitad de torneo lo dañaría).
     */
    public Torneo actualizar(Torneo t) {
        Objects.requireNonNull(t.id(), "El torneo no tiene id");
        Torneo actual = repo.buscarPorId(t.id())
                .orElseThrow(() -> new ValidacionException(List.of("El torneo ya no existe.")));
        Torneo limpio = normalizar(t, actual.estado());
        validar(limpio);

        if (!actual.estado().editable()) {
            List<String> errores = new ArrayList<>();
            if (limpio.sistema() != actual.sistema()) {
                errores.add("No se puede cambiar el sistema de juego de un torneo iniciado.");
            }
            if (limpio.modalidad() != actual.modalidad()) {
                errores.add("No se puede cambiar la modalidad de un torneo iniciado.");
            }
            if (!limpio.puntuacion().equals(actual.puntuacion())) {
                errores.add("No se puede cambiar la puntuación de un torneo iniciado.");
            }
            if (limpio.valederoElo() != actual.valederoElo()) {
                errores.add("No se puede cambiar si es valedero para Elo después de iniciado.");
            }
            if (!errores.isEmpty()) {
                throw new ValidacionException(errores);
            }
        }
        repo.actualizar(limpio);
        return limpio;
    }

    /** Quita espacios sobrantes y aplica las reglas fijas (estado, rondas en round robin). */
    private static Torneo normalizar(Torneo t, EstadoTorneo estado) {
        int rondas = t.sistema() != null && t.sistema().esRoundRobin() && estado.editable() ? 0 : t.rondas();
        return new Torneo(t.id(), recortar(t.nombre()), recortar(t.lugar()), t.fechaInicio(), t.fechaFin(),
                t.sistema(), t.modalidad(), recortar(t.ritmo()), rondas, t.valederoElo(), t.puntuacion(),
                t.desempates(), estado);
    }

    static void validar(Torneo t) {
        List<String> errores = new ArrayList<>();
        if (t.nombre() == null || t.nombre().isEmpty()) {
            errores.add("El nombre del torneo es obligatorio.");
        } else if (t.nombre().length() > 100) {
            errores.add("El nombre no puede tener más de 100 caracteres.");
        }
        if (t.fechaInicio() == null) {
            errores.add("La fecha de inicio es obligatoria.");
        } else if (t.fechaFin() != null && t.fechaFin().isBefore(t.fechaInicio())) {
            errores.add("La fecha de fin no puede ser anterior a la de inicio.");
        }
        if (t.sistema() == null) {
            errores.add("Elige el sistema de juego.");
        } else if (!t.sistema().esRoundRobin() && (t.rondas() < 1 || t.rondas() > MAX_RONDAS_SUIZO)) {
            errores.add("Un torneo suizo debe tener entre 1 y " + MAX_RONDAS_SUIZO + " rondas.");
        }
        if (t.modalidad() == null) {
            errores.add("Elige la modalidad (clásico, rápido o blitz).");
        }
        if (t.ritmo() != null && !t.ritmo().isEmpty() && !t.ritmo().matches(PATRON_RITMO)) {
            errores.add("El ritmo debe escribirse como minutos o minutos+segundos, por ejemplo 15+10.");
        }
        if (t.puntuacion() == null) {
            errores.add("Elige la puntuación.");
        }
        if (t.desempates().isEmpty()) {
            errores.add("Elige al menos un desempate.");
        } else if (new HashSet<Desempate>(t.desempates()).size() != t.desempates().size()) {
            errores.add("Hay desempates repetidos.");
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
    }

    private static String recortar(String s) {
        return s == null ? null : s.trim();
    }
}