package co.fundacion.ajedrez.domain.pairing;

import java.util.ArrayList;
import java.util.List;

/**
 * Round robin (todos contra todos) con las tablas de Berger, las que publica FIDE.
 *
 * <p>Idea: con n jugadores (n par), el jugador n queda fijo en la mesa 1 y los demás "giran".
 * En la ronda r, el rival de n es {@code a = ((r-1)·n/2 mod (n-1)) + 1}; en el resto de mesas
 * se enfrentan los que están a la misma distancia de {@code a}: (a+1 contra a-1), (a+2 contra a-2)...
 *
 * <p>Si el número de jugadores es impar se agrega un jugador "fantasma": quien le toque, descansa (bye).
 *
 * <p>Ejemplo con 4 jugadores (tabla FIDE):
 * <pre>
 *   Ronda 1: 1-4  2-3
 *   Ronda 2: 4-3  1-2
 *   Ronda 3: 2-4  3-1
 * </pre>
 */
public final class TablasBerger {

    private TablasBerger() {
    }

    /**
     * @param jugadores cantidad de jugadores (mínimo 2)
     * @param doble     true para doble round robin: la segunda vuelta repite la primera con colores invertidos
     */
    public static List<RondaGenerada> generar(int jugadores, boolean doble) {
        if (jugadores < 2) {
            throw new IllegalArgumentException("Se necesitan al menos 2 jugadores");
        }
        boolean hayFantasma = jugadores % 2 != 0;
        int n = hayFantasma ? jugadores + 1 : jugadores;

        List<RondaGenerada> rondas = new ArrayList<>();
        for (int r = 1; r <= n - 1; r++) {
            // Doble vuelta (ajuste FIDE): en la primera vuelta se intercambian las DOS ÚLTIMAS rondas,
            // para que nadie juegue tres rondas seguidas con el mismo color al pasar a la segunda vuelta.
            int tablaR = r;
            if (doble && n - 1 >= 3 && r >= n - 2) {
                tablaR = r == n - 2 ? n - 1 : n - 2;
            }
            rondas.add(ronda(tablaR, n, hayFantasma, false, r));
        }
        if (doble) {
            for (int r = 1; r <= n - 1; r++) {
                rondas.add(ronda(r, n, hayFantasma, true, (n - 1) + r));
            }
        }
        return rondas;
    }

    /** Arma la ronda r de la tabla de n jugadores; numeroRonda es el número que se mostrará. */
    private static RondaGenerada ronda(int r, int n, boolean hayFantasma, boolean invertir, int numeroRonda) {
        int a = ((r - 1) * (n / 2)) % (n - 1) + 1; // rival del jugador n en esta ronda

        List<int[]> parejas = new ArrayList<>(); // cada pareja: {blancas, negras}
        // Mesa 1: el jugador n. En rondas impares a lleva blancas; en las pares, n.
        parejas.add(r % 2 == 1 ? new int[] {a, n} : new int[] {n, a});
        // Resto de mesas: a+k (blancas) contra a-k (negras)
        for (int k = 1; k < n / 2; k++) {
            parejas.add(new int[] {circular(a + k, n - 1), circular(a - k, n - 1)});
        }

        List<Emparejamiento> mesas = new ArrayList<>();
        Integer descansa = null;
        int mesa = 1;
        for (int[] p : parejas) {
            int blancas = invertir ? p[1] : p[0];
            int negras = invertir ? p[0] : p[1];
            if (hayFantasma && (blancas == n || negras == n)) {
                descansa = blancas == n ? negras : blancas; // el que juega contra el fantasma
            } else {
                mesas.add(new Emparejamiento(mesa++, blancas, negras));
            }
        }
        if (descansa != null) {
            mesas.add(new Emparejamiento(mesa, descansa, null)); // el bye va al final
        }
        return new RondaGenerada(numeroRonda, mesas);
    }

    /** Lleva un número al rango 1..m dando la vuelta: con m = 5, el 6 es 1 y el 0 es 5. */
    private static int circular(int x, int m) {
        return ((x - 1) % m + m) % m + 1;
    }
}