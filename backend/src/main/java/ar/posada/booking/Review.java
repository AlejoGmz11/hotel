package ar.posada.booking;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Lo que opinó el huésped de una estadía terminada. */
@Entity
@Table(name = "review")
class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long bookingId;
    private int rating;
    private String comment;
    private Instant createdAt;

    protected Review() {
    }

    Review(Long bookingId, ReviewRequest request) {
        this.bookingId = bookingId;
        this.rating = request.rating();
        this.comment = request.comment().strip();
        this.createdAt = Instant.now();
    }
}
