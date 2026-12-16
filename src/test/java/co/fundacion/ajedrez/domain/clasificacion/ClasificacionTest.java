package co.fundacion.ajedrez.domain.clasificacion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import co.fundacion.ajedrez.domain.model.Desempate;
import co.fundacion.ajedrez.domain.model.Partida;
import co.fundacion.ajedrez.domain.model.Puntuacion;
import co.fundacion.ajedrez.domain.model.Resultado;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClasificacionTest {

    // Jugadores del ejemplo en papel: A=1, B=2, C=3, D=4, E=5, F=6
    private static final long A = 1, B = 2, C = 3, D = 4, E = 5, F = 6;
    private static final List<Long> SEIS = List.of(A, B, C, D, E, F);
    private static final List<Desempate> SUIZO = List.of(
            Desempate.BUCHHOLZ_C1, Desempate.BUCHHOLZ, Desempate.SONNEBORN_BERGER, Desempate.PROGRESIVO);

    private static Partida p(int ronda, int mesa, long blancas, Long negras, Resultado r) {
        return new Partida(ronda * 100L + mesa, ronda, ronda, mesa, 1, blancas, negras, r);
    }

    /** El suizo de 6 jugadores y 3 rondas del ejemplo en papel. */
    private static final List<Partida> EJEMPLO = List.of(
            p(1, 1, A, D, Resultado.GANAN_BLANCAS),
            p(1, 2, B, E, Resultado.TABLAS),
            p(1, 3, C, F, Resultado.GANAN_NEGRAS),
            p(2, 1, A, F, Resultado.TABLAS),
            p(2, 2, B, D, Resultado.GANAN_BLANCAS),
            p(2, 3, E, C, Resultado.GANAN_BLANCAS),
            p(3, 1, A, B, Resultado.GANAN_NEGRAS),
            p(3, 2, F, E, Resultado.GANAN_BLANCAS),
            p(3, 3, C, D, Resultado.GANAN_BLANCAS));

    private static List<Long> orden(List<FilaClasificacion> filas) {
        return filas.stream().map(FilaClasificacion::jugadorId).toList();
    }

    private static FilaClasificacion fila(List<FilaClasificacion> filas, long id) {
        return filas.stream().filter(f -> f.jugadorId() == id).findFirst().orElseThrow();
    }

    @Test
    void ejemploEnPapelOrdenFinal() {
        List<FilaClasificacion> t = Clasificacion.calcular(SEIS, EJEMPLO, Puntuacion.CLASICA, SUIZO);
        assertEquals(List.of(F, B, E, A, C, D), orden(t));
        assertEquals(List.of(1, 2, 3, 4, 5, 6), t.stream().map(FilaClasificacion::posicion).toList());
    }

    @Test
    void ejemploEnPapelBuchholz() {
        List<FilaClasificacion> t = Clasificacion.calcular(SEIS, EJEMPLO, Puntuacion.CLASICA, SUIZO);
        assertEquals(3.0, fila(t, B).desempate(Desempate.BUCHHOLZ));
        assertEquals(4.0, fila(t, F).desempate(Desempate.BUCHHOLZ));
        assertEquals(3.0, fila(t, B).desempate(Desempate.BUCHHOLZ_C1)); // empatan en Bu-1...
        assertEquals(3.0, fila(t, F).desempate(Desempate.BUCHHOLZ_C1)); // ...y decide el Bu
        assertEquals(5.0, fila(t, D).desempate(Desempate.BUCHHOLZ));
        assertEquals(4.0, fila(t, D).desempate(Desempate.BUCHHOLZ_C1));
    }

    @Test
    void ejemploEnPapelSonnebornBergerYProgresivo() {
        List<FilaClasificacion> t = Clasificacion.calcular(SEIS, EJEMPLO, Puntuacion.CLASICA, SUIZO);
        // El ejercicio: B = tablas con E (1½ / 2) + gana a D (0) + gana a A (1½) = 2¼
        assertEquals(2.25, fila(t, B).desempate(Desempate.SONNEBORN_BERGER));
        // F = gana a C (1) + tablas con A (1½ / 2) + gana a E (1½) = 3¼
        assertEquals(3.25, fila(t, F).desempate(Desempate.SONNEBORN_BERGER));
        assertEquals(5.0, fila(t, F).desempate(Desempate.PROGRESIVO));   // 1 + 1½ + 2½
        assertEquals(4.5, fila(t, B).desempate(Desempate.PROGRESIVO));   // ½ + 1½ + 2½
        assertEquals(2.0, fila(t, B).desempate(Desempate.VICTORIAS));
    }

    @Test
    void conPuntuacionInfantilLosPuntosCambianPeroElOrdenNo() {
        List<FilaClasificacion> clasica = Clasificacion.calcular(SEIS, EJEMPLO, Puntuacion.CLASICA, SUIZO);
        List<FilaClasificacion> infantil = Clasificacion.calcular(SEIS, EJEMPLO, Puntuacion.INFANTIL, SUIZO);
        assertEquals(orden(clasica), orden(infantil));
        assertEquals(8.0, fila(infantil, F).puntos());          // gana 3 + tablas 2 + gana 3
        assertEquals(2.5, fila(infantil, F).puntosClasicos());
        assertEquals(4.0, fila(infantil, F).desempate(Desempate.BUCHHOLZ)); // desempates en clásicos
    }

    @Test
    void encuentroDirectoEntreLosEmpatados() {
        // Round robin de 4: 1 y 2 empatan con 2 puntos, y el 1 le ganó al 2
        List<Partida> rr = List.of(
                p(1, 1, 1, 2L, Resultado.GANAN_BLANCAS),
                p(1, 2, 3, 4L, Resultado.TABLAS),
                p(2, 1, 1, 3L, Resultado.GANAN_NEGRAS),
                p(2, 2, 2, 4L, Resultado.GANAN_BLANCAS),
                p(3, 1, 1, 4L, Resultado.GANAN_BLANCAS),
                p(3, 2, 2, 3L, Resultado.GANAN_BLANCAS));
        List<FilaClasificacion> t = Clasificacion.calcular(List.of(1L, 2L, 3L, 4L), rr, Puntuacion.CLASICA,
                List.of(Desempate.ENCUENTRO_DIRECTO, Desempate.SONNEBORN_BERGER));
        assertEquals(List.of(1L, 2L, 3L, 4L), orden(t));
        assertEquals(1.0, fila(t, 1).desempate(Desempate.ENCUENTRO_DIRECTO));
        assertEquals(0.0, fila(t, 2).desempate(Desempate.ENCUENTRO_DIRECTO));
    }

    @Test
    void siEmpatanEnTodoCompartenPosicion() {
        // Dos jugadores, dos partidas en tablas: empatan en todo
        List<Partida> partidas = List.of(
                p(1, 1, 1, 2L, Resultado.TABLAS),
                p(2, 1, 2, 1L, Resultado.TABLAS));
        List<FilaClasificacion> t = Clasificacion.calcular(List.of(1L, 2L), partidas, Puntuacion.CLASICA, SUIZO);
        assertEquals(1, t.get(0).posicion());
        assertEquals(1, t.get(1).posicion());
        assertEquals(1L, t.get(0).jugadorId()); // a igualdad total, primero el número de salida menor
    }

    @Test
    void elByeSumaPuntosPeroNoBuchholz() {
        List<Partida> partidas = List.of(
                p(1, 1, 1, 2L, Resultado.GANAN_BLANCAS),
                p(1, 2, 3, null, Resultado.BYE));
        List<FilaClasificacion> t = Clasificacion.calcular(List.of(1L, 2L, 3L), partidas, Puntuacion.CLASICA, SUIZO);
        FilaClasificacion tres = fila(t, 3);
        assertEquals(1.0, tres.puntos());
        assertEquals(0.0, tres.desempate(Desempate.BUCHHOLZ));
        assertEquals(1.0, tres.desempate(Desempate.PROGRESIVO));
        // 1 y 3 tienen 1 punto y empatan en todos los desempates (el rival del 1 hizo 0): comparten el 1.º
        assertEquals(1, fila(t, 1).posicion());
        assertEquals(1, tres.posicion());
    }
}