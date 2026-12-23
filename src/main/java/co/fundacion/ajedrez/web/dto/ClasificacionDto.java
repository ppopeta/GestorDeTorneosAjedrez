package co.fundacion.ajedrez.web.dto;

import java.util.List;
import java.util.Map;

/**
 * La clasificación de un torneo tal como viaja en JSON.
 *
 * @param rondasCerradas cuántas rondas cuentan en la tabla (la que está en juego no cuenta hasta cerrarse)
 * @param desempates las columnas de desempate, en el orden del torneo
 * @param filas      una por jugador, ya ordenadas
 */
public record ClasificacionDto(long torneoId, String torneo, String estado, int rondasCerradas,
                               List<DesempateDto> desempates,
                               List<FilaDto> filas) {

    /** Un criterio de desempate: {@code codigo} es la clave en {@link FilaDto#desempates()}. */
    public record DesempateDto(String codigo, String abreviatura, String nombre) {
    }

    public record FilaDto(int posicion, long jugadorId, String nombre, Integer elo, boolean retirado,
                          double puntos, Map<String, Double> desempates) {
    }
}