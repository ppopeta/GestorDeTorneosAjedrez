package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * Respuesta de retirar a un jugador.
 *
 * @param partidasPerdidas partidas pendientes que se le dieron por perdidas por incomparecencia
 */
public record RetiroDto(int partidasPerdidas, List<InscritoDto> inscritos) {
}
