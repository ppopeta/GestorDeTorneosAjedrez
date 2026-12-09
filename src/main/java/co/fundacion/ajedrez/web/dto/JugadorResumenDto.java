package co.fundacion.ajedrez.web.dto;

/**
 * Una fila de la lista de jugadores.
 *
 * @param categoria "Sub-12", "Mayores" o "—" si no hay fecha de nacimiento
 * @param clasico   Elo en cada modalidad; null = sin rating
 */
public record JugadorResumenDto(long id, String nombre, String documento, String club, String categoria,
                                Integer clasico, Integer rapido, Integer blitz) {
}