package ar.posada.listing;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class FavoriteService {

    private final PropertyRepository properties;
    private final CatalogService catalog;

    FavoriteService(PropertyRepository properties, CatalogService catalog) {
        this.properties = properties;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    List<SearchResponse.Card> list(Long userId) {
        return catalog.cards(properties.favoriteIds(userId));
    }

    void add(Long userId, Long propertyId) {
        if (properties.findByIdAndPublishedTrue(propertyId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No encontrado");
        }
        properties.addFavorite(userId, propertyId);
    }

    void remove(Long userId, Long propertyId) {
        properties.removeFavorite(userId, propertyId);
    }
}
