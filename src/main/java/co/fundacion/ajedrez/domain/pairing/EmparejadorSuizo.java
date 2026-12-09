package co.fundacion.ajedrez.domain.pairing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Emparejamiento suizo (versión simplificada del sistema holandés de FIDE).
 *
 * <p>Grupos de puntaje, mitad de arriba contra mitad de abajo, flotante hacia abajo si un grupo
 * es impar, bye al último y colores. Si el emparejamiento "natural" repetiría un rival, prueba
 * alternativas (transposiciones, intercambios, flotar) con backtracking hasta que ninguno repita.
 * También respeta las reglas absolutas de color ({@link HistorialJugador#puedeLlevar}); solo si
 * es imposible cumplirlas, las relaja (pero nunca permite una revancha).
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

        // 1) Si son impares, descansa el peor clasificado sin bye... siempre que el resto se pueda
        //    emparejar sin revanchas; si no, se prueba con el siguiente de abajo hacia arriba
        Long conBye = null;
        List<long[]> parejas = null; // {superior, inferior}
        if (pendientes.size() % 2 == 0) {
            parejas = emparejarSinRevanchas(pendientes, historial);
        } else {
            for (int i = pendientes.size() - 1; i >= 0 && parejas == null; i--) {
                Long candidato = pendientes.get(i);
                if (historial.get(candidato).tuvoBye()) {
                    continue;
                }
                List<Long> resto = new ArrayList<>(pendientes);
                resto.remove(candidato); // remove(Object), no remove(int): por eso es Long y no long
                parejas = emparejarSinRevanchas(resto, historial);
                if (parejas != null) {
                    conBye = candidato;
                }
            }
        }
        if (parejas == null) {
            throw new IllegalStateException(
                    "No hay forma de emparejar la ronda " + numeroRonda + " sin repetir rivales.");
        }

        // 2) Colores y números de mesa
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
    /** Primero intenta cumpliendo las reglas de color; si es imposible, sin ellas. */
    private static List<long[]> emparejarSinRevanchas(List<Long> jugadores, Map<Long, HistorialJugador> historial) {
        List<long[]> parejas = emparejarResto(jugadores, historial, true);
        return parejas != null ? parejas : emparejarResto(jugadores, historial, false);
    }

    /** ¿Hay alguna forma de repartir los colores entre a y b sin romper las reglas absolutas? */
    static boolean coloresPosibles(HistorialJugador a, HistorialJugador b) {
        return (a.puedeLlevar(Color.BLANCAS) && b.puedeLlevar(Color.NEGRAS))
                || (a.puedeLlevar(Color.NEGRAS) && b.puedeLlevar(Color.BLANCAS));
    }

    /**
     * Backtracking: empareja al primero de la lista (el mejor clasificado que queda) con su primer
     * candidato válido y repite con el resto. Si el resto no se puede emparejar, deshace y prueba
     * el siguiente candidato.
     *
     * @return las parejas, o null si no existe ninguna forma sin revanchas
     */
    private static List<long[]> emparejarResto(List<Long> resto, Map<Long, HistorialJugador> historial,
                                               boolean respetarColores) {
        if (resto.isEmpty()) {
            return new ArrayList<>();
        }
        Long primero = resto.get(0);
        for (Long rival : candidatos(resto, historial)) {
            if (historial.get(primero).yaJugoCon(rival)) {
                continue; // ya jugaron: revancha prohibida
            }
            if (respetarColores && !coloresPosibles(historial.get(primero), historial.get(rival))) {
                continue; // los dos necesitan el mismo color
            }
            List<Long> siguiente = new ArrayList<>(resto);
            siguiente.remove(primero);
            siguiente.remove(rival);
            List<long[]> demas = emparejarResto(siguiente, historial, respetarColores);
            if (demas != null) {
                demas.add(0, new long[] {primero, rival});
                return demas;
            }
            // si no funcionó, el for prueba el siguiente candidato (eso es "deshacer")
        }
        return null;
    }

    /**
     * Posibles rivales del primero de {@code resto}, del más deseable al menos deseable:
     * <ol>
     *   <li>los de S2 de su grupo, empezando por su pareja natural (transposiciones);</li>
     *   <li>los demás de S1 de su grupo (intercambios);</li>
     *   <li>los de grupos más bajos (flotar hacia abajo).</li>
     * </ol>
     * Si el primero está solo en su grupo (por ejemplo, un flotante), su grupo es el de abajo.
     */
    private static List<Long> candidatos(List<Long> resto, Map<Long, HistorialJugador> historial) {
        int fin = finDelGrupo(resto, 0, historial);
        if (fin == 1) {
            fin = finDelGrupo(resto, 1, historial); // solo: se junta con el grupo siguiente
        }
        List<Long> grupo = resto.subList(0, fin);
        int k = grupo.size();
        int mitad = Math.max(1, k / 2); // si k es impar, el último sería el flotante: queda al final de S2
        List<Long> lista = new ArrayList<>();
        for (int i = mitad; i < k; i++) {
            lista.add(grupo.get(i)); // S2
        }
        for (int i = 1; i < mitad; i++) {
            lista.add(grupo.get(i)); // resto de S1
        }
        lista.addAll(resto.subList(fin, resto.size())); // grupos de abajo
        return lista;
    }

    /** Índice (exclusivo) donde termina el grupo de puntaje que empieza en {@code desde}. */
    private static int finDelGrupo(List<Long> lista, int desde, Map<Long, HistorialJugador> historial) {
        if (desde >= lista.size()) {
            return lista.size();
        }
        double puntos = historial.get(lista.get(desde)).puntos();
        int fin = desde;
        while (fin < lista.size() && historial.get(lista.get(fin)).puntos() == puntos) {
            fin++;
        }
        return fin;
    }

    static boolean superiorLlevaBlancas(HistorialJugador superior, HistorialJugador inferior,int mesa, Color colorPrimeraMesa) {
        // Si solo un reparto cumple las reglas absolutas, ese manda
        boolean supBlancasValido = superior.puedeLlevar(Color.BLANCAS) && inferior.puedeLlevar(Color.NEGRAS);
        boolean supNegrasValido = superior.puedeLlevar(Color.NEGRAS) && inferior.puedeLlevar(Color.BLANCAS);
        if (supBlancasValido != supNegrasValido) {
            return supBlancasValido;
        }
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