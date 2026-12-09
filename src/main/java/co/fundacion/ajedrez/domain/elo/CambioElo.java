package co.fundacion.ajedrez.domain.elo;

/**
 * Cómo cambia el Elo de un jugador en un torneo.
 *
 * @param eloAntes   Elo al inicio del torneo (el de la inscripción, actualizado al iniciar)
 * @param k          factor K usado (según {@code eloAntes})
 * @param partidas   partidas que cuentan para Elo (jugadas sobre el tablero)
 * @param puntos     puntos obtenidos en esas partidas (1 / ½ / 0)
 * @param esperado   puntos que "debía" sacar según la fórmula
 * @param eloDespues Elo nuevo, con el piso aplicado
 */
public record CambioElo(long jugadorId, int eloAntes, int k, int partidas, double puntos, double esperado,
                        int eloDespues) {

    /** +26, −13, 0... */
    public int variacion() {
        return eloDespues - eloAntes;
    }
}