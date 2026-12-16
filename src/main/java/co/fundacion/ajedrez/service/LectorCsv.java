package co.fundacion.ajedrez.service;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lee un archivo CSV como lo guarda Excel: con {@code ;} o {@code ,} como separador, campos entre
 * comillas ({@code "Paz, Ana"}) y en UTF-8 o en la codificación vieja de Windows.
 *
 * <p>Los nombres de las columnas se normalizan para comparar sin importar tildes, mayúsculas ni
 * espacios: "Fecha de nacimiento" → {@code fecha_de_nacimiento}.
 */
public final class LectorCsv {

    /** Una fila de datos. {@code linea} es el número de línea en el archivo (el encabezado es la 1). */
    public record Fila(int linea, Map<String, String> valores) {

        /** El valor de la primera columna que exista entre {@code nombres}, sin espacios; null si está vacío. */
        public String valor(List<String> nombres) {
            for (String n : nombres) {
                String v = valores.get(n);
                if (v != null && !v.isBlank()) {
                    return v.trim();
                }
            }
            return null;
        }

        public boolean vacia() {
            return valores.values().stream().allMatch(String::isBlank);
        }
    }

    /** El archivo leído: los nombres de columna (ya normalizados) y las filas. */
    public record Tabla(List<String> columnas, List<Fila> filas) {
    }

    private LectorCsv() {
    }

    /**
     * Convierte los bytes del archivo en texto. Excel guarda "CSV UTF-8" en UTF-8 (con BOM) y
     * "CSV (delimitado por comas)" en Windows-1252: se prueba UTF-8 y, si no es válido, se usa el otro.
     */
    public static String decodificar(byte[] bytes) {
        String texto;
        try {
            texto = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            texto = new String(bytes, Charset.forName("windows-1252"));
        }
        return texto.startsWith("﻿") ? texto.substring(1) : texto; // quita el BOM
    }

    public static Tabla leer(String texto) {
        List<List<String>> registros = new ArrayList<>();
        List<Integer> lineas = new ArrayList<>();
        char separador = separador(texto);

        List<String> actual = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean entreComillas = false;
        int linea = 1;
        int lineaInicio = 1;
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (entreComillas) {
                if (c == '"' && i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
                    campo.append('"'); // "" dentro de comillas es una comilla
                    i++;
                } else if (c == '"') {
                    entreComillas = false;
                } else {
                    if (c == '\n') {
                        linea++;
                    }
                    campo.append(c);
                }
            } else if (c == '"') {
                entreComillas = true;
            } else if (c == separador) {
                actual.add(campo.toString());
                campo.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < texto.length() && texto.charAt(i + 1) == '\n') {
                    i++;
                }
                actual.add(campo.toString());
                campo.setLength(0);
                registros.add(actual);
                lineas.add(lineaInicio);
                actual = new ArrayList<>();
                linea++;
                lineaInicio = linea;
            } else {
                campo.append(c);
            }
        }
        if (!campo.isEmpty() || !actual.isEmpty()) {
            actual.add(campo.toString());
            registros.add(actual);
            lineas.add(lineaInicio);
        }

        if (registros.isEmpty()) {
            return new Tabla(List.of(), List.of());
        }
        List<String> columnas = registros.get(0).stream().map(LectorCsv::normalizarColumna).toList();
        List<Fila> filas = new ArrayList<>();
        for (int r = 1; r < registros.size(); r++) {
            List<String> campos = registros.get(r);
            Map<String, String> valores = new LinkedHashMap<>();
            for (int c = 0; c < columnas.size(); c++) {
                valores.put(columnas.get(c), c < campos.size() ? campos.get(c) : "");
            }
            filas.add(new Fila(lineas.get(r), valores));
        }
        return new Tabla(columnas, filas);
    }

    /** El separador que más aparece en el encabezado (fuera de comillas): ; , o tabulación. */
    static char separador(String texto) {
        int fin = texto.indexOf('\n');
        String encabezado = fin < 0 ? texto : texto.substring(0, fin);
        int puntoYComa = 0;
        int comas = 0;
        int tabs = 0;
        boolean comillas = false;
        for (char c : encabezado.toCharArray()) {
            if (c == '"') {
                comillas = !comillas;
            } else if (!comillas) {
                switch (c) {
                    case ';' -> puntoYComa++;
                    case ',' -> comas++;
                    case '\t' -> tabs++;
                    default -> { }
                }
            }
        }
        if (tabs > puntoYComa && tabs > comas) {
            return '\t';
        }
        return comas > puntoYComa ? ',' : ';';
    }

    /** " Fecha de Nacimiento " → "fecha_de_nacimiento"; "Teléfono" → "telefono" */
    static String normalizarColumna(String nombre) {
        String sinTildes = Normalizer.normalize(nombre.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
    }
}
