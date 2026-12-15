package co.fundacion.ajedrez.service;

import java.time.LocalDateTime;

/**
 * Una copia de seguridad de la base de datos.
 *
 * @param archivo nombre del archivo en la carpeta de copias ("2026-12-15 17.42.10 - Cierre de ronda 3.db")
 */
public record Respaldo(String archivo, LocalDateTime fecha, String motivo, long bytes) {
}
