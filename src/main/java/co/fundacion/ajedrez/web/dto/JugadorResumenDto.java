package co.fundacion.ajedrez.web.dto;

/**
 * Una fila de la lista de jugadores.
 *
 * @param categoria "Sub-12", "Libre" (también sin fecha de nacimiento)
 * @param nivel     nivel del club (A, B, C…) o null
 * @param clasico   Elo en cada modalidad; null = sin rating
 * @param activo    false = desactivado (solo sale si se piden también los inactivos)
 */
public record JugadorResumenDto(long id, String nombre, String documento, String club, String categoria,
                                String nivel,
                                Integer clasico, Integer rapido, Integer blitz, boolean activo) {
}