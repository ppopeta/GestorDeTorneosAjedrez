package co.fundacion.ajedrez.service;

import java.util.List;

/**
 * Lo que pasó al importar un CSV de jugadores.
 *
 * @param repetidos filas que no se importaron porque el jugador ya existía
 * @param conErrores filas que no se importaron por datos inválidos
 * @param columnasIgnoradas columnas del archivo que la app no conoce (por si escribieron mal un nombre)
 */
public record ResultadoImportacion(
        int importados,
        List<FilaOmitida> repetidos,
        List<FilaOmitida> conErrores,
        List<String> columnasIgnoradas) {

    /**
     * @param fila el número de fila en Excel (el encabezado es la 1)
     * @param nombre el nombre como venía en el archivo, para encontrarla fácil
     */
    public record FilaOmitida(int fila, String nombre, String motivo) {
    }
}
