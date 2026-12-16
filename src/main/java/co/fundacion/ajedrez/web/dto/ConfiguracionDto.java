package co.fundacion.ajedrez.web.dto;

/** La pantalla Configuración: datos de la fundación y reglas del Elo. */
public record ConfiguracionDto(FundacionDto fundacion, EloDto elo) {

    /** @param logo data URL de la imagen, o null */
    public record FundacionDto(String nombre, String ciudad, String logo) {
    }

    /** Igual a EloConfig: Elo inicial, factores K y desde qué Elo cambian, piso y regla de los 400. */
    public record EloDto(int eloInicial, int kBajo, int kMedio, int kAlto, int umbralMedio, int umbralAlto, int piso,
                         boolean reglaDe400) {
    }
}
