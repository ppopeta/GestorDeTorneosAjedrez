package co.fundacion.ajedrez.web.dto;

/**
 * Los datos de un torneo para el formulario de edición.
 *
 * @param editable false si ya empezó: entonces no se pueden cambiar sistema, modalidad, puntuación ni valedero
 */
public record TorneoDatosDto(long id, String estadoCodigo, boolean editable, TorneoFormDto datos) {
}