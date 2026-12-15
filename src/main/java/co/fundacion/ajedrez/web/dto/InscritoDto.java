package co.fundacion.ajedrez.web.dto;

/**
 * Un jugador inscrito en un torneo.
 *
 * @param numero número de salida (1 = el de más Elo); null si todavía no se ha numerado
 * @param elo    el Elo con que se inscribió, en la modalidad del torneo
 */
public record InscritoDto(long jugadorId, Integer numero, String nombre, String club, String categoria, Integer elo,
                          boolean presente, boolean retirado) {
}