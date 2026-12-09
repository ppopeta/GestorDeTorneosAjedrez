package co.fundacion.ajedrez.domain.elo;

import co.fundacion.ajedrez.domain.model.Partida;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Calcula el Elo de todos los jugadores de un torneo a la vez.
 *
 * <p>Reglas (FIDE, con los parámetros de la fundación en {@link EloConfig}):
 * <ul>
 *   <li>Se usa el Elo de AMBOS jugadores al inicio del torneo, no el que van ganando ronda a ronda.</li>
 *   <li>Solo cuentan las partidas jugadas sobre el tablero: byes e incomparecencias no.</li>
 *   <li>El K de cada jugador depende de su Elo al inicio (40 / 20 / 10).</li>
 *   <li>El cambio se redondea una sola vez, al final, y nadie baja del piso (600).</li>
 * </ul>
 */
public final class EloTorneo {

    private EloTorneo() {
    }

    /**
     * @param eloAlInicio Elo de cada jugador al inicio, en el orden en que se quieren los resultados.
     *                    Si un jugador no tiene Elo (null), se usa el Elo inicial de la fundación.
     * @param partidas    todas las partidas del torneo; las pendientes se ignoran
     */
    public static List<CambioElo> calcular(Map<Long, Integer> eloAlInicio, List<Partida> partidas,
                                           EloConfig config) {
        EloCalculator calculadora = new EloCalculator(config);
        KFactorPolicy politicaK = new KFactorPolicy(config);

        List<CambioElo> cambios = new ArrayList<>();
        for (long id : eloAlInicio.keySet()) {
            int antes = elo(eloAlInicio, id, config);
            List<PartidaElo> suyas = new ArrayList<>();
            for (Partida p : partidas) {
                if (p.resultado() == null || !p.resultado().cuentaParaElo()) {
                    continue; // pendiente, bye o incomparecencia
                }
                if (p.blancasId() == id) {
                    suyas.add(new PartidaElo(elo(eloAlInicio, p.negrasId(), config), p.resultado().puntosBlancas()));
                } else if (p.negrasId() != null && p.negrasId() == id) {
                    suyas.add(new PartidaElo(elo(eloAlInicio, p.blancasId(), config), p.resultado().puntosNegras()));
                }
            }
            int k = politicaK.k(antes);
            double puntos = suyas.stream().mapToDouble(PartidaElo::puntos).sum();
            double esperado = calculadora.esperadoTotal(antes, suyas);
            int despues = calculadora.nuevoElo(antes, suyas, k);
            cambios.add(new CambioElo(id, antes, k, suyas.size(), puntos, esperado, despues));
        }
        return cambios;
    }

    private static int elo(Map<Long, Integer> eloAlInicio, long id, EloConfig config) {
        Integer e = eloAlInicio.get(id);
        return e == null ? config.eloInicial() : e;
    }
}