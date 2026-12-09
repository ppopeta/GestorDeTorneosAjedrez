package co.fundacion.ajedrez.web.dto;

import java.util.List;

/**
 * Las opciones que ofrece el formulario de torneo. Salen de los enum de Java para que la interfaz
 * no tenga que repetirlas: si mañana se agrega un desempate, aparece solo.
 */
public record OpcionesTorneoDto(List<Opcion> sistemas, List<Opcion> modalidades, List<Opcion> desempates,
                                int maxRondasSuizo) {

    /**
     * @param roundRobin       solo para sistemas
     * @param porDefecto       solo para sistemas: los desempates sugeridos
     * @param abreviatura      solo para desempates
     */
    public record Opcion(String codigo, String nombre, String abreviatura, boolean roundRobin,
                         List<String> porDefecto) {
    }
}