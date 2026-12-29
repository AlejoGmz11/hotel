package ar.posada.booking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** @param bookings de la llegada más próxima a la más lejana, sin las que vencieron sin pagarse */
record HostPanel(Summary summary, List<Item> bookings) {

    /**
     * @param monthIncome lo que cobra el anfitrión por las estadías pagadas que empiezan este mes
     * @param occupancy porcentaje de noches vendidas en los próximos 30 días
     * @param newBookings reservas de los últimos 7 días que siguen en pie
     */
    record Summary(BigDecimal monthIncome, int occupancy, long newBookings, Double rating, long reviewCount) {
    }

    /**
     * @param phone solo mientras hace falta para recibir al huésped
     * @param income el total sin el cargo por servicio, que es de la plataforma
     */
    record Item(Long id, Long propertyId, String propertyName, String roomTypeName, LocalDate checkIn,
            LocalDate checkOut, long nights, int guests, String guestName, String phone, BigDecimal income,
            String status) {
    }
}
