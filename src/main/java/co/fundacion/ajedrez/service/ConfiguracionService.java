package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.repository.ConfiguracionRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuración de la app: reglas del Elo y datos de la fundación. Lo que nunca se ha guardado
 * toma el valor por defecto ({@link EloConfig#porDefecto()}, "Ajedrez Para Todos").
 */
public class ConfiguracionService {

    public static final String NOMBRE_POR_DEFECTO = "Ajedrez Para Todos";
    /** Un logo más grande que esto (en caracteres de la data URL, ~500 KB de imagen) se rechaza. */
    static final int MAX_LOGO = 700_000;

    private final ConfiguracionRepository repo;

    public ConfiguracionService(ConfiguracionRepository repo) {
        this.repo = repo;
    }

    // ------------------------------------------------------------- Elo

    /** Las reglas del Elo vigentes. Se lee cada vez: los servicios la piden con un Supplier. */
    public EloConfig eloConfig() {
        Map<String, String> v = repo.leer();
        EloConfig d = EloConfig.porDefecto();
        return new EloConfig(
                entero(v, "elo.inicial", d.eloInicial()),
                entero(v, "elo.k_bajo", d.kBajo()),
                entero(v, "elo.k_medio", d.kMedio()),
                entero(v, "elo.k_alto", d.kAlto()),
                entero(v, "elo.umbral_medio", d.umbralMedio()),
                entero(v, "elo.umbral_alto", d.umbralAlto()),
                entero(v, "elo.piso", d.piso()),
                Boolean.parseBoolean(v.getOrDefault("elo.regla_400", String.valueOf(d.reglaDe400()))));
    }

    /** Valida y guarda las reglas del Elo. Valen desde el próximo cálculo. */
    public void guardarElo(EloConfig c) {
        List<String> errores = new ArrayList<>();
        if (c.eloInicial() < 100 || c.eloInicial() > 3000) {
            errores.add("El Elo inicial debe estar entre 100 y 3000.");
        }
        for (int k : List.of(c.kBajo(), c.kMedio(), c.kAlto())) {
            if (k < 1 || k > 100) {
                errores.add("Los factores K deben estar entre 1 y 100.");
                break;
            }
        }
        if (c.umbralMedio() >= c.umbralAlto()) {
            errores.add("El Elo donde empieza el K medio debe ser menor que donde empieza el K alto.");
        }
        if (c.piso() < 100 || c.piso() >= c.eloInicial()) {
            errores.add("El piso debe ser de al menos 100 y menor que el Elo inicial.");
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
        Map<String, String> v = new HashMap<>();
        v.put("elo.inicial", String.valueOf(c.eloInicial()));
        v.put("elo.k_bajo", String.valueOf(c.kBajo()));
        v.put("elo.k_medio", String.valueOf(c.kMedio()));
        v.put("elo.k_alto", String.valueOf(c.kAlto()));
        v.put("elo.umbral_medio", String.valueOf(c.umbralMedio()));
        v.put("elo.umbral_alto", String.valueOf(c.umbralAlto()));
        v.put("elo.piso", String.valueOf(c.piso()));
        v.put("elo.regla_400", String.valueOf(c.reglaDe400()));
        repo.guardar(v);
    }

    // ------------------------------------------------------------- fundación

    public DatosFundacion fundacion() {
        Map<String, String> v = repo.leer();
        return new DatosFundacion(v.getOrDefault("fundacion.nombre", NOMBRE_POR_DEFECTO),
                v.get("fundacion.ciudad"), v.get("fundacion.logo"));
    }

    /** Valida y guarda nombre, ciudad y logo (logo null = quitarlo). */
    public void guardarFundacion(DatosFundacion d) {
        String nombre = d.nombre() == null ? "" : d.nombre().trim();
        String ciudad = d.ciudad() == null || d.ciudad().isBlank() ? null : d.ciudad().trim();
        String logo = d.logo() == null || d.logo().isBlank() ? null : d.logo();
        List<String> errores = new ArrayList<>();
        if (nombre.isEmpty()) {
            errores.add("Escribe el nombre de la fundación.");
        } else if (nombre.length() > 80) {
            errores.add("El nombre de la fundación puede tener hasta 80 caracteres.");
        }
        if (logo != null && !logo.startsWith("data:image/")) {
            errores.add("El logo debe ser una imagen (PNG, JPG o SVG).");
        } else if (logo != null && logo.length() > MAX_LOGO) {
            errores.add("El logo es muy grande: usa una imagen de menos de 500 KB.");
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
        Map<String, String> v = new HashMap<>();
        v.put("fundacion.nombre", nombre);
        v.put("fundacion.ciudad", ciudad);
        v.put("fundacion.logo", logo);
        repo.guardar(v);
    }

    private static int entero(Map<String, String> v, String clave, int porDefecto) {
        try {
            return v.containsKey(clave) ? Integer.parseInt(v.get(clave)) : porDefecto;
        } catch (NumberFormatException e) {
            return porDefecto; // un valor dañado no debe tumbar la app
        }
    }
}
