package ar.posada.booking;

import ar.posada.listing.Stay;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class HostBookingService {

    private static final int OCCUPANCY_DAYS = 30;
    private static final Duration NEW = Duration.ofDays(7);

    private final BookingRepository bookings;

    HostBookingService(BookingRepository bookings) {
        this.bookings = bookings;
    }

    HostPanel panel(Long hostId) {
        List<BookingView> received = bookings.findReceived(hostId, Instant.now());
        BookingRepository.HostRating rating = bookings.hostRating(hostId);
        HostPanel.Summary summary = new HostPanel.Summary(
                monthIncome(received),
                occupancy(received, bookings.countRooms(hostId)),
                received.stream().map(BookingView::booking)
                        .filter(booking -> booking.getStatus() != BookingStatus.CANCELLED)
                        .filter(booking -> booking.getCreatedAt().isAfter(Instant.now().minus(NEW)))
                        .count(),
                rating.getAverage(),
                rating.getTotal());
        return new HostPanel(summary, received.stream().map(HostBookingService::item).toList());
    }

    /** Solo lo cobrado y vigente: lo cancelado se devuelve y no es ingreso. */
    private static BigDecimal monthIncome(List<BookingView> received) {
        YearMonth month = YearMonth.from(Stay.today());
        return received.stream()
                .filter(view -> view.approvedPayments() > 0)
                .map(BookingView::booking)
                .filter(booking -> booking.getStatus() == BookingStatus.CONFIRMED)
                .filter(booking -> YearMonth.from(booking.getCheckIn()).equals(month))
                .map(Booking::hostIncome)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static int occupancy(List<BookingView> received, long rooms) {
        if (rooms == 0) {
            return 0;
        }
        LocalDate from = Stay.today();
        LocalDate to = from.plusDays(OCCUPANCY_DAYS);
        long sold = received.stream().map(BookingView::booking)
                .filter(booking -> booking.getStatus() == BookingStatus.CONFIRMED)
                .mapToLong(booking -> Math.max(0, ChronoUnit.DAYS.between(
                        booking.getCheckIn().isAfter(from) ? booking.getCheckIn() : from,
                        booking.getCheckOut().isBefore(to) ? booking.getCheckOut() : to)))
                .sum();
        // Una habitación dada de baja puede conservar reservas: nunca más de 100.
        return (int) Math.min(100, Math.round(100.0 * sold / (rooms * OCCUPANCY_DAYS)));
    }

    private static HostPanel.Item item(BookingView view) {
        Booking booking = view.booking();
        boolean expected = booking.getStatus() == BookingStatus.CONFIRMED && !booking.isCompleted();
        return new HostPanel.Item(booking.getId(), view.propertyId(), view.propertyName(), view.roomTypeName(),
                booking.getCheckIn(), booking.getCheckOut(),
                ChronoUnit.DAYS.between(booking.getCheckIn(), booking.getCheckOut()),
                booking.getGuests(), booking.getGuestName(), expected ? booking.getPhone() : null,
                booking.hostIncome(), booking.isCompleted() ? "COMPLETED" : booking.getStatus().name());
    }
}
