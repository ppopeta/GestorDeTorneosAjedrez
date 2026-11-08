package co.fundacion.ajedrez.domain.pairing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TablasBergerTest {

    /** Convierte una ronda en texto "1-4 2-3" (y "5-bye") para comparar fácil. */
    private static String texto(RondaGenerada r) {
        StringBuilder sb = new StringBuilder();
        for (Emparejamiento e : r.mesas()) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(e.blancas()).append('-').append(e.esBye() ? "bye" : e.negras());
        }
        return sb.toString();
    }

    @Test
    void cuatroJugadoresIgualALaTablaFide() {
        List<RondaGenerada> rondas = TablasBerger.generar(4, false);
        assertEquals(3, rondas.size());
        assertEquals("1-4 2-3", texto(rondas.get(0)));
        assertEquals("4-3 1-2", texto(rondas.get(1)));
        assertEquals("2-4 3-1", texto(rondas.get(2)));
    }

    @Test
    void seisJugadoresIgualALaTablaFide() {
        List<RondaGenerada> rondas = TablasBerger.generar(6, false);
        assertEquals("1-6 2-5 3-4", texto(rondas.get(0)));
        assertEquals("6-4 5-3 1-2", texto(rondas.get(1)));
        assertEquals("2-6 3-1 4-5", texto(rondas.get(2)));
        assertEquals("6-5 1-4 2-3", texto(rondas.get(3)));
        assertEquals("3-6 4-2 5-1", texto(rondas.get(4)));
    }

    @Test
    void conImparesCadaUnoDescansaUnaVez() {
        List<RondaGenerada> rondas = TablasBerger.generar(5, false);
        assertEquals(5, rondas.size());
        Map<Integer, Integer> byes = new HashMap<>();
        for (RondaGenerada r : rondas) {
            long byesEnRonda = r.mesas().stream().filter(Emparejamiento::esBye).count();
            assertEquals(1, byesEnRonda, "en cada ronda descansa exactamente uno");
            r.mesas().stream().filter(Emparejamiento::esBye).forEach(e -> byes.merge(e.blancas(), 1, Integer::sum));
        }
        assertEquals(Map.of(1, 1, 2, 1, 3, 1, 4, 1, 5, 1), byes);
    }

    /** Propiedades que debe cumplir cualquier tamaño: todos contra todos, una vez, con colores equilibrados. */
    @ParameterizedTest
    @ValueSource(ints = {2, 3, 7, 8, 10, 13, 16})
    void todosContraTodosUnaVezYColoresEquilibrados(int n) {
        List<RondaGenerada> rondas = TablasBerger.generar(n, false);
        Set<String> parejas = new HashSet<>();
        Map<Integer, Integer> blancas = new HashMap<>();
        Map<Integer, Integer> negras = new HashMap<>();

        for (RondaGenerada r : rondas) {
            Set<Integer> enEstaRonda = new HashSet<>();
            for (Emparejamiento e : r.mesas()) {
                assertTrue(enEstaRonda.add(e.blancas()), "nadie juega dos veces en la misma ronda");
                if (e.esBye()) {
                    continue;
                }
                assertTrue(enEstaRonda.add(e.negras()), "nadie juega dos veces en la misma ronda");
                String clave = Math.min(e.blancas(), e.negras()) + "-" + Math.max(e.blancas(), e.negras());
                assertTrue(parejas.add(clave), "la pareja " + clave + " se repite");
                blancas.merge(e.blancas(), 1, Integer::sum);
                negras.merge(e.negras(), 1, Integer::sum);
            }
            assertEquals(n, enEstaRonda.size(), "todos aparecen en cada ronda");
        }
        assertEquals(n * (n - 1) / 2, parejas.size(), "cada pareja se enfrenta exactamente una vez");
        for (int j = 1; j <= n; j++) {
            int dif = Math.abs(blancas.getOrDefault(j, 0) - negras.getOrDefault(j, 0));
            assertTrue(dif <= 1, "colores desequilibrados para el jugador " + j);
        }
    }

    @Test
    void dobleRoundRobinInvierteColoresEIntercambiaLasDosUltimasDeLaPrimeraVuelta() {
        List<RondaGenerada> rondas = TablasBerger.generar(4, true);
        assertEquals(6, rondas.size());
        assertEquals("1-4 2-3", texto(rondas.get(0)));
        assertEquals("2-4 3-1", texto(rondas.get(1))); // la tabla 3 se juega en la ronda 2...
        assertEquals("4-3 1-2", texto(rondas.get(2))); // ...y la tabla 2 en la ronda 3
        assertEquals("4-1 3-2", texto(rondas.get(3))); // ronda 4 = tabla 1 con colores al revés
        assertEquals(List.of(1, 2, 3, 4, 5, 6), rondas.stream().map(RondaGenerada::numero).toList());
    }

    @Test
    void necesitaAlMenosDosJugadores() {
        assertThrows(IllegalArgumentException.class, () -> TablasBerger.generar(1, false));
    }

    /** Con el ajuste, en doble vuelta nadie repite color tres rondas seguidas. */
    @ParameterizedTest
    @ValueSource(ints = {4, 6, 8, 10, 12, 14})
    void dobleRoundRobinSinTresColoresSeguidos(int n) {
        List<RondaGenerada> rondas = TablasBerger.generar(n, true);
        for (int j = 1; j <= n; j++) {
            StringBuilder colores = new StringBuilder(); // p. ej. "BNBBN..."
            for (RondaGenerada r : rondas) {
                for (Emparejamiento e : r.mesas()) {
                    if (e.blancas() == j) {
                        colores.append('B');
                    } else if (!e.esBye() && e.negras() == j) {
                        colores.append('N');
                    }
                }
            }
            String c = colores.toString();
            assertTrue(!c.contains("BBB") && !c.contains("NNN"),
                    "el jugador " + j + " repite color tres veces: " + c);
        }
    }
}