package co.fundacion.ajedrez.domain.pairing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Emparejamiento suizo (versión simplificada del sistema holandés de FIDE).
 *
 * <p>Paso 14 (esta versión): grupos de puntaje, mitad de arriba contra mitad de abajo,
 * flotante hacia abajo si un grupo es impar, bye al último y colores.
 * Todavía NO evita revanchas: eso llega en el paso 15 (transposiciones).
 *
 * <p>Trabaja con los NÚMEROS DE SALIDA, igual que {@link TablasBerger}: el jugador en la posición 0
 * de {@code ordenSalida} es el número 1, y así.
 */
public final class EmparejadorSuizo {

    private EmparejadorSuizo() {
    }

    /**
     * @param ordenSalida      ids de los jugadores que juegan esta ronda, ordenados por número de salida
     * @param historial        el de {@link HistorialJugador#calcular}
     * @param numeroRonda      la ronda que se va a emparejar (1, 2, 3...)
     * @param colorPrimeraMesa en la ronda 1, el color del número 1 (se sortea); en las demás no se usa
     */
    public static RondaGenerada emparejar(List<Long> ordenSalida, Map<Long, HistorialJugador> historial,
                                          int numeroRonda, Color colorPrimeraMesa) {
        // Número de salida de cada id (1, 2, 3...)
        Map<Long, Integer> numero = new LinkedHashMap<>();
        for (int i = 0; i < ordenSalida.size(); i++) {
            numero.put(ordenSalida.get(i), i + 1);
        }
        // Clasificación actual: más puntos primero; a igualdad de puntos, menor número primero
        Comparator<Long> porClasificacion = Comparator
                .comparingDouble((Long id) -> historial.get(id).puntos()).reversed()
                .thenComparingInt(numero::get);
        List<Long> pendientes = new ArrayList<>(ordenSalida);
        pendientes.sort(porClasificacion);

        // 1) Si son impares, descansa el peor clasificado que todavía no haya tenido bye
        Long conBye = null;
        if (pendientes.size() % 2 == 1) {
            for (int i = pendientes.size() - 1; i >= 0; i--) {
                if (!historial.get(pendientes.get(i)).tuvoBye()) {
                    conBye = pendientes.remove(i);
                    break;
                }
            }
        }

        // 2) Grupo por grupo, de más puntos a menos; el que sobra de un grupo impar "flota" al siguiente
        List<long[]> parejas = new ArrayList<>(); // {superior, inferior}
        List<Long> flotantes = new ArrayList<>();
        for (List<Long> grupo : agruparPorPuntos(pendientes, historial)) {
            List<Long> g = new ArrayList<>(flotantes); // los que bajan van arriba del grupo
            g.addAll(grupo);
            flotantes.clear();
            if (g.size() % 2 == 1) {
                flotantes.add(g.remove(g.size() - 1)); // el último baja al siguiente grupo
            }
            int mitad = g.size() / 2;
            for (int i = 0; i < mitad; i++) {
                parejas.add(new long[] {g.get(i), g.get(mitad + i)}); // S1[i] contra S2[i]
            }
        }

        // 3) Colores y números de mesa
        List<Emparejamiento> mesas = new ArrayList<>();
        for (long[] par : parejas) {
            int mesa = mesas.size() + 1;
            boolean superiorBlancas = superiorLlevaBlancas(historial.get(par[0]), historial.get(par[1]),
                    mesa, colorPrimeraMesa);
            long blancas = superiorBlancas ? par[0] : par[1];
            long negras = superiorBlancas ? par[1] : par[0];
            mesas.add(new Emparejamiento(mesa, numero.get(blancas), numero.get(negras)));
        }
        if (conBye != null) {
            mesas.add(new Emparejamiento(mesas.size() + 1, numero.get(conBye), null));
        }
        return new RondaGenerada(numeroRonda, mesas);
    }

    /** Parte la lista (ya ordenada por clasificación) en grupos con los mismos puntos. */
    private static List<List<Long>> agruparPorPuntos(List<Long> ordenados, Map<Long, HistorialJugador> historial) {
        Map<Double, List<Long>> grupos = new LinkedHashMap<>(); // conserva el orden: de más a menos puntos
        for (long id : ordenados) {
            grupos.computeIfAbsent(historial.get(id).puntos(), p -> new ArrayList<>()).add(id);
        }
        return new ArrayList<>(grupos.values());
    }

    static boolean superiorLlevaBlancas(HistorialJugador superior, HistorialJugador inferior,
                                        int mesa, Color colorPrimeraMesa) {
        Color quiereSup = superior.colorDebido();
        Color quiereInf = inferior.colorDebido();
        if (quiereSup == null && quiereInf == null) {
            Color c = mesa % 2 == 1 ? colorPrimeraMesa : colorPrimeraMesa.contrario();
            return c == Color.BLANCAS;
        }
        if (quiereSup == null) {
            return quiereInf == Color.NEGRAS;
        }
        // El de arriba tiene preferencia: si choca con el de abajo, gana él
        return quiereSup == Color.BLANCAS;
    }
}