package co.fundacion.ajedrez.service;

/**
 * Algo que sabe hacer una copia de seguridad. Las pantallas lo llaman en los momentos importantes
 * (al cerrar una ronda, antes de aplicar el Elo) sin depender de cómo se hace la copia.
 *
 * <p>En los tests se usa {@link #NINGUNO}, que no hace nada.
 */
@FunctionalInterface
public interface Respaldador {

    Respaldador NINGUNO = motivo -> { };

    /** @param motivo texto que se ve en la lista de copias ("Cierre de ronda 3 · Abierto Juvenil") */
    void respaldar(String motivo);
}
