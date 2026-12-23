package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Sexo;
import co.fundacion.ajedrez.service.ResultadoImportacion.FilaOmitida;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Importa jugadores desde un CSV con las columnas de la plantilla (ver
 * {@code resources/plantillas/plantilla-jugadores.csv}).
 *
 * <p>Reglas acordadas con la fundación:
 * <ul>
 *   <li>Solo {@code nombres} y {@code apellidos} son obligatorios.</li>
 *   <li>Si el jugador ya existe (mismo documento, o mismo nombre y fecha de nacimiento) se salta y se
 *       avisa; no se modifica al que ya estaba. Lo mismo si viene repetido dentro del archivo.</li>
 *   <li>Las filas con errores se saltan y se listan; las buenas se importan igual.</li>
 *   <li>Sin Elo FIDE, cada modalidad empieza con el Elo inicial de la fundación (como al crear a mano).</li>
 * </ul>
 */
public class ImportacionJugadoresService {

    /** Cada dato y los nombres de columna que se aceptan para él (ya normalizados: sin tildes, con _). */
    static final Map<String, List<String>> COLUMNAS = new LinkedHashMap<>();

    static {
        COLUMNAS.put("nombres", List.of("nombres", "nombre"));
        COLUMNAS.put("apellidos", List.of("apellidos", "apellido"));
        COLUMNAS.put("documento", List.of("documento", "cedula", "identificacion", "tarjeta_de_identidad", "doc"));
        COLUMNAS.put("fecha", List.of("fecha_nacimiento", "fecha_de_nacimiento", "nacimiento"));
        COLUMNAS.put("sexo", List.of("sexo", "genero"));
        COLUMNAS.put("club", List.of("club"));
        COLUMNAS.put("nivel", List.of("nivel"));
        COLUMNAS.put("fide", List.of("fide_id", "id_fide", "fide"));
        COLUMNAS.put("telefono", List.of("telefono", "celular"));
        COLUMNAS.put("CLASICO", List.of("elo_fide_clasico", "elo_clasico"));
        COLUMNAS.put("RAPIDO", List.of("elo_fide_rapido", "elo_rapido"));
        COLUMNAS.put("BLITZ", List.of("elo_fide_blitz", "elo_blitz"));
    }

    // 2011-03-14  ·  14/03/2011  ·  14-3-2011  (Excel en español escribe día/mes/año)
    private static final Pattern ISO = Pattern.compile("(\\d{4})-(\\d{1,2})-(\\d{1,2})");
    private static final Pattern DIA_MES_ANIO = Pattern.compile("(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{4})");

    private final JugadorService jugadores;

    public ImportacionJugadoresService(JugadorService jugadores) {
        this.jugadores = jugadores;
    }

