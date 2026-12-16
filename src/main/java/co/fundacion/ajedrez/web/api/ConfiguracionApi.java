package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.service.ConfiguracionService;
import co.fundacion.ajedrez.service.DatosFundacion;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.ConfiguracionDto;
import co.fundacion.ajedrez.web.dto.ConfiguracionDto.EloDto;
import co.fundacion.ajedrez.web.dto.ConfiguracionDto.FundacionDto;
import java.util.List;

/** La pantalla Configuración. Cada guardado devuelve la configuración completa ya actualizada. */
public class ConfiguracionApi {

    private final ConfiguracionService configuracion;

    public ConfiguracionApi(ConfiguracionService configuracion) {
        this.configuracion = configuracion;
    }

    /** GET /api/configuracion */
    public ConfiguracionDto leer() {
        DatosFundacion f = configuracion.fundacion();
        EloConfig e = configuracion.eloConfig();
        return new ConfiguracionDto(new FundacionDto(f.nombre(), f.ciudad(), f.logo()),
                new EloDto(e.eloInicial(), e.kBajo(), e.kMedio(), e.kAlto(), e.umbralMedio(), e.umbralAlto(),
                        e.piso(), e.reglaDe400()));
    }

    /** PUT /api/configuracion/elo */
    public ConfiguracionDto guardarElo(EloDto e) {
        EloConfig config;
        try {
            config = new EloConfig(e.eloInicial(), e.kBajo(), e.kMedio(), e.kAlto(), e.umbralMedio(),
                    e.umbralAlto(), e.piso(), e.reglaDe400());
        } catch (IllegalArgumentException ex) {
            // EloConfig no acepta umbralMedio >= umbralAlto: se dice en palabras del usuario
            throw new ValidacionException(List.of(
                    "El Elo donde empieza el K medio debe ser menor que donde empieza el K alto."));
        }
        configuracion.guardarElo(config);
        return leer();
    }

    /** PUT /api/configuracion/fundacion */
    public ConfiguracionDto guardarFundacion(FundacionDto f) {
        configuracion.guardarFundacion(new DatosFundacion(f.nombre(), f.ciudad(), f.logo()));
        return leer();
    }
}
