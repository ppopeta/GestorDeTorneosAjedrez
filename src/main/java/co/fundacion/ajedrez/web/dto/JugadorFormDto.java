package co.fundacion.ajedrez.web.dto;

/**
 * Lo que envía el formulario de jugador (crear o editar). Llega del navegador como JSON.
 *
 * @param fechaNacimiento     ISO (2015-03-02) o null
 * @param sexo                "M", "F" o null
 * @param clasico             Elo por modalidad; null = usar el Elo inicial del club
 * @param confirmarDuplicados true si el usuario ya vio las advertencias de posible duplicado y quiere guardar
 * @param nivel               nivel del club (A, B, C…) o null
 */
public record JugadorFormDto(String nombres, String apellidos, String documento, String fechaNacimiento,
                             String sexo, String club, String fideId, String telefono, boolean activo,
                             Integer clasico, Integer rapido, Integer blitz, boolean confirmarDuplicados,
                             String nivel) {

    /** Sin nivel. */
    public JugadorFormDto(String nombres, String apellidos, String documento, String fechaNacimiento, String sexo,
                          String club, String fideId, String telefono, boolean activo, Integer clasico,
                          Integer rapido, Integer blitz, boolean confirmarDuplicados) {
        this(nombres, apellidos, documento, fechaNacimiento, sexo, club, fideId, telefono, activo, clasico, rapido,
                blitz, confirmarDuplicados, null);
    }
}