package ar.posada.booking;

import ar.posada.payment.WebhookSignature;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Avisos de Mercado Pago. Es público porque lo llama Mercado Pago: lo protege la firma. Si algo
 * falla responde con error y el aviso se vuelve a enviar.
 */
@RestController
class PaymentWebhookController {

    private final WebhookSignature signature;
    private final BookingPayments payments;

    PaymentWebhookController(WebhookSignature signature, BookingPayments payments) {
        this.signature = signature;
        this.payments = payments;
    }

    @PostMapping("/api/payments/webhook")
    ResponseEntity<Void> receive(
            @RequestHeader(name = "x-signature", required = false) String header,
            @RequestHeader(name = "x-request-id", required = false) String requestId,
            @RequestParam(name = "data.id", required = false) String dataId,
            @RequestParam(required = false) String type) {
        if (!signature.isValid(header, requestId, dataId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if ("payment".equals(type) && dataId != null && dataId.matches("[0-9]{1,30}")) {
            payments.notified(dataId);
        }
        return ResponseEntity.ok().build();
    }
}
