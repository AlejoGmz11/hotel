package ar.posada.booking;

import ar.posada.listing.Quote;
import ar.posada.listing.Stay;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "booking")
class Booking {

    private static final int FREE_CANCELLATION_DAYS = 7;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long roomId;
    private Long guestId;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private int guests;
    private String guestName;
    private String phone;
    private BigDecimal pricePerNight;
    private BigDecimal serviceFee;
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    private BookingStatus status;

    private Instant createdAt;

    protected Booking() {
    }

    Booking(Long roomId, Long guestId, BookingRequest request, Quote quote) {
        this.roomId = roomId;
        this.guestId = guestId;
        this.checkIn = request.checkIn();
        this.checkOut = request.checkOut();
        this.guests = request.guests();
        this.guestName = request.guestName().strip();
        this.phone = request.phone().strip();
        this.pricePerNight = quote.pricePerNight();
        this.serviceFee = quote.serviceFee();
        this.total = quote.total();
        // Todavía sin cobro: con los pagos va a empezar como PENDING_PAYMENT.
        this.status = BookingStatus.CONFIRMED;
        this.createdAt = Instant.now();
    }

    /** Último día en que se puede cancelar. */
    LocalDate cancellableUntil() {
        return checkIn.minusDays(FREE_CANCELLATION_DAYS);
    }

    boolean canCancel() {
        return status == BookingStatus.CONFIRMED && !Stay.today().isAfter(cancellableUntil());
    }

    void cancel() {
        status = BookingStatus.CANCELLED;
    }

    Long getId() {
        return id;
    }

    LocalDate getCheckIn() {
        return checkIn;
    }

    LocalDate getCheckOut() {
        return checkOut;
    }

    int getGuests() {
        return guests;
    }

    String getGuestName() {
        return guestName;
    }

    String getPhone() {
        return phone;
    }

    BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    BigDecimal getServiceFee() {
        return serviceFee;
    }

    BigDecimal getTotal() {
        return total;
    }

    BookingStatus getStatus() {
        return status;
    }
}
