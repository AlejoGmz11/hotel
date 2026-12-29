package ar.posada.listing;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "room_type")
class RoomType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id")
    private Property property;

    private String name;
    private int capacity;

    @Column(name = "price_per_night")
    private BigDecimal pricePerNight;

    @OneToMany(mappedBy = "roomType", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("code")
    private List<Room> rooms = new ArrayList<>();

    protected RoomType() {
    }

    RoomType(Property property) {
        this.property = property;
    }

    void update(RoomTypeRequest request) {
        name = request.name();
        capacity = request.capacity();
        pricePerNight = request.pricePerNight();
        resize(request.rooms());
    }

    /** Las habitaciones que sobran se desactivan, no se borran: pueden tener reservas. */
    private void resize(int wanted) {
        for (int i = 0; i < rooms.size(); i++) {
            rooms.get(i).setActive(i < wanted);
        }
        for (int code = rooms.size() + 1; code <= wanted; code++) {
            rooms.add(new Room(this, code));
        }
    }

    int activeRooms() {
        return (int) rooms.stream().filter(Room::isActive).count();
    }

    Property getProperty() {
        return property;
    }

    Long getId() {
        return id;
    }

    String getName() {
        return name;
    }

    int getCapacity() {
        return capacity;
    }

    BigDecimal getPricePerNight() {
        return pricePerNight;
    }
}
