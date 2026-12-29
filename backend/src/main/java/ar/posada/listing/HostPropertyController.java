package ar.posada.listing;

import ar.posada.photo.ImageType;
import ar.posada.photo.PhotoStorage;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Publicaciones del anfitrión autenticado. Cada cambio devuelve el alojamiento completo. */
@RestController
@RequestMapping("/api/host/properties")
class HostPropertyController {

    private final ListingService service;
    private final PhotoStorage storage;

    HostPropertyController(ListingService service, PhotoStorage storage) {
        this.service = service;
        this.storage = storage;
    }

    @GetMapping
    List<PropertyResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(hostId(jwt));
    }

    @GetMapping("/{id}")
    PropertyResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.get(hostId(jwt), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PropertyResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PropertyRequest request) {
        return service.create(hostId(jwt), request);
    }

    @PutMapping("/{id}")
    PropertyResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody PropertyRequest request) {
        return service.update(hostId(jwt), id, request);
    }

    @PostMapping("/{id}/publish")
    PropertyResponse publish(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.setPublished(hostId(jwt), id, true);
    }

    @DeleteMapping("/{id}/publish")
    PropertyResponse unpublish(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.setPublished(hostId(jwt), id, false);
    }

    @PostMapping("/{id}/room-types")
    @ResponseStatus(HttpStatus.CREATED)
    PropertyResponse addRoomType(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody RoomTypeRequest request) {
        return service.addRoomType(hostId(jwt), id, request);
    }

    @PutMapping("/{id}/room-types/{roomTypeId}")
    PropertyResponse updateRoomType(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @PathVariable Long roomTypeId, @Valid @RequestBody RoomTypeRequest request) {
        return service.updateRoomType(hostId(jwt), id, roomTypeId, request);
    }

    @DeleteMapping("/{id}/room-types/{roomTypeId}")
    PropertyResponse removeRoomType(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @PathVariable Long roomTypeId) {
        return service.removeRoomType(hostId(jwt), id, roomTypeId);
    }

    /** El archivo se sube fuera de la transacción: puede tardar y no debe ocupar la base. */
    @PostMapping(path = "/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    PropertyResponse addPhoto(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @RequestPart("file") MultipartFile file) throws IOException {
        Long hostId = hostId(jwt);
        service.checkCanAddPhoto(hostId, id);
        byte[] bytes = file.getBytes();
        ImageType type = ImageType.detect(bytes).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Solo se admiten imágenes JPG, PNG o WebP"));
        PhotoStorage.StoredPhoto stored = storage.save(bytes, type);
        try {
            return service.addPhoto(hostId, id, stored);
        } catch (RuntimeException e) {
            storage.delete(stored.key());
            throw e;
        }
    }

    @DeleteMapping("/{id}/photos/{photoId}")
    PropertyResponse removePhoto(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @PathVariable Long photoId) {
        ListingService.RemovedPhoto removed = service.removePhoto(hostId(jwt), id, photoId);
        storage.delete(removed.storageKey());
        return removed.property();
    }

    private static Long hostId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
