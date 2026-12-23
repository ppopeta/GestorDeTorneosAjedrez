package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.domain.elo.EloConfig;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.JugadorConRatings;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Rating;
import co.fundacion.ajedrez.repository.JugadorRepository;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/** Casos de uso de jugadores: listar, validar, detectar duplicados (RF-25) y guardar. */
public class JugadorService {

    public static final int ELO_MINIMO = 100;
    public static final int ELO_MAXIMO = 3000;

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final JugadorRepository repo;
    private final Supplier<EloConfig> eloConfig;

    /** Con reglas fijas (lo usan los tests). */
    public JugadorService(JugadorRepository repo, EloConfig eloConfig) {
        this(repo, () -> eloConfig);
    }

    /**
     * Con reglas que se leen cada vez que se necesitan: así un cambio en Configuración vale de
     * inmediato, sin reiniciar la app.
     */
    public JugadorService(JugadorRepository repo, Supplier<EloConfig> eloConfig) {
        this.repo = repo;
        this.eloConfig = eloConfig;
    }

    /** Elo con el que empieza un jugador sin Elo FIDE (1600 por defecto). */
    public int eloInicial() {
        return eloConfig.get().eloInicial();
    }

    /** Modalidades sin Elo indicado reciben el Elo inicial de la fundación. */
    private Map<Modalidad, Integer> completarElos(Map<Modalidad, Integer> elos) {
        Map<Modalidad, Integer> completos = new EnumMap<>(Modalidad.class);
        for (Modalidad m : Modalidad.values()) {
            Integer elo = elos.get(m);
            completos.put(m, elo == null ? eloConfig.get().eloInicial() : elo);
        }
        return completos;
    }

    public List<JugadorConRatings> listarActivos() {
        return repo.listar(true);
    }

    public List<JugadorConRatings> listarTodos() {
        return repo.listar(false);
    }
    /** Un jugador con su Elo en las tres modalidades (vacío si no existe). */
    public Optional<JugadorConRatings> buscar(long id) {
        return repo.buscarPorId(id);
    }

    /**
     * Jugadores que podrían ser la misma persona:
     * <ul>
     *   <li>mismo documento → bloqueante</li>
     *   <li>mismo nombre y apellidos (sin importar tildes ni mayúsculas) y misma fecha de nacimiento,
     *       o alguna de las dos fechas vacía → advertencia</li>
     * </ul>
     */
    public List<PosibleDuplicado> buscarDuplicados(Jugador nuevo) {
        List<PosibleDuplicado> resultado = new ArrayList<>();
        String doc = normalizarDocumento(nuevo.documento());
        String nombre = normalizar(nuevo.nombres()) + "|" + normalizar(nuevo.apellidos());
        for (JugadorConRatings jr : repo.listar(false)) {
            Jugador e = jr.jugador();
            if (nuevo.id() != null && nuevo.id().equals(e.id())) {
                continue;
            }
            if (!doc.isEmpty() && doc.equals(normalizarDocumento(e.documento()))) {
                resultado.add(new PosibleDuplicado(e, "Mismo documento (" + e.documento() + ")", true));
            } else if (nombre.equals(normalizar(e.nombres()) + "|" + normalizar(e.apellidos()))) {
                boolean mismaFecha = nuevo.fechaNacimiento() == null || e.fechaNacimiento() == null
                        || nuevo.fechaNacimiento().equals(e.fechaNacimiento());
                if (mismaFecha) {
                    String detalle = e.fechaNacimiento() == null ? "" : ", nacimiento " + FECHA.format(e.fechaNacimiento());
                    resultado.add(new PosibleDuplicado(e, "Mismo nombre" + detalle, false));
                }
            }
        }
        return resultado;
    }

    /**
     * Crea un jugador. Si tiene Elo FIDE se indica en {@code elosIniciales}; las modalidades vacías (null)
     * empiezan con el Elo inicial de la fundación.
     *
     * @param confirmarDuplicados true si el usuario ya vio las advertencias de duplicado y aceptó guardar
     * @throws ValidacionException si hay datos inválidos o un duplicado bloqueante
     */
    public Jugador crear(Jugador j, Map<Modalidad, Integer> elosIniciales, boolean confirmarDuplicados) {
        validar(j, elosIniciales);
        verificarDuplicados(j, confirmarDuplicados);
        return repo.insertar(limpiar(j), completarElos(elosIniciales));
    }

