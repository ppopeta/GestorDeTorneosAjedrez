package co.fundacion.ajedrez.domain.clasificacion;

import co.fundacion.ajedrez.domain.model.Desempate;
import java.util.Map;

/**
 * Una fila de la tabla de clasificación.
 *
 * @param posicion   1, 2, 3... (dos jugadores empatados en TODO comparten posición)
 * @param puntos     con la puntuación del torneo (clásica o infantil): es lo que se muestra
 * @param desempates valor de cada criterio, calculado siempre con puntos clásicos (1 / ½ / 0)
 */
public record FilaClasificacion(int posicion, long jugadorId, double puntos, double puntosClasicos,
                                Map<Desempate, Double> desempates) {

    public double desempate(Desempate d) {
        return desempates.getOrDefault(d, 0.0);
    }
}