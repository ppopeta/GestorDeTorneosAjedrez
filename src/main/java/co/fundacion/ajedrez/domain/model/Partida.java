package co.fundacion.ajedrez.domain.model;

/**
 * Una partida de una mesa de una ronda.
 *
 * @param juego     1 o 2: en los sistemas "doble" cada mesa tiene dos partidas (ida y vuelta)
 * @param negrasId  null si es un bye (las blancas descansan)
 * @param resultado null mientras no se haya registrado
 * @param puntosBye solo en byes: lo que vale ese bye en puntos del torneo, si el árbitro lo cambió;
 *                  null = lo normal (el bye del torneo)
 * @param byeDelArbitro solo en byes: true si lo puso el árbitro (a su criterio, o puntos por rondas
 *                  perdidas al entrar tarde) y no el emparejador; esos no cuentan como "ya tuvo bye"
 */
public record Partida(
        long id,
        long rondaId,
        int numeroRonda,
        int mesa,
        int juego,
        long blancasId,
        Long negrasId,
        Resultado resultado,
        Double puntosBye,
        boolean byeDelArbitro) {

    /** Partida sin valor de bye propio (todas las que arma el emparejador). */
    public Partida(long id, long rondaId, int numeroRonda, int mesa, int juego, long blancasId, Long negrasId,
                   Resultado resultado) {
        this(id, rondaId, numeroRonda, mesa, juego, blancasId, negrasId, resultado, null, false);
    }

    public boolean esBye() {
        return negrasId == null;
    }

    /** Lo que vale esta partida si es un bye, en puntos del torneo cuya puntuación se pasa. */
    public double valorBye(Puntuacion delTorneo) {
        return puntosBye != null ? puntosBye : delTorneo.bye();
    }

    public boolean pendiente() {
        return resultado == null;
    }
}