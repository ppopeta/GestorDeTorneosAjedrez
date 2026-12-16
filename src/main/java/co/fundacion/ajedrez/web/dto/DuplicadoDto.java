package co.fundacion.ajedrez.web.dto;

/**
 * Un jugador ya registrado que se parece al del formulario.
 *
 * @param bloqueante true = no se puede guardar (mismo documento); false = solo advertencia
 */
public record DuplicadoDto(long id, String nombre, String motivo, boolean bloqueante) {
}