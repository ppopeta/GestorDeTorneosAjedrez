package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * La pestaña "Cierre y Elo".
 *
 * @param provisional  true mientras el torneo está en curso: los cambios pueden variar
 * @param puedeAplicar torneo finalizado, valedero y con el Elo aún sin aplicar
 */
public record CierreEloDto(String estadoCodigo, boolean valederoElo, boolean provisional, boolean puedeAplicar,
                           int partidasValederas, List<CambioDto> cambios) {

    /** @param esperado puntos que "debía" sacar según la fórmula */
    public record CambioDto(long jugadorId, Integer numero, String nombre, int eloAntes, int k, int partidas,
                            double puntos, double esperado, int eloDespues, int variacion) {
    }
}
