package ar.posada.listing;

import ar.posada.photo.PhotoStorage.StoredPhoto;
import ar.posada.user.UserRepository;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class ListingService {

    static final int MAX_PHOTOS = 10;

    private final PropertyRepository properties;
    private final UserRepository users;

    ListingService(PropertyRepository properties, UserRepository users) {
        this.properties = properties;
        this.users = users;
    }

    @Transactional(readOnly = true)
    List<PropertyResponse> list(Long hostId) {
        return properties.findByHostIdOrderByIdDesc(hostId).stream().map(PropertyResponse::from).toList();
    }

    @Transactional(readOnly = true)
    PropertyResponse get(Long hostId, Long id) {
        return PropertyResponse.from(owned(hostId, id));
    }

    PropertyResponse create(Long hostId, PropertyRequest request) {
        Property property = new Property(users.getReferenceById(hostId));
        property.update(request);
        return save(property);
    }

    PropertyResponse update(Long hostId, Long id, PropertyRequest request) {
        Property property = owned(hostId, id);
        property.update(request);
        return save(property);
    }

    PropertyResponse setPublished(Long hostId, Long id, boolean published) {
        Property property = owned(hostId, id);
        if (published && (property.getRoomTypes().isEmpty() || property.getPhotos().isEmpty())) {
            throw conflict("Para publicar hace falta al menos una habitación y una foto");
        }
        property.setPublished(published);
        return save(property);
    }

    PropertyResponse addRoomType(Long hostId, Long id, RoomTypeRequest request) {
        Property property = owned(hostId, id);
        RoomType roomType = new RoomType(property);
        roomType.update(request);
        property.getRoomTypes().add(roomType);
        return save(property);
    }

    PropertyResponse updateRoomType(Long hostId, Long id, Long roomTypeId, RoomTypeRequest request) {
        Property property = owned(hostId, id);
        roomType(property, roomTypeId).update(request);
        return save(property);
    }

    PropertyResponse removeRoomType(Long hostId, Long id, Long roomTypeId) {
        Property property = owned(hostId, id);
        RoomType roomType = roomType(property, roomTypeId);
        if (property.isPublished() && property.getRoomTypes().size() == 1) {
            throw conflict("Es la única habitación: despublicá antes de quitarla");
        }
        property.getRoomTypes().remove(roomType);
        try {
            return save(property);
        } catch (DataIntegrityViolationException e) {
            // Las reservas apuntan a sus habitaciones, incluso las canceladas.
            throw conflict("Esta habitación tiene reservas y no se puede quitar");
        }
    }

    /** Se consulta antes de subir el archivo, para no guardar lo que se va a rechazar. */
    @Transactional(readOnly = true)
    void checkCanAddPhoto(Long hostId, Long id) {
        requireRoomForPhoto(owned(hostId, id));
    }

    PropertyResponse addPhoto(Long hostId, Long id, StoredPhoto stored) {
        Property property = owned(hostId, id);
        requireRoomForPhoto(property);
        int position = property.getPhotos().stream().mapToInt(Photo::getPosition).max().orElse(0) + 1;
        property.getPhotos().add(new Photo(property, stored.url(), stored.key(), position));
        return save(property);
    }

    /** Devuelve la respuesta y la clave del archivo, que se borra una vez confirmado el cambio. */
    RemovedPhoto removePhoto(Long hostId, Long id, Long photoId) {
        Property property = owned(hostId, id);
        Photo photo = property.getPhotos().stream()
                .filter(candidate -> candidate.getId().equals(photoId))
                .findFirst()
                .orElseThrow(ListingService::notFound);
        if (property.isPublished() && property.getPhotos().size() == 1) {
            throw conflict("Es la única foto: despublicá antes de quitarla");
        }
        property.getPhotos().remove(photo);
        return new RemovedPhoto(save(property), photo.getStorageKey());
    }

    record RemovedPhoto(PropertyResponse property, String storageKey) {
    }

    /** El flush asigna los ids de lo recién agregado antes de armar la respuesta. */
    private PropertyResponse save(Property property) {
        Property saved = properties.save(property);
        properties.flush();
        return PropertyResponse.from(saved);
    }

    private Property owned(Long hostId, Long id) {
        return properties.findByIdAndHostId(id, hostId).orElseThrow(ListingService::notFound);
    }

    private static RoomType roomType(Property property, Long roomTypeId) {
        return property.getRoomTypes().stream()
                .filter(candidate -> candidate.getId().equals(roomTypeId))
                .findFirst()
                .orElseThrow(ListingService::notFound);
    }

    private static void requireRoomForPhoto(Property property) {
        if (property.getPhotos().size() >= MAX_PHOTOS) {
            throw conflict("Cada alojamiento admite hasta " + MAX_PHOTOS + " fotos");
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No encontrado");
    }

    private static ResponseStatusException conflict(String detail) {
        return new ResponseStatusException(HttpStatus.CONFLICT, detail);
    }
}
