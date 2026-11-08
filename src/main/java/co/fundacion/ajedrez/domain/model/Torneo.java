package co.fundacion.ajedrez.domain.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Un torneo.
 *
 * @param id         null mientras no se ha guardado
 * @param desempates en orden de aplicación
 */
public record Torneo(
        Long id,
        String nombre,
        String lugar,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        SistemaJuego sistema,
        Modalidad modalidad,
        String ritmo,
        int rondas,
        boolean valederoElo,
        Puntuacion puntuacion,
        List<Desempate> desempates,
        EstadoTorneo estado) {

    public Torneo {
        desempates = List.copyOf(desempates); // copia inmutable: nadie la cambia por fuera
    }

    /** Desempates sugeridos según el sistema de juego. */
    public static List<Desempate> desempatesPorDefecto(SistemaJuego sistema) {
        if (sistema.esRoundRobin()) {
            return List.of(Desempate.SONNEBORN_BERGER, Desempate.ENCUENTRO_DIRECTO, Desempate.VICTORIAS);
        }
        return List.of(Desempate.BUCHHOLZ_C1, Desempate.BUCHHOLZ,
                Desempate.SONNEBORN_BERGER, Desempate.PROGRESIVO);
    }

    public Torneo conId(Long nuevoId) {
        return new Torneo(nuevoId, nombre, lugar, fechaInicio, fechaFin, sistema, modalidad, ritmo,
                rondas, valederoElo, puntuacion, desempates, estado);
    }
}