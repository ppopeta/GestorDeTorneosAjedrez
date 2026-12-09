package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.model.Jugador;

/**
 * Una fila del ranking de la fundación.
 *
 * @param posicion  1, 2, 3... (con el mismo Elo se comparte posición)
 * @param partidas  partidas valederas jugadas en esa modalidad
 * @param eloMaximo el Elo más alto que ha tenido (puede ser null si nunca jugó)
 */
public record FilaRanking(int posicion, Jugador jugador, int elo, int partidas, Integer eloMaximo) {
}