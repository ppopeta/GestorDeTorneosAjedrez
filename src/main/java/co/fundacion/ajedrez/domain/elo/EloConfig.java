package co.fundacion.ajedrez.domain.elo;

/**
 * Parámetros del Elo de la fundación (definidos por la fundación, noviembre 2026).
 *
 * <ul>
 *   <li>Elo inicial: {@code eloInicial} (1600), salvo que el jugador tenga Elo FIDE registrado.</li>
 *   <li>K = {@code kBajo} (40) con Elo menor a {@code umbralMedio} (1800).</li>
 *   <li>K = {@code kMedio} (20) con Elo desde {@code umbralMedio} hasta antes de {@code umbralAlto} (2000).</li>
 *   <li>K = {@code kAlto} (10) con Elo de {@code umbralAlto} en adelante.</li>
 * </ul>
 *
 * Se podrán cambiar desde la pantalla de Configuración.
 *
 * @param eloInicial  Elo con el que empieza un jugador sin Elo FIDE
 * @param kBajo       K por debajo de {@code umbralMedio}
 * @param kMedio      K entre {@code umbralMedio} y {@code umbralAlto}
 * @param kAlto       K desde {@code umbralAlto}
 * @param umbralMedio Elo a partir del cual se usa {@code kMedio}
 * @param umbralAlto  Elo a partir del cual se usa {@code kAlto}
 * @param piso        nadie baja de este Elo
 * @param reglaDe400  si true, diferencias mayores a 400 se cuentan como 400
 */
public record EloConfig(
        int eloInicial,
        int kBajo,
        int kMedio,
        int kAlto,
        int umbralMedio,
        int umbralAlto,
        int piso,
        boolean reglaDe400) {

    public EloConfig {
        if (umbralMedio >= umbralAlto) {
            throw new IllegalArgumentException("umbralMedio debe ser menor que umbralAlto");
        }
    }

    public static EloConfig porDefecto() {
        return new EloConfig(1600, 40, 20, 10, 1800, 2000, 600, true);
    }
}
