package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * El ranking de una modalidad.
 *
 * @param actualizadoCon el último torneo que movió el Elo de alguien de la lista (null si ninguno)
 */
public record RankingDto(String modalidad, String actualizadoCon, List<FilaDto> filas) {

    /**
     * @param ultimaVariacion cambio de Elo en su último torneo de esta modalidad (null si nunca jugó)
     * @param ultimoTorneo    nombre de ese torneo
     */
    public record FilaDto(int posicion, long jugadorId, String nombre, String club, String categoria, String nivel,
                          String sexo,
                          int elo, int partidas, Integer eloMaximo, Integer ultimaVariacion, String ultimoTorneo) {
    }
}