    /** La plantilla vacía (solo el encabezado), en UTF-8 con BOM para que Excel muestre bien las tildes. */
    public static byte[] plantilla() {
        try (InputStream in = ImportacionJugadoresService.class.getResourceAsStream("/plantillas/plantilla-jugadores.csv")) {
            if (in == null) {
                throw new IllegalStateException("Falta plantillas/plantilla-jugadores.csv en los recursos");
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public ResultadoImportacion importar(byte[] archivo) {
        LectorCsv.Tabla tabla = LectorCsv.leer(LectorCsv.decodificar(archivo));
        List<String> conocidas = COLUMNAS.values().stream().flatMap(List::stream).toList();
        if (!tabla.columnas().contains("nombres") && !tabla.columnas().contains("nombre")
                || !tabla.columnas().contains("apellidos") && !tabla.columnas().contains("apellido")) {
            throw new ValidacionException(List.of(
                    "El archivo no tiene las columnas «nombres» y «apellidos» en la primera fila. "
                            + "Usa la plantilla de la app."));
        }

        int importados = 0;
        List<FilaOmitida> repetidos = new ArrayList<>();
        List<FilaOmitida> conErrores = new ArrayList<>();
        for (LectorCsv.Fila fila : tabla.filas()) {
            if (fila.vacia()) {
                continue; // Excel a veces deja filas vacías al final
            }
            String nombre = nombreParaMostrar(fila);
            List<String> errores = new ArrayList<>();
            Jugador j = jugador(fila, errores);
            Map<Modalidad, Integer> elos = elos(fila, errores);
            if (!errores.isEmpty()) {
                conErrores.add(new FilaOmitida(fila.linea(), nombre, String.join(" ", errores)));
                continue;
            }
            try {
                JugadorService.validar(j, elos);
            } catch (ValidacionException e) {
                conErrores.add(new FilaOmitida(fila.linea(), nombre, String.join(" ", e.errores())));
                continue;
            }
            List<PosibleDuplicado> dups = jugadores.buscarDuplicados(j);
            if (!dups.isEmpty()) {
                PosibleDuplicado d = dups.get(0);
                repetidos.add(new FilaOmitida(fila.linea(), nombre,
                        "Ya existe " + d.existente().nombreCompleto() + " (" + primeraMinuscula(d.motivo()) + ")."));
                continue;
            }
            jugadores.crear(j, elos, true);
            importados++;
        }
        List<String> ignoradas = tabla.columnas().stream()
                .filter(c -> !c.isEmpty() && !conocidas.contains(c))
                .toList();
        return new ResultadoImportacion(importados, repetidos, conErrores, ignoradas);
    }

    private static Jugador jugador(LectorCsv.Fila f, List<String> errores) {
        return new Jugador(null,
                f.valor(COLUMNAS.get("nombres")),
                f.valor(COLUMNAS.get("apellidos")),
                f.valor(COLUMNAS.get("documento")),
                fecha(f.valor(COLUMNAS.get("fecha")), errores),
                sexo(f.valor(COLUMNAS.get("sexo")), errores),
                f.valor(COLUMNAS.get("club")),
                f.valor(COLUMNAS.get("fide")),
                f.valor(COLUMNAS.get("telefono")),
                true,
                f.valor(COLUMNAS.get("nivel")));
    }

    private static Map<Modalidad, Integer> elos(LectorCsv.Fila f, List<String> errores) {
        Map<Modalidad, Integer> elos = new EnumMap<>(Modalidad.class);
        for (Modalidad m : Modalidad.values()) {
            String texto = f.valor(COLUMNAS.get(m.name()));
            if (texto == null) {
                elos.put(m, null); // → Elo inicial de la fundación
            } else if (texto.matches("\\d{1,4}")) {
                elos.put(m, Integer.parseInt(texto));
            } else {
                errores.add("El Elo " + m.etiqueta().toLowerCase(Locale.ROOT) + " «" + texto + "» no es un número.");
            }
        }
        return elos;
    }

    /** "2011-03-14", "14/03/2011" o "14-3-2011"; null si viene vacía. */
    static LocalDate fecha(String texto, List<String> errores) {
        if (texto == null) {
            return null;
        }
        try {
            Matcher iso = ISO.matcher(texto);
            if (iso.matches()) {
                return LocalDate.of(num(iso, 1), num(iso, 2), num(iso, 3));
            }
            Matcher dma = DIA_MES_ANIO.matcher(texto);
            if (dma.matches()) {
                return LocalDate.of(num(dma, 3), num(dma, 2), num(dma, 1));
            }
        } catch (DateTimeException e) {
            // 31/02/2011: cae al error de abajo
        }
        errores.add("La fecha de nacimiento «" + texto + "» no es válida (usa día/mes/año, por ejemplo 14/03/2011).");
        return null;
    }

    private static int num(Matcher m, int grupo) {
        return Integer.parseInt(m.group(grupo));
    }

    /** F, M, Femenino, Masculino, mujer, hombre (sin importar mayúsculas); null si viene vacío. */
    static Sexo sexo(String texto, List<String> errores) {
        if (texto == null) {
            return null;
        }
        return switch (texto.toLowerCase(Locale.ROOT)) {
            case "f", "femenino", "mujer" -> Sexo.F;
            case "m", "masculino", "hombre" -> Sexo.M;
            default -> {
                errores.add("El sexo «" + texto + "» no es válido (usa F o M).");
                yield null;
            }
        };
    }

    private static String nombreParaMostrar(LectorCsv.Fila f) {
        String nombre = ((f.valor(COLUMNAS.get("nombres")) == null ? "" : f.valor(COLUMNAS.get("nombres"))) + " "
                + (f.valor(COLUMNAS.get("apellidos")) == null ? "" : f.valor(COLUMNAS.get("apellidos")))).trim();
        return nombre.isEmpty() ? "(sin nombre)" : nombre;
    }

    private static String primeraMinuscula(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}
