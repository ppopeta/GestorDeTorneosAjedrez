package co.fundacion.ajedrez.domain.pairing;

import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Resultado;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Todo lo que el emparejador suizo necesita saber de un jugador, calculado a partir de sus partidas:
 * puntos, contra quién ya jugó, qué colores llevó y si ya descansó (bye).
 *
 * <p>Reglas:
 * <ul>
 *   <li>Solo cuentan las partidas con resultado (las pendientes se ignoran).</li>
 *   <li>Las incomparecencias dan puntos al que sí vino, pero NO cuentan como "ya jugaron" ni como
 *       color: si no se jugó sobre el tablero, se pueden volver a emparejar.</li>
 *   <li>El que no se presentó no suma nada, ni siquiera en la puntuación infantil.</li>
 * </ul>
 */
public final class HistorialJugador {

    private final long jugadorId;
    private double puntos;
    private final Set<Long> rivales = new HashSet<>();
    private final List<Color> colores = new ArrayList<>();
    private boolean tuvoBye;

    private HistorialJugador(long jugadorId) {
        this.jugadorId = jugadorId;
    }

    /**
     * Calcula el historial de cada jugador.
     *
     * @param jugadores  ids de todos los jugadores del torneo (también los que aún no han jugado)
     * @param partidas   partidas de las rondas ya jugadas
     * @param puntuacion la del torneo (clásica 1/½/0 o infantil 3/2/1)
     * @return un historial por jugador, en el mismo orden de {@code jugadores}
     */
    public static Map<Long, HistorialJugador> calcular(List<Long> jugadores, List<Partida> partidas,
                                                       Puntuacion puntuacion) {
        return calcular(jugadores, partidas, puntuacion, puntuacion);
    }

    /**
     * Igual, pero sumando con otra puntuación que la del torneo (la clásica, para los desempates).
     * Los byes manuales guardan su valor en puntos del torneo: se pasan a la otra escala en proporción
     * a la victoria (en un torneo infantil, un bye manual de 3 vale 1 clásico).
     *
     * @param delTorneo la puntuación en que están escritos los byes manuales
     */
    public static Map<Long, HistorialJugador> calcular(List<Long> jugadores, List<Partida> partidas,
                                                       Puntuacion puntuacion, Puntuacion delTorneo) {
        Map<Long, HistorialJugador> mapa = new LinkedHashMap<>();
        for (long id : jugadores) {
            mapa.put(id, new HistorialJugador(id));
        }
        // En orden de ronda y juego, para que la lista de colores quede en el orden en que se jugaron
        List<Partida> ordenadas = new ArrayList<>(partidas);
        ordenadas.sort(Comparator.comparingInt(Partida::numeroRonda).thenComparingInt(Partida::juego));

        for (Partida p : ordenadas) {
            Resultado r = p.resultado();
            if (r == null) {
                continue; // pendiente
            }
            HistorialJugador blancas = mapa.get(p.blancasId());
            if (p.esBye()) {
                // Los byes del árbitro no cuentan como "ya tuvo bye": el emparejador le puede dar el suyo.
                blancas.tuvoBye |= !p.byeDelArbitro();
                if (p.puntosBye() == null) {
                    blancas.puntos += puntuacion.bye();
                } else {
                    // el valor está en puntos del torneo: se pasa a esta escala en proporción a la victoria
                    blancas.puntos += p.puntosBye() * puntuacion.victoria() / delTorneo.victoria();
                }
                continue;
            }
            HistorialJugador negras = mapa.get(p.negrasId());
            if (r.cuentaParaElo()) { // se jugó sobre el tablero
                blancas.anotar(negras.jugadorId, Color.BLANCAS, puntuacion.puntosPor(r.puntosBlancas()));
                negras.anotar(blancas.jugadorId, Color.NEGRAS, puntuacion.puntosPor(r.puntosNegras()));
            } else { // incomparecencia: solo suma el que se presentó
                if (r == Resultado.INCOMPARECENCIA_NEGRAS) {
                    blancas.puntos += puntuacion.victoria();
                } else if (r == Resultado.INCOMPARECENCIA_BLANCAS) {
                    negras.puntos += puntuacion.victoria();
                }
            }
        }
        return mapa;
    }

    private void anotar(long rival, Color color, double puntosGanados) {
        rivales.add(rival);
        colores.add(color);
        puntos += puntosGanados;
    }

    public long jugadorId() {
        return jugadorId;
    }

    public double puntos() {
        return puntos;
    }

    public boolean tuvoBye() {
        return tuvoBye;
    }

    public boolean yaJugoCon(long otroId) {
        return rivales.contains(otroId);
    }

    /** Colores en el orden en que se jugaron (solo partidas jugadas sobre el tablero). */
    public List<Color> colores() {
        return Collections.unmodifiableList(colores);
    }

    /** Blancas menos negras: positivo = ha llevado más blancas. */
    public int diferenciaColores() {
        int d = 0;
        for (Color c : colores) {
            d += c == Color.BLANCAS ? 1 : -1;
        }
        return d;
    }

    /** null si todavía no ha jugado ninguna partida. */
    public Color ultimoColor() {
        return colores.isEmpty() ? null : colores.get(colores.size() - 1);
    }

    /**
     * El color que "merece" en la próxima ronda: primero equilibrar (si lleva más blancas, negras),
     * y si está equilibrado, el contrario del último. null si aún no ha jugado (lo decide el sorteo).
     */
    public Color colorDebido() {
        int d = diferenciaColores();
        if (d > 0) {
            return Color.NEGRAS;
        }
        if (d < 0) {
            return Color.BLANCAS;
        }
        Color ultimo = ultimoColor();
        return ultimo == null ? null : ultimo.contrario();
    }
    /**
     * Reglas absolutas de color de FIDE: nadie lleva el mismo color 3 veces seguidas ni acumula
     * más de 2 blancas de diferencia sobre las negras (o al revés).
     */
    public boolean puedeLlevar(Color c) {
        int nuevaDiferencia = diferenciaColores() + (c == Color.BLANCAS ? 1 : -1);
        if (Math.abs(nuevaDiferencia) > 2) {
            return false;
        }
        int n = colores.size();
        boolean dosSeguidas = n >= 2 && colores.get(n - 1) == c && colores.get(n - 2) == c;
        return !dosSeguidas;
    }

    @Override
    public String toString() {
        return "Jugador " + jugadorId + ": " + puntos + " pts, colores " + colores + (tuvoBye ? ", tuvo bye" : "");
    }
}