package ar.posada.booking;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByProviderAndExternalId(String provider, String externalId);
}
