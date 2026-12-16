package co.fundacion.ajedrez.service;

import co.fundacion.ajedrez.infra.Database;
import co.fundacion.ajedrez.infra.DatosException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Copias de seguridad de la base de datos: crearlas, listarlas y restaurar una.
 *
 * <p>Cada copia es un archivo .db completo en la carpeta de copias, con la fecha y el motivo en el
 * nombre ("2026-12-15 17.42.10 - Cierre de ronda 3 · Abierto Juvenil.db"), así también se entiende si
 * alguien abre la carpeta. Se guardan las últimas {@value #MAXIMO}.
 */
public class RespaldoService implements Respaldador {

    static final int MAXIMO = 20;
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm.ss");
    private static final String SEPARADOR = " - ";

    private final Database db;
    private final Path carpeta;

    public RespaldoService(Database db, Path carpeta) {
        this.db = db;
        this.carpeta = carpeta;
    }

    public Path carpeta() {
        return carpeta;
    }

    /**
     * Hace una copia de la base tal como está ahora. Usa {@code VACUUM INTO} de SQLite: copia una foto
     * consistente aunque la base esté en uso, y de paso queda compacta.
     */
    public Respaldo crear(String motivo) {
        LocalDateTime ahora = LocalDateTime.now().withNano(0);
        String archivo = FORMATO.format(ahora) + SEPARADOR + limpiar(motivo) + ".db";
        Path destino = carpeta.resolve(archivo);
        try (Connection con = db.abrir(); Statement st = con.createStatement()) {
            Files.deleteIfExists(destino); // dos copias en el mismo segundo con el mismo motivo
            st.execute("VACUUM INTO '" + destino.toAbsolutePath().toString().replace("'", "''") + "'");
        } catch (SQLException e) {
            throw new DatosException("No se pudo crear la copia de seguridad", e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Respaldo nuevo = leer(destino).orElseThrow();
        borrarLasViejas(nuevo);
        return nuevo;
    }

    /** Para {@link Respaldador}: si la copia falla, la acción que la pidió (cerrar ronda...) sigue igual. */
    @Override
    public void respaldar(String motivo) {
        try {
            crear(motivo);
        } catch (RuntimeException e) {
            System.err.println("No se pudo crear la copia de seguridad (" + motivo + "): " + e.getMessage());
        }
    }

    /** Las copias, de la más reciente a la más antigua. */
    public List<Respaldo> listar() {
        try (Stream<Path> archivos = Files.list(carpeta)) {
            return archivos.map(RespaldoService::leer)
                    .flatMap(Optional::stream)
                    // dos copias del mismo segundo (cerrar ronda y aplicar Elo seguidos): manda la hora del archivo
                    .sorted(Comparator.comparing(Respaldo::fecha).thenComparing(this::modificado).reversed())
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la carpeta de copias", e);
        }
    }

    /**
     * Vuelve la base al estado de una copia. Antes hace una copia de cómo está ahora ("Antes de
     * restaurar"), por si fue un error. Después aplica las migraciones, por si la copia es de una
     * versión anterior de la app.
     */
    public void restaurar(String archivo) {
        Respaldo elegido = listar().stream().filter(r -> r.archivo().equals(archivo)).findFirst()
                .orElseThrow(() -> new ValidacionException(List.of("No existe esa copia de seguridad.")));
        crear("Antes de restaurar " + elegido.fecha().format(DateTimeFormatter.ofPattern("dd-MM HH.mm")));
        Path origen = carpeta.resolve(elegido.archivo());
        try (Connection con = db.abrir(); Statement st = con.createStatement()) {
            // "restore from" es del driver sqlite-jdbc: reemplaza el contenido de la base abierta
            st.executeUpdate("restore from '" + origen.toAbsolutePath().toString().replace("'", "''") + "'");
        } catch (SQLException e) {
            throw new DatosException("No se pudo restaurar la copia", e);
        }
        db.migrar();
    }

    private long modificado(Respaldo r) {
        try {
            return Files.getLastModifiedTime(carpeta.resolve(r.archivo())).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    /** Deja solo las {@value #MAXIMO} más recientes (la que se acaba de crear nunca se borra). */
    private void borrarLasViejas(Respaldo nueva) {
        List<Respaldo> otras = listar().stream().filter(r -> !r.archivo().equals(nueva.archivo())).toList();
        for (Respaldo viejo : otras.subList(Math.min(MAXIMO - 1, otras.size()), otras.size())) {
            try {
                Files.deleteIfExists(carpeta.resolve(viejo.archivo()));
            } catch (IOException e) {
                System.err.println("No se pudo borrar la copia vieja " + viejo.archivo());
            }
        }
    }

    /** "2026-12-15 17.42.10 - Cierre de ronda 3.db" → Respaldo; cualquier otro archivo se ignora. */
    private static Optional<Respaldo> leer(Path p) {
        String nombre = p.getFileName().toString();
        int corte = nombre.indexOf(SEPARADOR);
        if (!nombre.endsWith(".db") || corte < 0) {
            return Optional.empty();
        }
        try {
            LocalDateTime fecha = LocalDateTime.parse(nombre.substring(0, corte), FORMATO);
            String motivo = nombre.substring(corte + SEPARADOR.length(), nombre.length() - 3);
            return Optional.of(new Respaldo(nombre, fecha, motivo, Files.size(p)));
        } catch (DateTimeParseException | IOException e) {
            return Optional.empty();
        }
    }

    /** Quita lo que Windows no acepta en un nombre de archivo y lo acorta. */
    private static String limpiar(String motivo) {
        String limpio = (motivo == null ? "Copia" : motivo).replaceAll("[\\\\/:*?\"<>|]", "").trim();
        if (limpio.isEmpty()) {
            limpio = "Copia";
        }
        return limpio.length() > 80 ? limpio.substring(0, 80).trim() : limpio;
    }
}
