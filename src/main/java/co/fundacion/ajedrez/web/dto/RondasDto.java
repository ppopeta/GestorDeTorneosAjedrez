package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * Todo lo que muestra la pestaña "Rondas" de un torneo. Cada acción de la pestaña (registrar un
 * resultado, cerrar, emparejar, intercambiar) devuelve este mismo objeto ya actualizado.
 *
 * @param totalRondas    las que tendrá el torneo (en suizo, algunas aún no existen)
 * @param faltaEmparejar suizo con todas las rondas cerradas y rondas por jugar: se puede emparejar la siguiente
 * @param doble          doble suizo o doble round robin: cada mesa juega ida y vuelta
 */
public record RondasDto(String estadoCodigo, boolean roundRobin, boolean doble, int totalRondas,
                        boolean faltaEmparejar, List<RondaDto> rondas) {

    /**
     * @param editable   se pueden intercambiar jugadores (suizo, ronda abierta y sin resultados)
     * @param pendientes partidas sin resultado (los byes no cuentan)
     */
    public record RondaDto(int numero, boolean cerrada, boolean editable, int pendientes, int partidasConRival,
                           List<PartidaDto> partidas) {
    }

    /**
     * @param negras         null si es un bye
     * @param resultado      código del enum (GANAN_BLANCAS, TABLAS, ...) o null si está pendiente
     * @param resultadoTexto el mismo resultado para mostrar ("1-0", "½-½", "+ / −")
     */
    public record PartidaDto(long id, int mesa, int juego, JugadorMesaDto blancas, JugadorMesaDto negras,
                             String resultado, String resultadoTexto) {
    }

    /** @param puntos los que llevaba al empezar esta ronda (con la puntuación del torneo) */
    public record JugadorMesaDto(long id, Integer numero, String nombre, Integer elo, double puntos,
                                 boolean retirado) {
    }
}
