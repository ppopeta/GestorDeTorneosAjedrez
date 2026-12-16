package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * Lo que envía el formulario de torneo (crear o editar).
 *
 * @param fechaInicio ISO; fechaFin puede ser null
 * @param sistema     código del enum: SUIZO, DOBLE_SUIZO, ROUND_ROBIN, DOBLE_ROUND_ROBIN
 * @param modalidad   CLASICO, RAPIDO, BLITZ
 * @param rondas      solo cuenta en suizo; en round robin se calcula al iniciar
 * @param victoria    la puntuación: victoria, tablas, derrota y bye
 * @param desempates  códigos en el orden en que se aplican (BUCHHOLZ_C1, ...)
 */
public record TorneoFormDto(String nombre, String lugar, String fechaInicio, String fechaFin, String sistema,
                            String modalidad, String ritmo, int rondas, boolean valederoElo, double victoria,
                            double tablas, double derrota, double bye, List<String> desempates) {
}