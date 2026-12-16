package co.fundacion.ajedrez.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class LectorCsvTest {

    @Test
    void leeConPuntoYComaYNormalizaLasColumnas() {
        LectorCsv.Tabla t = LectorCsv.leer("Nombres;Apellidos;Fecha de Nacimiento\r\nAna;Paz;14/03/2011\r\n");

        assertEquals(List.of("nombres", "apellidos", "fecha_de_nacimiento"), t.columnas());
        assertEquals(1, t.filas().size());
        assertEquals("14/03/2011", t.filas().get(0).valores().get("fecha_de_nacimiento"));
        assertEquals(2, t.filas().get(0).linea());
    }

    @Test
    void detectaComasYRespetaLasComillas() {
        LectorCsv.Tabla t = LectorCsv.leer("nombres,apellidos,club\nAna,Paz,\"Club \"\"Peón\"\", Popayán\"\n");

        assertEquals("Club \"Peón\", Popayán", t.filas().get(0).valores().get("club"));
    }

    @Test
    void unSaltoDeLineaEntreComillasNoParteLaFila() {
        LectorCsv.Tabla t = LectorCsv.leer("nombres;club\n\"Ana\";\"Liga\ndel Cauca\"\nBeto;X\n");

        assertEquals(2, t.filas().size());
        assertEquals(4, t.filas().get(1).linea()); // Beto está en la línea 4 del archivo
    }

    @Test
    void filasCortasQuedanConCamposVacios() {
        LectorCsv.Fila f = LectorCsv.leer("nombres;apellidos;club\nAna;Paz\n").filas().get(0);

        assertEquals("", f.valores().get("club"));
        assertEquals(null, f.valor(List.of("club")));
    }

    @Test
    void entiendeUtf8ConBomYAnsiDeExcel() {
        byte[] utf8 = "﻿nombres\nJosé".getBytes(StandardCharsets.UTF_8);
        byte[] ansi = "nombres\nJosé".getBytes(Charset.forName("windows-1252"));

        assertEquals("nombres\nJosé", LectorCsv.decodificar(utf8));
        assertEquals("nombres\nJosé", LectorCsv.decodificar(ansi));
    }
}
