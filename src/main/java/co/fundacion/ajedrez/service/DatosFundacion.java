package co.fundacion.ajedrez.service;

/**
 * Datos de la fundación que salen en el menú y en los reportes.
 *
 * @param logo imagen como "data URL" (data:image/png;base64,...) o null si no hay logo
 */
public record DatosFundacion(String nombre, String ciudad, String logo) {
}
