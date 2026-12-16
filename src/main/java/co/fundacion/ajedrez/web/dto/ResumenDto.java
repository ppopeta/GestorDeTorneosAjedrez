package co.fundacion.ajedrez.web.dto;

/**
 * Las cifras de arriba de la pantalla Torneos.
 *
 * @param partidasElo partidas que ya cuentan para el Elo de la fundación (en todas las modalidades)
 * @param enCurso     el torneo en curso más reciente, o null si no hay ninguno
 */
public record ResumenDto(int anio, int jugadoresActivos, int torneosDelAnio, int partidasElo, EnCursoDto enCurso) {

    /**
     * @param rondaActual la ronda que se está jugando: la primera sin cerrar (0 si todavía no hay ninguna)
     * @param resultados  resultados ya registrados de esa ronda, de {@code partidas} (los byes no cuentan)
     */
    public record EnCursoDto(long id, String nombre, String lugar, String sistema, String modalidad, String ritmo,
                             int jugadores, int rondas, int rondaActual, int resultados, int partidas) {
    }
}