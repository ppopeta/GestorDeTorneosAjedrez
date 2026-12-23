package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * Todo lo que muestra la pestaña "Rondas" de un torneo. Cada acción de la pestaña (registrar un
 * resultado, cerrar, emparejar, intercambiar) devuelve este mismo objeto ya actualizado.
 *
 * @param totalRondas    las que tendrá el torneo (en suizo, algunas aún no existen)
 * @param faltaEmparejar suizo con todas las rondas cerradas y rondas por jugar: se puede emparejar la siguiente
 * @param doble          doble suizo o doble round robin: cada mesa juega ida y vuelta
 * @param victoria       lo que vale ganar una partida (para proponer el valor de un bye)
 * @param maximoBye      lo más que puede valer un bye: ganar la ronda (en los dobles, las dos partidas)
 */
public record RondasDto(String estadoCodigo, boolean roundRobin, boolean doble, int totalRondas,
                        boolean faltaEmparejar, double victoria, double maximoBye, List<RondaDto> rondas) {

    /**
     * @param editable   se pueden intercambiar jugadores (suizo, ronda abierta y sin resultados)
     * @param pendientes partidas sin resultado (los byes no cuentan)
     * @param sinPartida solo en la ronda abierta: inscritos activos que no tienen partida ni bye en ella
     *                   (llegaron tarde): el árbitro les puede dar un bye
     */
    public record RondaDto(int numero, boolean cerrada, boolean editable, int pendientes, int partidasConRival,
                           List<PartidaDto> partidas, List<JugadorMesaDto> sinPartida) {
    }

    /**
     * @param negras         null si es un bye
     * @param resultado      código del enum (GANAN_BLANCAS, TABLAS, ...) o null si está pendiente
     * @param resultadoTexto el mismo resultado para mostrar ("1-0", "½-½", "+ / −")
     * @param valorBye       solo en byes: lo que vale, en puntos del torneo
     * @param byeDelArbitro  solo en byes: lo puso el árbitro (no el emparejador)
     */
    public record PartidaDto(long id, int mesa, int juego, JugadorMesaDto blancas, JugadorMesaDto negras,
                             String resultado, String resultadoTexto, Double valorBye, boolean byeDelArbitro) {
    }

    /** @param puntos los que llevaba al empezar esta ronda (con la puntuación del torneo) */
    public record JugadorMesaDto(long id, Integer numero, String nombre, Integer elo, double puntos,
                                 boolean retirado) {
    }
}
