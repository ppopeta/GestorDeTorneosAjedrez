package co.fundacion.ajedrez.web.dto;

/**
 * Lo que envía el formulario de jugador (crear o editar). Llega del navegador como JSON.
 *
 * @param fechaNacimiento     ISO (2015-03-02) o null
 * @param sexo                "M", "F" o null
 * @param clasico             Elo por modalidad; null = usar el Elo inicial de la fundación
 * @param confirmarDuplicados true si el usuario ya vio las advertencias de posible duplicado y quiere guardar
 */
public record JugadorFormDto(String nombres, String apellidos, String documento, String fechaNacimiento,
                             String sexo, String club, String fideId, String telefono, boolean activo,
                             Integer clasico, Integer rapido, Integer blitz, boolean confirmarDuplicados) {
}