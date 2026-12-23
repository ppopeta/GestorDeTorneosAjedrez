package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * La pantalla Configuración: datos del club, reglas del Elo, niveles del club y ritmos por defecto.
 *
 * @param niveles los niveles (A, B, C…) en el orden del árbitro
 */
public record ConfiguracionDto(FundacionDto fundacion, EloDto elo, List<String> niveles, RitmosDto ritmos) {

    /** El ritmo que se propone al crear un torneo de cada modalidad ("45+30"…). */
    public record RitmosDto(String clasico, String rapido, String blitz) {
    }

    /**
     * Un nivel en la lista que se guarda.
     *
     * @param antes  el nombre que tenía (null si es nuevo): si cambió, se cambia a sus jugadores
     */
    public record NivelDto(String antes, String nombre) {
    }

    /** @param logo data URL de la imagen, o null */
    public record FundacionDto(String nombre, String ciudad, String logo) {
    }

    /** Igual a EloConfig: Elo inicial, factores K y desde qué Elo cambian, piso y regla de los 400. */
    public record EloDto(int eloInicial, int kBajo, int kMedio, int kAlto, int umbralMedio, int umbralAlto, int piso,
                         boolean reglaDe400) {
    }
}
