package co.fundacion.ajedrez.domain.model;

import java.time.LocalDate;
import java.time.Period;

/**
 * Datos personales de un jugador. El Elo va aparte, en {@link Rating}, uno por modalidad.
 *
 * @param id    null mientras no se ha guardado
 * @param nivel A, B, C… (los niveles los define el club en Configuración); null = sin nivel
 */
public record Jugador(
        Long id,
        String nombres,
        String apellidos,
        String documento,
        LocalDate fechaNacimiento,
        Sexo sexo,
        String club,
        String fideId,
        String telefono,
        boolean activo,
        String nivel) {

    /** Sin nivel (lo usan los tests y donde el nivel no importa). */
    public Jugador(Long id, String nombres, String apellidos, String documento, LocalDate fechaNacimiento, Sexo sexo,
                   String club, String fideId, String telefono, boolean activo) {
        this(id, nombres, apellidos, documento, fechaNacimiento, sexo, club, fideId, telefono, activo, null);
    }

    public String nombreCompleto() {
        return nombres + " " + apellidos;
    }

    public Categoria categoria() {
        return Categoria.de(fechaNacimiento);
    }

    /** Edad hoy, o null si no hay fecha de nacimiento. */
    public Integer edad() {
        return fechaNacimiento == null ? null : Period.between(fechaNacimiento, LocalDate.now()).getYears();
    }

    public Jugador conId(Long nuevoId) {
        return new Jugador(nuevoId, nombres, apellidos, documento, fechaNacimiento, sexo, club, fideId, telefono, activo, nivel);
    }
}
