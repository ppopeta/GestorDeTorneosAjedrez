package co.fundacion.ajedrez.domain.model;

/** Sistema de emparejamiento del torneo. */
public enum SistemaJuego {
    SUIZO("Suizo"),
    DOBLE_SUIZO("Doble suizo"),
    ROUND_ROBIN("Round robin"),
    DOBLE_ROUND_ROBIN("Doble round robin");

    private final String etiqueta;

    SistemaJuego(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public boolean esRoundRobin() {
        return this == ROUND_ROBIN || this == DOBLE_ROUND_ROBIN;
    }

    /**
     * En round robin el número de rondas no se elige: todos juegan contra todos.
     * Con número impar de jugadores se agrega un "descanso", por eso se redondea a par.
     * El doble round robin tiene las MISMAS rondas: la revancha se juega en la misma ronda.
     */
    public int rondasRoundRobin(int jugadores) {
        int n = jugadores % 2 == 0 ? jugadores : jugadores + 1;
        return n - 1;
    }

    /** Partidas que juega cada pareja en una ronda: 2 en los sistemas "doble" (ida y vuelta). */
    public int partidasPorRonda() {
        return this == DOBLE_SUIZO || this == DOBLE_ROUND_ROBIN ? 2 : 1;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}