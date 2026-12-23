package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * La ficha de un jugador: datos, Elo por modalidad e historial de torneos.
 *
 * @param sePuedeEliminar true si nunca ha estado en un torneo (si no, solo se puede desactivar)
 */
public record JugadorDetalleDto(long id, String nombres, String apellidos, String nombre, String documento,
                                String fechaNacimiento, Integer edad, String sexo, String club, String fideId,
                                String telefono, boolean activo, String categoria, String nivel,
                                List<RatingDto> ratings,
                                List<HistorialDto> historial, boolean sePuedeEliminar) {

    /** @param modalidadCodigo CLASICO, RAPIDO, BLITZ; elo null = sin rating */
    public record RatingDto(String modalidadCodigo, String modalidad, Integer elo, int partidas, Integer eloMaximo) {
    }

    /** Un torneo en el que se le aplicó Elo. Del más reciente al más antiguo. */
    public record HistorialDto(long torneoId, String torneo, String modalidadCodigo, String fecha, Integer eloAntes,
                               int eloDespues, int variacion, int partidas, double puntos) {
    }
}