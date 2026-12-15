package co.fundacion.ajedrez.web.dto;

/** Cuerpo de POST /api/torneos/{id}/iniciar. @param sortear true = números de salida por sorteo */
public record IniciarDto(boolean sortear) {
}
