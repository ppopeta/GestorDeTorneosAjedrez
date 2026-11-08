package co.fundacion.ajedrez.domain.pairing;

/**
 * Una mesa de una ronda, usando los NÚMEROS DE SALIDA de los jugadores (1, 2, 3...).
 *
 * @param mesa    número de mesa (1 = la primera)
 * @param blancas número de salida del jugador con blancas
 * @param negras  número de salida del jugador con negras, o null si {@code blancas} descansa (bye)
 */
public record Emparejamiento(int mesa, int blancas, Integer negras) {

    public boolean esBye() {
        return negras == null;
    }
}