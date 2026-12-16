package co.fundacion.ajedrez.domain.elo;

/**
 * Cómo cambia el Elo de un jugador al corregir un resultado de un torneo con el Elo ya aplicado.
 *
 * @param diferencia      lo que se suma (o resta) al Elo de hoy
 * @param partidasDeMas   +1 si la partida ahora cuenta para Elo y antes no (o −1 al revés)
 * @param cambioCorregido cómo queda el jugador en ese torneo (para su línea del historial)
 */
public record AjusteElo(long jugadorId, int diferencia, int partidasDeMas, CambioElo cambioCorregido) {
}
