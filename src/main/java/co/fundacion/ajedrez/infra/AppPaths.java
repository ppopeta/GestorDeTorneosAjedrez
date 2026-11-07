package co.fundacion.ajedrez.infra;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Ubicación de los datos del programa.
 *
 * <ul>
 *   <li>Windows: {@code %APPDATA%\AjedrezFundacion}</li>
 *   <li>Linux / macOS: {@code ~/.ajedrez-fundacion}</li>
 *   <li>Se puede cambiar con {@code -Dajedrez.home=/otra/ruta} (útil en pruebas).</li>
 * </ul>
 *
 * Los datos nunca van en la carpeta de instalación: en Windows "Program Files" es de solo lectura.
 */
public final class AppPaths {

    private final Path base;

    private AppPaths(Path base) {
        this.base = base;
    }

    public static AppPaths desdeSistema() {
        String override = System.getProperty("ajedrez.home");
        if (override != null && !override.isBlank()) {
            return new AppPaths(Path.of(override));
        }
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            return new AppPaths(Path.of(appData, "AjedrezFundacion"));
        }
        return new AppPaths(Path.of(System.getProperty("user.home"), ".ajedrez-fundacion"));
    }

    public static AppPaths en(Path base) {
        return new AppPaths(base);
    }

    public Path base() {
        return crear(base);
    }

    public Path baseDeDatos() {
        return base().resolve("ajedrez.db");
    }

    public Path respaldos() {
        return crear(base.resolve("backups"));
    }

    public Path logs() {
        return crear(base.resolve("logs"));
    }

    private static Path crear(Path dir) {
        try {
            return Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo crear la carpeta " + dir, e);
        }
    }
}
