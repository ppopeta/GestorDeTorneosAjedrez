package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.model.Jugador;

/**
 * Jugador ya registrado que se parece al que se quiere guardar.
 *
 * @param bloqueante true si no se puede guardar (mismo documento); false si es solo una advertencia
 */
public record PosibleDuplicado(Jugador existente, String motivo, boolean bloqueante) {
}
