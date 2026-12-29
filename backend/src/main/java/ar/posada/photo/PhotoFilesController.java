package ar.posada.photo;

import java.time.Duration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Sirve las fotos guardadas en disco. Son públicas: una etiqueta img no manda el token. */
@RestController
class PhotoFilesController {

    private final PhotoStorage storage;

    PhotoFilesController(PhotoStorage storage) {
        this.storage = storage;
    }

    @GetMapping("/api/photos/{name}")
    ResponseEntity<Resource> photo(@PathVariable String name) {
        if (!(storage instanceof LocalPhotoStorage local)) {
            return ResponseEntity.notFound().build();
        }
        return local.find(name)
                .map(file -> ResponseEntity.ok()
                        .contentType(ImageType.fromExtension(name.substring(name.lastIndexOf('.') + 1))
                                .orElseThrow()
                                .mediaType())
                        // El nombre es único: una foto nunca cambia de contenido.
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                        .<Resource>body(new FileSystemResource(file)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
