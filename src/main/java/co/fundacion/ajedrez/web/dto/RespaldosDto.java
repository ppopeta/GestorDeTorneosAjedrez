package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * La tarjeta "Copias de seguridad" de Configuración.
 *
 * @param carpeta dónde están las copias en el computador
 */
public record RespaldosDto(String carpeta, List<RespaldoDto> copias) {

    /** @param fecha ISO (2026-12-15T17:42:10) */
    public record RespaldoDto(String archivo, String fecha, String motivo, long bytes) {
    }

    /** Cuerpo de POST /api/respaldos/restaurar */
    public record RestaurarDto(String archivo) {
    }
}
