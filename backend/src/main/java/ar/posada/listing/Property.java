package ar.posada.listing;

import ar.posada.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "property")
class Property {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "host_id")
    private User host;

    private String name;

    @Enumerated(EnumType.STRING)
    private PropertyType type;

    private String description;
    private String city;
    private String province;
    private String address;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private boolean published;

    @Column(name = "created_at")
    private Instant createdAt;

    @ElementCollection
    @CollectionTable(name = "property_amenity", joinColumns = @JoinColumn(name = "property_id"))
    @Column(name = "amenity")
    @Enumerated(EnumType.STRING)
    private Set<Amenity> amenities = EnumSet.noneOf(Amenity.class);

    @OneToMany(mappedBy = "property", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<RoomType> roomTypes = new ArrayList<>();

    @OneToMany(mappedBy = "property", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position, id")
    private List<Photo> photos = new ArrayList<>();

    protected Property() {
    }

    Property(User host) {
        this.host = host;
        this.createdAt = Instant.now();
    }

    void update(PropertyRequest request) {
        name = request.name();
        type = request.type();
        description = request.description();
        city = request.city();
        province = request.province();
        address = request.address();
        locate(request.latitude(), request.longitude());
        amenities.clear();
        if (request.amenities() != null) {
            amenities.addAll(request.amenities());
        }
    }

    /** Las dos coordenadas, o ninguna. */
    void locate(BigDecimal latitude, BigDecimal longitude) {
        this.latitude = latitude == null ? null : latitude.setScale(5, RoundingMode.HALF_UP);
        this.longitude = longitude == null ? null : longitude.setScale(5, RoundingMode.HALF_UP);
    }

    void setPublished(boolean published) {
        this.published = published;
    }

    Long getId() {
        return id;
    }

    String getName() {
        return name;
    }

    PropertyType getType() {
        return type;
    }

    String getDescription() {
        return description;
    }

    String getCity() {
        return city;
    }

    String getProvince() {
        return province;
    }

    String getAddress() {
        return address;
    }

    BigDecimal getLatitude() {
        return latitude;
    }

    BigDecimal getLongitude() {
        return longitude;
    }

    boolean isPublished() {
        return published;
    }

    Set<Amenity> getAmenities() {
        return amenities;
    }

    List<RoomType> getRoomTypes() {
        return roomTypes;
    }

    List<Photo> getPhotos() {
        return photos;
    }
}
