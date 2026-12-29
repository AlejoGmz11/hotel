package ar.posada.booking;

import ar.posada.listing.RoomHolder;
import ar.posada.listing.Stay;
import ar.posada.payment.PaymentProperties;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class BookingService {

    private final BookingRepository bookings;
    private final RoomHolder rooms;
    private final PaymentProperties payments;

    BookingService(BookingRepository bookings, RoomHolder rooms, PaymentProperties payments) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.payments = payments;
    }

    BookingResponse create(Long guestId, BookingRequest request) {
        Stay stay = Stay.of(request.checkIn(), request.checkOut());
        RoomHolder.Hold hold = rooms.hold(request.roomTypeId(), stay, request.guests());
        // El importe en pesos también queda congelado: es el que después se exige cobrar.
        BigDecimal chargeArs = hold.quote().total().multiply(payments.arsPerUsd()).setScale(2, RoundingMode.HALF_UP);
        Booking booking = bookings.saveAndFlush(
                new Booking(hold.roomId(), guestId, request, hold.quote(), chargeArs, payments.hold()));
        return get(guestId, booking.getId());
    }

    @Transactional(readOnly = true)
    List<BookingResponse> list(Long guestId) {
        return bookings.findViews(guestId).stream().map(BookingResponse::from).toList();
    }

    @Transactional(readOnly = true)
    BookingResponse get(Long guestId, Long id) {
        return BookingResponse.from(view(guestId, id));
    }

    BookingResponse cancel(Long guestId, Long id) {
        // Se bloquea para que no se confirme un pago mientras se cancela.
        bookings.lockById(id);
        // Se busca por huésped: la reserva de otro se comporta como si no existiera.
        BookingView view = view(guestId, id);
        if (!view.booking().canCancel()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta reserva ya no se puede cancelar");
        }
        view.booking().cancel();
        return BookingResponse.from(view);
    }

    private BookingView view(Long guestId, Long id) {
        return bookings.findView(guestId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No encontrado"));
    }
}
