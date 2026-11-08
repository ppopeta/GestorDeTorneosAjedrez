package co.fundacion.ajedrez.domain.model;

/**
 * Una partida (una mesa de una ronda).
 *
 * @param negrasId  null si es un bye (las blancas descansan)
 * @param resultado null mientras no se haya registrado
 */
public record Partida(
        long id,
        long rondaId,
        int numeroRonda,
        int mesa,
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