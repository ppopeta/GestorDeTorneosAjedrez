package co.fundacion.ajedrez.web.dto;

/**
 * Lo que muestra la lista de torneos y la cabecera de la página de un torneo.
 *
 * @param fechaInicio  ISO (2026-11-14); fechaFin puede ser null
 * @param estadoCodigo BORRADOR, EN_CURSO, FINALIZADO, ELO_APLICADO: la interfaz elige el color con él
 * @param estado       el mismo estado, escrito para mostrar ("En curso")
 */
public record TorneoResumenDto(long id, String nombre, String fechaInicio, String fechaFin, String sistema,
                               String modalidad, int rondas, int jugadores, String estadoCodigo, String estado,
                               String lugar, String ritmo, boolean valederoElo) {
}