package co.fundacion.ajedrez.domain.pairing;

import java.util.List;

/** Las mesas de una ronda, tal como las produce un algoritmo de emparejamiento. */
public record RondaGenerada(int numero, List<Emparejamiento> mesas) {

    public RondaGenerada {
        mesas = List.copyOf(mesas);
    }
}