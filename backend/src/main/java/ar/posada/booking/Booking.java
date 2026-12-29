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
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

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
    private String paymentReference;
    private BigDecimal chargeArs;
    private Instant expiresAt;
    private String checkoutUrl;

    protected Booking() {
    }

    Booking(Long roomId, Long guestId, BookingRequest request, Quote quote, BigDecimal chargeArs, Duration hold) {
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
        this.status = BookingStatus.PENDING_PAYMENT;
        this.createdAt = Instant.now();
        this.paymentReference = UUID.randomUUID().toString();
        this.chargeArs = chargeArs;
        this.expiresAt = createdAt.plus(hold);
    }

    /** Último día en que se puede cancelar. */
    LocalDate cancellableUntil() {
        return checkIn.minusDays(FREE_CANCELLATION_DAYS);
    }

    /** Sin pagar se puede soltar cuando sea; pagada, hasta el plazo. */
    boolean canCancel() {
        return status == BookingStatus.PENDING_PAYMENT
                || status == BookingStatus.CONFIRMED && !Stay.today().isAfter(cancellableUntil());
    }

    /** Confirmada y con la salida cumplida. */
    boolean isCompleted() {
        return status == BookingStatus.CONFIRMED && !checkOut.isAfter(Stay.today());
    }

    /** Lo que le toca al anfitrión: el cargo por servicio es de la plataforma. */
    BigDecimal hostIncome() {
        return total.subtract(serviceFee);
    }

    void confirm() {
        status = BookingStatus.CONFIRMED;
    }

    /** Confirma en otra habitación del mismo tipo (o en la misma). */
    void confirmIn(Long freeRoomId) {
        roomId = freeRoomId;
        confirm();
    }

    void expire() {
        status = BookingStatus.EXPIRED;
    }

    void cancel() {
        status = BookingStatus.CANCELLED;
    }

    Long getId() {
        return id;
    }

    Long getGuestId() {
        return guestId;
    }

    Long getRoomId() {
        return roomId;
    }

    String getPaymentReference() {
        return paymentReference;
    }

    BigDecimal getChargeArs() {
        return chargeArs;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    String getCheckoutUrl() {
        return checkoutUrl;
    }

    void setCheckoutUrl(String checkoutUrl) {
        this.checkoutUrl = checkoutUrl;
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
