package co.fundacion.ajedrez.domain.pairing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Resultado;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EmparejadorSuizoTest {

    /** En estos tests el id de cada jugador es igual a su número de salida, para leerlos fácil. */
    private static List<Long> jugadores(int n) {
        List<Long> ids = new ArrayList<>();
        for (long i = 1; i <= n; i++) {
            ids.add(i);
        }
        return ids;
    }

    private static Partida p(int ronda, int mesa, long blancas, Long negras, Resultado r) {
        return new Partida(ronda * 100L + mesa, ronda, ronda, mesa, 1, blancas, negras, r);
    }

    private static RondaGenerada emparejar(int n, List<Partida> jugadas, int ronda) {
        Map<Long, HistorialJugador> h = HistorialJugador.calcular(jugadores(n), jugadas, Puntuacion.CLASICA);
        return EmparejadorSuizo.emparejar(jugadores(n), h, ronda, Color.BLANCAS);
    }

    /** Las mesas como texto "blancas-negras" (o "5-bye"), para comparar de un vistazo. */
    private static List<String> mesas(RondaGenerada r) {
        return r.mesas().stream()
                .map(e -> e.blancas() + "-" + (e.esBye() ? "bye" : e.negras()))
                .toList();
    }

    @Test
    void ronda1MitadDeArribaContraMitadDeAbajoConColoresAlternados() {
        RondaGenerada r1 = emparejar(8, List.of(), 1);
        assertEquals(List.of("1-5", "6-2", "3-7", "8-4"), mesas(r1));
    }

    @Test
    void ronda1ConImparesDescansaElUltimo() {
        RondaGenerada r1 = emparejar(5, List.of(), 1);
        assertEquals(List.of("1-3", "4-2", "5-bye"), mesas(r1));
    }

    @Test
    void ejercicioRonda2GananTodosLosFavoritos() {
        List<Partida> ronda1 = List.of(
                p(1, 1, 1, 5L, Resultado.GANAN_BLANCAS),
                p(1, 2, 6, 2L, Resultado.GANAN_NEGRAS),
                p(1, 3, 3, 7L, Resultado.GANAN_BLANCAS),
                p(1, 4, 8, 4L, Resultado.GANAN_NEGRAS));
        assertEquals(List.of("3-1", "2-4", "5-7", "8-6"), mesas(emparejar(8, ronda1, 2)));
    }

    @Test
    void ejemploDeLaExplicacionRonda2ConSorpresas() {
        List<Partida> ronda1 = List.of(
                p(1, 1, 1, 5L, Resultado.GANAN_BLANCAS),
                p(1, 2, 6, 2L, Resultado.GANAN_NEGRAS),
                p(1, 3, 3, 7L, Resultado.GANAN_NEGRAS),  // ¡gana el 7!
                p(1, 4, 8, 4L, Resultado.GANAN_BLANCAS)); // ¡gana el 8!
        assertEquals(List.of("7-1", "2-8", "5-3", "4-6"), mesas(emparejar(8, ronda1, 2)));
    }

    @Test
    void siUnGrupoEsImparElUltimoFlotaAlGrupoDeAbajo() {
        // 6 jugadores; ganan 1, 2 y 6 → grupo de 1 punto {1, 2, 6} es impar: el 6 baja
        List<Partida> ronda1 = List.of(
                p(1, 1, 1, 4L, Resultado.GANAN_BLANCAS),
                p(1, 2, 5, 2L, Resultado.GANAN_NEGRAS),
                p(1, 3, 3, 6L, Resultado.GANAN_NEGRAS));
        // Grupo 1 punto: 1 contra 2. Grupo 0 con el 6 arriba: {6, 3, 4, 5} → 6-4 y 3-5
        // Colores: 6 y 4 quieren blancas, el 6 va mejor (más puntos); 3 y 5 quieren negras, el 3 va mejor
        assertEquals(List.of("2-1", "6-4", "5-3"), mesas(emparejar(6, ronda1, 2)));
    }

    @Test
    void elByeNoSeRepite() {
        // Ronda 1 con 5: descansó el 5. En la ronda 2 el 5 va primero en puntos (bye = 1)
        // y el bye tiene que caer en otro: el peor clasificado sin bye
        List<Partida> ronda1 = List.of(
                p(1, 1, 1, 3L, Resultado.GANAN_BLANCAS),
                p(1, 2, 4, 2L, Resultado.GANAN_NEGRAS),
                p(1, 3, 5, null, Resultado.BYE));
        RondaGenerada r2 = emparejar(5, ronda1, 2);
        String ultima = mesas(r2).get(2);
        assertEquals("4-bye", ultima); // 3 y 4 tienen 0; el 4 es el de número más alto
    }

    @Test
    void preguntaDelPaso14NoRepiteRivales() {
        List<Partida> jugadas = List.of(
                p(1, 1, 1, 3L, Resultado.GANAN_BLANCAS),
                p(1, 2, 2, 4L, Resultado.GANAN_NEGRAS),
                p(2, 1, 1, 4L, Resultado.GANAN_BLANCAS),
                p(2, 2, 2, 3L, Resultado.TABLAS));
        // Puntos: 1 → 2, 4 → 1, 2 y 3 → ½. Lo "natural" sería 1-4 y 2-3: ¡las dos son revanchas!
        assertEquals(List.of("2-1", "4-3"), mesas(emparejar(4, jugadas, 3)));
    }

    @Test
    void siYaJugaronTodosContraTodosNoSePuedeEmparejar() {
        List<Partida> jugadas = List.of(p(1, 1, 1, 2L, Resultado.TABLAS));
        assertThrows(IllegalStateException.class, () -> emparejar(2, jugadas, 2));
    }

    @Test
    void ningunaRondaRepiteRivalesEnUnTorneoCompleto() {
        // 10 jugadores, 5 rondas, siempre gana el de número menor: nadie debe repetir rival
        List<Partida> jugadas = new ArrayList<>();
        for (int ronda = 1; ronda <= 5; ronda++) {
            RondaGenerada r = emparejar(10, jugadas, ronda);
            for (Emparejamiento e : r.mesas()) {
                Resultado res = e.blancas() < e.negras() ? Resultado.GANAN_BLANCAS : Resultado.GANAN_NEGRAS;
                jugadas.add(p(ronda, e.mesa(), e.blancas(), (long) e.negras(), res));
            }
        }
        Map<Long, HistorialJugador> h = HistorialJugador.calcular(jugadores(10), jugadas, Puntuacion.CLASICA);
        for (HistorialJugador j : h.values()) {
            assertEquals(5, j.colores().size()); // jugó 5 partidas...
        }
        long distintas = jugadas.stream()
                .map(x -> Math.min(x.blancasId(), x.negrasId()) + "-" + Math.max(x.blancasId(), x.negrasId()))
                .distinct().count();
        assertEquals(jugadas.size(), distintas); // ...y ningún cruce se repite
    }
    @Test
    void siLosDosNecesitanElMismoColorSeBuscaOtroRival() {
        // 6 jugadores, todo tablas: después de 2 rondas todos tienen 1 punto
        List<Partida> jugadas = List.of(
                p(1, 1, 1, 6L, Resultado.TABLAS),
                p(1, 2, 4, 2L, Resultado.TABLAS),
                p(1, 3, 3, 5L, Resultado.TABLAS),
                p(2, 1, 1, 5L, Resultado.TABLAS),  // 1: blancas, blancas
                p(2, 2, 4, 3L, Resultado.TABLAS),  // 4: blancas, blancas
                p(2, 3, 2, 6L, Resultado.TABLAS)); // 6: negras, negras
        // Lo natural sería 1-4, pero los dos llevarían blancas por 3ª vez → 1 juega con 2
        assertEquals(List.of("2-1", "6-3", "5-4"), mesas(emparejar(6, jugadas, 3)));
    }
}