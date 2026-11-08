package co.fundacion.ajedrez.domain.model;

/**
 * Una partida de una mesa de una ronda.
 *
 * @param juego     1 o 2: en los sistemas "doble" cada mesa tiene dos partidas (ida y vuelta)
 * @param negrasId  null si es un bye (las blancas descansan)
 * @param resultado null mientras no se haya registrado
 */
public record Partida(
        long id,
        long rondaId,
        int numeroRonda,
        int mesa,
        int juego,
        long blancasId,
        Long negrasId,
        Resultado resultado) {

    public boolean esBye() {
        return negrasId == null;
    }

    public boolean pendiente() {
        return resultado == null;
    }
}