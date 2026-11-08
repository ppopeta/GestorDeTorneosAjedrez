package co.fundacion.ajedrez.domain.model;

/**
 * Una ronda de un torneo.
 *
 * @param estado EMPAREJADA (generada, se están jugando o registrando resultados) o CERRADA
 */
public record Ronda(long id, long torneoId, int numero, String estado) {

    public boolean cerrada() {
        return "CERRADA".equals(estado);
    }
}