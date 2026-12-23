package co.fundacion.ajedrez.web.dto;

/**
 * Un bye que pone o cambia el árbitro, o los puntos de quien entra tarde a un torneo en curso.
 *
 * @param jugadorId a quién (no se usa al cambiar el valor de un bye que ya existe)
 * @param puntos    lo que vale, en puntos del torneo
 */
public record ByeDto(Long jugadorId, double puntos) {
}