    /**
     * Actualiza datos personales y, solo en modalidades sin partidas valederas, el Elo inicial.
     */
    public void actualizar(Jugador j, Map<Modalidad, Integer> elosIndicados, boolean confirmarDuplicados) {
        Objects.requireNonNull(j.id(), "El jugador no tiene id");
        validar(j, elosIndicados);
        Map<Modalidad, Integer> elos = completarElos(elosIndicados);
        verificarDuplicados(j, confirmarDuplicados);
        JugadorConRatings actual = repo.buscarPorId(j.id())
                .orElseThrow(() -> new ValidacionException(List.of("El jugador ya no existe")));
        List<String> errores = new ArrayList<>();
        for (Modalidad m : Modalidad.values()) {
            Rating r = actual.rating(m);
            Integer nuevo = elos.get(m);
            if (!Objects.equals(r.elo(), nuevo) && r.partidasJugadas() > 0) {
                errores.add("El Elo " + m.etiqueta().toLowerCase(Locale.ROOT)
                        + " ya se calcula con torneos y no se puede editar a mano.");
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
        repo.actualizar(limpiar(j));
        for (Modalidad m : Modalidad.values()) {
            if (!Objects.equals(actual.elo(m), elos.get(m))) {
                repo.fijarEloInicial(j.id(), m, elos.get(m));
            }
        }
    }

    /** Los clubes ya escritos, para autocompletar. */
    public List<String> clubes() {
        return repo.clubes();
    }

    /** Un jugador sin torneos se puede borrar; con torneos solo se desactiva (su historial se conserva). */
    public boolean sePuedeEliminar(long id) {
        return !repo.tieneTorneos(id);
    }

    /**
     * Borra un jugador que se creó por error (por ejemplo, repetido al importar). Si ya jugó o está
     * inscrito en algún torneo no se puede: se desactiva, para no romper clasificaciones ni el Elo.
     */
    public void eliminar(long id) {
        JugadorConRatings jr = repo.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException(List.of("El jugador ya no existe.")));
        if (repo.tieneTorneos(id)) {
            throw new ValidacionException(List.of(jr.jugador().nombreCompleto()
                    + " ya está en torneos y no se puede eliminar: desactívalo en su lugar."));
        }
        repo.eliminar(id);
    }

    /** Activa o desactiva sin tocar sus otros datos (los inactivos no salen en la lista ni se inscriben). */
    public void cambiarActivo(long id, boolean activo) {
        Jugador j = repo.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException(List.of("El jugador ya no existe."))).jugador();
        repo.actualizar(new Jugador(j.id(), j.nombres(), j.apellidos(), j.documento(), j.fechaNacimiento(), j.sexo(),
                j.club(), j.fideId(), j.telefono(), activo, j.nivel()));
    }

    private void verificarDuplicados(Jugador j, boolean confirmado) {
        List<PosibleDuplicado> dups = buscarDuplicados(j);
        List<String> bloqueantes = dups.stream()
                .filter(PosibleDuplicado::bloqueante)
                .map(d -> d.motivo() + ": " + d.existente().nombreCompleto())
                .toList();
        if (!bloqueantes.isEmpty()) {
            throw new ValidacionException(bloqueantes);
        }
        if (!dups.isEmpty() && !confirmado) {
            throw new ValidacionException(List.of("Hay posibles duplicados sin confirmar"));
        }
    }

    static void validar(Jugador j, Map<Modalidad, Integer> elos) {
        List<String> errores = new ArrayList<>();
        if (j.nombres() == null || j.nombres().isBlank()) {
            errores.add("Los nombres son obligatorios.");
        }
        if (j.apellidos() == null || j.apellidos().isBlank()) {
            errores.add("Los apellidos son obligatorios.");
        }
        if (j.fechaNacimiento() != null) {
            if (j.fechaNacimiento().isAfter(LocalDate.now())) {
                errores.add("La fecha de nacimiento no puede ser futura.");
            } else if (j.fechaNacimiento().isBefore(LocalDate.now().minusYears(110))) {
                errores.add("La fecha de nacimiento no parece válida.");
            }
        }
        for (Map.Entry<Modalidad, Integer> e : elos.entrySet()) {
            Integer elo = e.getValue();
            if (elo != null && (elo < ELO_MINIMO || elo > ELO_MAXIMO)) {
                errores.add("El Elo " + e.getKey().etiqueta().toLowerCase(Locale.ROOT)
                        + " debe estar entre " + ELO_MINIMO + " y " + ELO_MAXIMO + ".");
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
    }

    private static Jugador limpiar(Jugador j) {
        return new Jugador(j.id(), capitalizar(j.nombres()), capitalizar(j.apellidos()),
                j.documento() == null ? null : j.documento().trim(), j.fechaNacimiento(), j.sexo(),
                j.club() == null ? null : j.club().trim(), j.fideId(), j.telefono(), j.activo(),
                j.nivel() == null || j.nivel().isBlank() ? null : j.nivel().trim());
    }

    /** "  maría  JOSÉ " -> "María José" */
    static String capitalizar(String s) {
        String[] partes = s.trim().toLowerCase(Locale.ROOT).split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : partes) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    /** Minúsculas, sin tildes y con espacios simples: "  José  MUÑOZ" -> "jose munoz". */
    static String normalizar(String s) {
        if (s == null) {
            return "";
        }
        String sinTildes = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    private static String normalizarDocumento(String s) {
        return s == null ? "" : s.replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
    }
}
