package co.fundacion.ajedrez.domain.model;

/**
 * Un jugador inscrito en un torneo.
 *
 * @param numeroSalida  número de orden en el torneo (1 = el de mayor Elo); null hasta numerar
 * @param eloAlInscribir Elo del jugador en la modalidad del torneo cuando se inscribió
 * @param presente      true si llegó el día del torneo (check-in)
 * @param retirado      true si abandonó el torneo
 */
public record Inscrito(
        long torneoId,
        Jugador jugador,
        Integer numeroSalida,
        Integer eloAlInscribir,
        boolean presente,
        boolean retirado) {

    public long jugadorId() {
        return jugador.id();
    }
}