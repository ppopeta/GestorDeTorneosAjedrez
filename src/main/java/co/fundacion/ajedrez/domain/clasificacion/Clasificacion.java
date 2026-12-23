package co.fundacion.ajedrez.domain.clasificacion;

import co.fundacion.ajedrez.domain.model.Desempate;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.pairing.HistorialJugador;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Calcula la tabla de clasificación: puntos y desempates a partir de las partidas.
 *
 * <p>Decisiones (simplificaciones razonables para una fundación):
 * <ul>
 *   <li>Los desempates se calculan con puntos CLÁSICOS (1 / ½ / 0), aunque el torneo use la
 *       puntuación infantil: así son los estándar y el orden sale igual.</li>
 *   <li>Buchholz y Sonneborn-Berger solo cuentan partidas jugadas sobre el tablero: un bye o
 *       una incomparecencia no aportan rival.</li>
 *   <li>Encuentro directo: puntos obtenidos contra los que tienen los mismos puntos.</li>
 *   <li>En los sistemas dobles, cada partida (ida y vuelta) cuenta por separado.</li>
 * </ul>
 */
public final class Clasificacion {

    private Clasificacion() {
    }

    /**
     * @param ordenSalida ids de los jugadores por número de salida (es el último criterio)
     * @param partidas    las partidas del torneo; las pendientes se ignoran
     * @param puntuacion  la del torneo, para la columna de puntos
     * @param orden       los desempates del torneo, en orden
     */
    public static List<FilaClasificacion> calcular(List<Long> ordenSalida, List<Partida> partidas,
                                                   Puntuacion puntuacion, List<Desempate> orden) {
        // Puntos (del torneo y clásicos): HistorialJugador ya sabe sumarlos, incluidos byes e incomparecencias
        Map<Long, HistorialJugador> conPuntuacion = HistorialJugador.calcular(ordenSalida, partidas, puntuacion);
        Map<Long, HistorialJugador> clasicos = HistorialJugador.calcular(ordenSalida, partidas, Puntuacion.CLASICA, puntuacion);
        Map<Long, Double> pts = new HashMap<>();
        clasicos.forEach((id, h) -> pts.put(id, h.puntos()));

        List<Partida> jugadas = partidas.stream().filter(p -> p.resultado() != null).toList();

        Map<Long, Map<Desempate, Double>> valores = new HashMap<>();
        for (long id : ordenSalida) {
            Map<Desempate, Double> v = new EnumMap<>(Desempate.class);
            List<Double> rivales = new ArrayList<>(); // puntos finales de cada rival (una vez por partida)
            double sb = 0;
            int victorias = 0;
            for (Partida p : jugadas) {
                if (p.esBye() || !p.resultado().cuentaParaElo() || !juega(p, id)) {
                    continue;
                }
                long rival = p.blancasId() == id ? p.negrasId() : p.blancasId();
                double mio = p.blancasId() == id ? p.resultado().puntosBlancas() : p.resultado().puntosNegras();
                rivales.add(pts.get(rival));
                sb += mio * pts.get(rival); // ganar: todos sus puntos; tablas: la mitad; perder: nada
                if (mio == 1.0) {
                    victorias++;
                }
            }
            double buchholz = rivales.stream().mapToDouble(Double::doubleValue).sum();
            double corte = rivales.isEmpty() ? 0 : rivales.stream().mapToDouble(Double::doubleValue).min().orElse(0);
            v.put(Desempate.BUCHHOLZ, buchholz);
            v.put(Desempate.BUCHHOLZ_C1, buchholz - corte);
            v.put(Desempate.SONNEBORN_BERGER, sb);
            v.put(Desempate.PROGRESIVO, progresivo(id, jugadas, puntuacion));
            v.put(Desempate.VICTORIAS, (double) victorias);
            v.put(Desempate.ENCUENTRO_DIRECTO, encuentroDirecto(id, jugadas, pts));
            valores.put(id, v);
        }

        // Orden: puntos, luego cada desempate en el orden del torneo, y al final el número de salida
        Comparator<Long> comparador = Comparator.comparingDouble((Long id) -> pts.get(id)).reversed();
        for (Desempate d : orden) {
            comparador = comparador.thenComparing(
                    Comparator.comparingDouble((Long id) -> valores.get(id).get(d)).reversed());
        }
        List<Long> ordenados = new ArrayList<>(ordenSalida);
        ordenados.sort(comparador.thenComparingInt(ordenSalida::indexOf));

        // Posiciones: quien empata en puntos y en todos los desempates comparte posición
        List<FilaClasificacion> filas = new ArrayList<>();
        for (int i = 0; i < ordenados.size(); i++) {
            long id = ordenados.get(i);
            int posicion = i + 1;
            if (i > 0 && empatados(ordenados.get(i - 1), id, pts, valores, orden)) {
                posicion = filas.get(i - 1).posicion();
            }
            filas.add(new FilaClasificacion(posicion, id, conPuntuacion.get(id).puntos(), pts.get(id),
                    valores.get(id)));
        }
        return filas;
    }

    private static boolean juega(Partida p, long id) {
        return p.blancasId() == id || (p.negrasId() != null && p.negrasId() == id);
    }

    /** Puntos clásicos de UNA partida para el jugador (bye e incomparecencias incluidos). */
    private static double puntosEn(Partida p, long id, Puntuacion delTorneo) {
        if (p.esBye()) {
            if (p.blancasId() != id) {
                return 0.0;
            }
            // un bye manual guarda su valor en puntos del torneo: se pasa a clásicos
            return p.puntosBye() == null ? 1.0 : p.puntosBye() / delTorneo.victoria();
        }
        return p.blancasId() == id ? p.resultado().puntosBlancas() : p.resultado().puntosNegras();
    }

    /** Suma de los puntos acumulados después de cada ronda: 1, 1½, 2½ → 5. */
    private static double progresivo(long id, List<Partida> jugadas, Puntuacion delTorneo) {
        Map<Integer, Double> porRonda = new TreeMap<>(); // ordenado por número de ronda
        for (Partida p : jugadas) {
            if (juega(p, id)) {
                porRonda.merge(p.numeroRonda(), puntosEn(p, id, delTorneo), Double::sum);
            }
        }
        double acumulado = 0;
        double suma = 0;
        for (double puntosRonda : porRonda.values()) {
            acumulado += puntosRonda;
            suma += acumulado;
        }
        return suma;
    }

    /** Puntos sacados contra los rivales que terminaron con los mismos puntos. */
    private static double encuentroDirecto(long id, List<Partida> jugadas, Map<Long, Double> pts) {
        double suma = 0;
        for (Partida p : jugadas) {
            if (p.esBye() || !p.resultado().cuentaParaElo() || !juega(p, id)) {
                continue;
            }
            long rival = p.blancasId() == id ? p.negrasId() : p.blancasId();
            if (pts.get(rival).equals(pts.get(id))) {
                suma += puntosEn(p, id, Puntuacion.CLASICA); // nunca es bye: la puntuación no importa
            }
        }
        return suma;
    }

    private static boolean empatados(long a, long b, Map<Long, Double> pts,
                                     Map<Long, Map<Desempate, Double>> valores, List<Desempate> orden) {
        if (!pts.get(a).equals(pts.get(b))) {
            return false;
        }
        for (Desempate d : orden) {
            if (!valores.get(a).get(d).equals(valores.get(b).get(d))) {
                return false;
            }
        }
        return true;
    }
}