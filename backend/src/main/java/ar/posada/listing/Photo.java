package ar.posada.listing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "photo")
class Photo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id")
    private Property property;

    private String url;

    @Column(name = "storage_key")
    private String storageKey;

    private int position;

    protected Photo() {
    }

    Photo(Property property, String url, String storageKey, int position) {
        this.property = property;
        this.url = url;
        this.storageKey = storageKey;
        this.position = position;
    }

    Long getId() {
        return id;
    }

    String getUrl() {
        return url;
    }

    String getStorageKey() {
        return storageKey;
    }

    int getPosition() {
        return position;
    }
}
