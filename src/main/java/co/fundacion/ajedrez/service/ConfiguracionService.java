package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.repository.ConfiguracionRepository;
import co.fundacion.ajedrez.repository.JugadorRepository;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Configuración de la app: reglas del Elo, datos del club, niveles y ritmos por defecto. Lo que nunca
 * se ha guardado toma el valor por defecto ({@link EloConfig#porDefecto()}, "Ajedrez Para Todos",
 * niveles A, B y C, ritmos 45+30 / 15+10 / 3+2).
 */
public class ConfiguracionService {

    public static final String NOMBRE_POR_DEFECTO = "Ajedrez Para Todos";
    /** Un logo más grande que esto (en caracteres de la data URL, ~500 KB de imagen) se rechaza. */
    static final int MAX_LOGO = 700_000;

    public static final List<String> NIVELES_POR_DEFECTO = List.of("A", "B", "C");
    public static final Map<Modalidad, String> RITMOS_POR_DEFECTO = Map.of(
            Modalidad.CLASICO, "45+30", Modalidad.RAPIDO, "15+10", Modalidad.BLITZ, "3+2");
    static final int MAX_NIVELES = 20;

    /** Un nivel que se renombra ({@code antes} → {@code nombre}) o se crea ({@code antes} null). */
    public record CambioNivel(String antes, String nombre) {
    }

    private final ConfiguracionRepository repo;
    private final JugadorRepository jugadores; // para renombrar o quitar un nivel a quienes lo tienen

    public ConfiguracionService(ConfiguracionRepository repo) {
        this(repo, null);
    }

    public ConfiguracionService(ConfiguracionRepository repo, JugadorRepository jugadores) {
        this.repo = repo;
        this.jugadores = jugadores;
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
            errores.add("Escribe el nombre del club.");
        } else if (nombre.length() > 80) {
            errores.add("El nombre del club puede tener hasta 80 caracteres.");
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

    // ------------------------------------------------------------- niveles del club

    /** Los niveles del club (A, B, C…), en el orden en que el árbitro los puso. */
    public List<String> niveles() {
        String guardado = repo.leer().get("niveles");
        if (guardado == null) {
            return NIVELES_POR_DEFECTO;
        }
        return guardado.isEmpty() ? List.of() : List.of(guardado.split("\n"));
    }

    /**
     * Guarda la lista completa de niveles. Los que cambian de nombre se cambian también a los jugadores
     * que lo tenían; a los de un nivel que desaparece de la lista se les quita (quedan sin nivel).
     */
    public void guardarNiveles(List<CambioNivel> lista) {
        List<String> errores = new ArrayList<>();
        List<String> nombres = new ArrayList<>();
        for (CambioNivel c : lista) {
            String nombre = c.nombre() == null ? "" : c.nombre().trim();
            if (nombre.isEmpty()) {
                errores.add("Hay un nivel sin nombre.");
            } else if (nombre.length() > 20) {
                errores.add("El nivel «" + nombre + "» es muy largo (hasta 20 caracteres).");
            } else if (nombres.stream().anyMatch(n -> n.equalsIgnoreCase(nombre))) {
                errores.add("El nivel «" + nombre + "» está repetido.");
            }
            nombres.add(nombre);
        }
        if (lista.size() > MAX_NIVELES) {
            errores.add("Puede haber hasta " + MAX_NIVELES + " niveles.");
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores.stream().distinct().toList());
        }
        List<String> anteriores = niveles();
        if (jugadores != null) {
            for (String viejo : anteriores) {
                Optional<CambioNivel> sigue = lista.stream().filter(c -> viejo.equals(c.antes())).findFirst();
                String nuevo = sigue.map(c -> c.nombre().trim()).orElse(null);
                if (!viejo.equals(nuevo)) {
                    jugadores.renombrarNivel(viejo, nuevo);
                }
            }
        }
        repo.guardar(Map.of("niveles", String.join("\n", nombres)));
    }

    // ------------------------------------------------------------- ritmos por defecto

    /** El ritmo que se propone al crear un torneo de cada modalidad. */
    public Map<Modalidad, String> ritmos() {
        Map<String, String> v = repo.leer();
        Map<Modalidad, String> ritmos = new EnumMap<>(Modalidad.class);
        for (Modalidad m : Modalidad.values()) {
            ritmos.put(m, v.getOrDefault("ritmo." + m.name().toLowerCase(), RITMOS_POR_DEFECTO.get(m)));
        }
        return ritmos;
    }

    public void guardarRitmos(Map<Modalidad, String> ritmos) {
        List<String> errores = new ArrayList<>();
        Map<String, String> v = new HashMap<>();
        for (Modalidad m : Modalidad.values()) {
            String r = ritmos.get(m) == null ? "" : ritmos.get(m).trim();
            if (r.isEmpty()) {
                errores.add("Escribe el ritmo de " + m.toString().toLowerCase() + ".");
            } else if (r.length() > 30) {
                errores.add("El ritmo de " + m.toString().toLowerCase() + " es muy largo (hasta 30 caracteres).");
            }
            v.put("ritmo." + m.name().toLowerCase(), r);
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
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
