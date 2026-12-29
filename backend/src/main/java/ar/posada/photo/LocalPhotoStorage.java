package ar.posada.photo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.LoggerFactory;

/** Guarda en disco. Es lo que se usa en desarrollo, sin cuentas externas. */
class LocalPhotoStorage implements PhotoStorage {

    /** Solo nombres generados acá: nada de rutas que salgan de la carpeta. */
    private static final Pattern NAME = Pattern.compile("[0-9a-f-]{36}\\.(jpg|png|webp)");

    private final Path directory;

    LocalPhotoStorage(Path directory) {
        this.directory = directory;
    }

    @Override
    public StoredPhoto save(byte[] bytes, ImageType type) {
        String name = UUID.randomUUID() + "." + type.extension();
        try {
            Files.createDirectories(directory);
            Files.write(directory.resolve(name), bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new StoredPhoto("/api/photos/" + name, name);
    }

    @Override
    public void delete(String key) {
        find(key).ifPresent(file -> {
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                // El registro ya no existe; un archivo huérfano no justifica fallar.
                LoggerFactory.getLogger(LocalPhotoStorage.class).warn("No se pudo borrar {}", key, e);
            }
        });
    }

    Optional<Path> find(String name) {
        if (!NAME.matcher(name).matches()) {
            return Optional.empty();
        }
        Path file = directory.resolve(name);
        return Files.isRegularFile(file) ? Optional.of(file) : Optional.empty();
    }
}
