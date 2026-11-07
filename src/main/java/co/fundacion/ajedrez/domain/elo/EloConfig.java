package co.fundacion.ajedrez.domain.elo;

/**
 * Parámetros del Elo de la fundación. Los valores por defecto siguen el reglamento FIDE vigente desde
 * marzo de 2024, salvo el piso (FIDE usa 1400; para niños principiantes la fundación usa uno más bajo).
 * Se podrán cambiar desde la pantalla de Configuración.
 *
 * @param kNuevo                 K para jugadores con menos de {@code partidasNuevo} partidas, o juveniles
 * @param kGeneral               K para el resto con Elo máximo menor a {@code umbralElite}
 * @param kElite                 K para quien alguna vez llegó a {@code umbralElite}
 * @param partidasNuevo          partidas con rating por debajo de las cuales se usa {@code kNuevo}
 * @param edadJuvenil            menores de esta edad usan {@code kNuevo} mientras su Elo sea menor a {@code eloTopeJuvenil}
 * @param eloTopeJuvenil         Elo a partir del cual un juvenil deja de usar {@code kNuevo}
 * @param umbralElite            Elo que activa {@code kElite}
 * @param piso                   nadie baja de este Elo
 * @param partidasRatingInicial  partidas contra rivales con rating necesarias para obtener el primer Elo
 * @param ratingInicialMaximo    tope del Elo inicial
 * @param reglaDe400             si true, diferencias mayores a 400 se cuentan como 400
 */
public record EloConfig(
        int kNuevo,
        int kGeneral,
        int kElite,
        int partidasNuevo,
        int edadJuvenil,
        int eloTopeJuvenil,
        int umbralElite,
        int piso,
        int partidasRatingInicial,
        int ratingInicialMaximo,
        boolean reglaDe400) {

    public static EloConfig porDefecto() {
        return new EloConfig(40, 20, 10, 30, 18, 2300, 2400, 600, 5, 2200, true);
    }
}
