package co.fundacion.ajedrez.web.dto;

/** Lo mínimo de un torneo para mostrarlo en una lista. */
public record TorneoResumenDto(long id, String nombre, String sistema, String estado) {
}