package co.fundacion.ajedrez.domain.model;

import java.util.EnumMap;
import java.util.Map;

/** Un jugador junto con su Elo en las tres modalidades (lo que muestran las listas). */
public record JugadorConRatings(Jugador jugador, Map<Modalidad, Rating> ratings) {

    public JugadorConRatings {
        EnumMap<Modalidad, Rating> copia = new EnumMap<>(Modalidad.class);
        for (Modalidad m : Modalidad.values()) {
            copia.put(m, ratings.getOrDefault(m, Rating.sinRating(m)));
        }
        ratings = copia;
    }

    public Rating rating(Modalidad modalidad) {
        return ratings.get(modalidad);
    }

    /** Elo en la modalidad, o null si no tiene rating. */
    public Integer elo(Modalidad modalidad) {
        return rating(modalidad).elo();
    }
}
