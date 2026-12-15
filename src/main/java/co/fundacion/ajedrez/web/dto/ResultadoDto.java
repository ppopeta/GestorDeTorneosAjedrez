package co.fundacion.ajedrez.web.dto;

/** Cuerpo de PUT .../partidas/{id}/resultado. @param resultado código del enum, o null para borrarlo */
public record ResultadoDto(String resultado) {
}
