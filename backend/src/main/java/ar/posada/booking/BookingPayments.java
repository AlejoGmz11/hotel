package ar.posada.booking;

import ar.posada.listing.RoomHolder;
import ar.posada.listing.Stay;
import ar.posada.payment.PaymentGateway;
import ar.posada.payment.PaymentGateway.CheckoutRequest;
import ar.posada.payment.PaymentGateway.ProviderPayment;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * El cobro de las reservas. Las llamadas al proveedor van siempre fuera de las transacciones,
 * para no dejar la base esperando a un servicio externo.
 */
@Service
class BookingPayments {

    private static final Logger LOG = LoggerFactory.getLogger(BookingPayments.class);

    /** Si el proveedor no responde, se espera esto antes de dar por vencida una reserva. */
    private static final Duration GRACE = Duration.ofMinutes(10);

    private record Draft(String url, CheckoutRequest request) {
    }

    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final PaymentGateway gateway;
    private final RoomHolder rooms;
    private final TransactionTemplate transaction;

    BookingPayments(BookingRepository bookings, PaymentRepository payments, PaymentGateway gateway, RoomHolder rooms,
            PlatformTransactionManager transactions) {
        this.bookings = bookings;
        this.payments = payments;
        this.gateway = gateway;
        this.rooms = rooms;
        this.transaction = new TransactionTemplate(transactions);
    }

    /** El link de pago de una reserva. Se crea la primera vez y después se reutiliza. */
    String checkoutUrl(Long guestId, Long bookingId) {
        Draft draft = transaction.execute(status -> {
            BookingView view = view(guestId, bookingId);
            Booking booking = requirePayable(view);
            String title = view.propertyName() + " · " + view.roomTypeName() + " (" + booking.getCheckIn() + " a "
                    + booking.getCheckOut() + ")";
            return new Draft(booking.getCheckoutUrl(), new CheckoutRequest(booking.getId(),
                    booking.getPaymentReference(), title, booking.getChargeArs(), booking.getExpiresAt()));
        });
        if (draft.url() != null) {
            return draft.url();
        }
        String created = gateway.createCheckout(draft.request());
        return transaction.execute(status -> {
            Booking booking = bookings.lockById(bookingId).orElseThrow(BookingPayments::notFound);
            // Si llegaron dos pedidos a la vez, queda el primero que se guardó.
            if (booking.getCheckoutUrl() == null) {
                booking.setCheckoutUrl(created);
            }
            return booking.getCheckoutUrl();
        });
    }

    /** Le pregunta al proveedor cómo quedó el pago, sin esperar al aviso. */
    void check(Long guestId, Long bookingId) {
        Booking booking = transaction.execute(status -> view(guestId, bookingId).booking());
        if (booking.getCheckoutUrl() != null) {
            reconcile(booking.getPaymentReference());
        }
    }

    /** Aviso del webhook. No se le cree al aviso: el pago se consulta al proveedor. */
    void notified(String paymentId) {
        gateway.findPayment(paymentId).ifPresent(this::apply);
    }

    void simulate(Long guestId, Long bookingId, boolean approve) {
        if (!PaymentGateway.SIMULATED.equals(gateway.provider())) {
            throw notFound();
        }
        transaction.executeWithoutResult(status -> {
            // Se bloquea antes de mirar el estado: dos pedidos a la vez no pagan dos veces.
            bookings.lockById(bookingId);
            Booking booking = requirePayable(view(guestId, bookingId));
            apply(new ProviderPayment("sim-" + UUID.randomUUID(),
                    approve ? PaymentGateway.Status.APPROVED : PaymentGateway.Status.REJECTED,
                    booking.getPaymentReference(), booking.getChargeArs(), "ARS"));
        });
    }

    /**
     * Cada tanto: confirma lo que ya se pagó (aunque el aviso no haya llegado, como en local) y
     * libera las habitaciones de quienes no pagaron a tiempo.
     */
    @Scheduled(fixedDelayString = "${app.payments.check-every}", initialDelayString = "${app.payments.check-every}")
    void sweep() {
        bookings.findByStatus(BookingStatus.PENDING_PAYMENT).forEach(this::settle);
    }

    /** Antes de reservar: suelta las vencidas de ese tipo de habitación sin esperar a la revisión. */
    void settleOverdue(Long roomTypeId) {
        bookings.findOverdue(roomTypeId, Instant.now()).forEach(this::settle);
    }

    private void settle(Booking booking) {
        try {
            if (booking.getCheckoutUrl() != null) {
                reconcile(booking.getPaymentReference());
            }
        } catch (RuntimeException e) {
            // El problema de una reserva no puede frenar la revisión de las demás.
            LOG.warn("No se pudo consultar el pago de la reserva {}: {}", booking.getId(), e.getMessage());
            if (booking.getExpiresAt().plus(GRACE).isAfter(Instant.now())) {
                return;
            }
        }
        expireIfOverdue(booking.getId());
    }

    private void reconcile(String reference) {
        gateway.findByReference(reference).forEach(this::apply);
    }

    private void expireIfOverdue(Long bookingId) {
        transaction.executeWithoutResult(status -> bookings.lockById(bookingId)
                .filter(booking -> booking.getStatus() == BookingStatus.PENDING_PAYMENT)
                .filter(booking -> !booking.getExpiresAt().isAfter(Instant.now()))
                .ifPresent(Booking::expire));
    }

    /** Aplicar dos veces el mismo pago deja todo igual. */
    private void apply(ProviderPayment reported) {
        if (reported.reference() == null) {
            return;
        }
        transaction.executeWithoutResult(status -> {
            // Bloquear la reserva ordena los avisos repetidos y una cancelación simultánea.
            Booking booking = bookings.lockByReference(reported.reference()).orElse(null);
            if (booking == null) {
                LOG.warn("El pago {} no corresponde a ninguna reserva", reported.id());
                return;
            }
            Payment payment = payments.findByProviderAndExternalId(gateway.provider(), reported.id())
                    .orElseGet(() -> new Payment(booking.getId(), gateway.provider(), reported.id()));
            payment.update(reported);
            payments.save(payment);

            if (reported.status() != PaymentGateway.Status.APPROVED) {
                return;
            }
            if (!covers(reported, booking)) {
                LOG.warn("El pago {} no alcanza para la reserva {}", reported.id(), booking.getId());
                return;
            }
            if (booking.getStatus() == BookingStatus.PENDING_PAYMENT) {
                booking.confirm();
            } else if (booking.getStatus() == BookingStatus.EXPIRED) {
                retake(booking);
            }
        });
    }

    /** Pagó tarde: se confirma si todavía queda una habitación; si no, hay que reintegrar. */
    private void retake(Booking booking) {
        if (booking.getCheckIn().isBefore(Stay.today())) {
            return;
        }
        rooms.retake(booking.getRoomId(), new Stay(booking.getCheckIn(), booking.getCheckOut()))
                .ifPresent(booking::confirmIn);
    }

    private static boolean covers(ProviderPayment payment, Booking booking) {
        return "ARS".equals(payment.currency()) && booking.getChargeArs() != null
                && payment.amount().compareTo(booking.getChargeArs()) >= 0;
    }

    private static Booking requirePayable(BookingView view) {
        Booking booking = view.booking();
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT || !booking.getExpiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta reserva ya no está esperando un pago");
        }
        return booking;
    }

    private BookingView view(Long guestId, Long bookingId) {
        return bookings.findView(guestId, bookingId).orElseThrow(BookingPayments::notFound);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No encontrado");
    }
}
