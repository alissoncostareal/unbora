package com.unbora.api.domain.sponsored;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.domain.payment.PaymentGateway;
import com.unbora.api.domain.sponsored.dto.SponsoredInvoiceDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/**
 * Cobra uma fatura por PIX e confirma o pagamento. Quem diz que foi pago e sempre o banco, consultado aqui:
 * nem o lojista nem o texto do aviso bastam. Nenhuma transacao do banco de dados fica aberta durante a consulta.
 */
@Service
public class InvoicePayments {

    private static final Logger log = LoggerFactory.getLogger(InvoicePayments.class);
    private static final Duration VALIDITY = Duration.ofDays(3);
    private static final Duration MARGIN = Duration.ofMinutes(10);

    private final SponsoredInvoiceRepository invoices;
    private final SponsoredInvoiceService service;
    private final PaymentGateway gateway;

    public InvoicePayments(SponsoredInvoiceRepository invoices, SponsoredInvoiceService service, PaymentGateway gateway) {
        this.invoices = invoices;
        this.service = service;
        this.gateway = gateway;
    }

    /** Devolve a fatura com o codigo PIX, ou ja paga. Serve tambem para o botao "ja paguei". */
    public SponsoredInvoiceDto pix(String invoiceId, String merchantId, String payerEmail) {
        SponsoredInvoice invoice = owned(invoiceId, merchantId);
        if (invoice.getStatus() == InvoiceStatus.PAID) return SponsoredInvoiceService.toDto(invoice);
        if (invoice.getStatus() == InvoiceStatus.CANCELED) throw new ApiException(HttpStatus.CONFLICT, "Esta fatura foi cancelada.");
        if (!gateway.isReady()) throw unavailable();
        try {
            if (invoice.getPaymentId() != null) {
                if (confirm(invoice.getPaymentId())) return SponsoredInvoiceService.toDto(owned(invoiceId, merchantId));
                if (invoice.getPixExpiresAt() != null && invoice.getPixExpiresAt().isAfter(Instant.now().plus(MARGIN))) {
                    return SponsoredInvoiceService.toDto(invoice);
                }
            }
            // a chave muda so quando o codigo anterior venceu: dois cliques juntos recebem a mesma cobranca
            String key = invoice.getId() + "-" + (invoice.getPixExpiresAt() == null ? 0 : invoice.getPixExpiresAt().getEpochSecond());
            PaymentGateway.PixCharge charge = gateway.createPix(
                    new PaymentGateway.PixRequest(invoice.getId(), key, invoice.getAmount(), payerEmail, VALIDITY));
            invoices.saveCharge(invoiceId, charge.id(), charge.copyPaste(), charge.expiresAt());
            return SponsoredInvoiceService.toDto(owned(invoiceId, merchantId));
        } catch (PaymentGateway.UnavailableException e) {
            log.error("PIX da fatura {} nao saiu: {}", invoiceId, e.getMessage());
            throw unavailable();
        }
    }

    /** Verdadeiro quando o dinheiro entrou e a fatura ficou paga. */
    public boolean confirm(String paymentId) {
        PaymentGateway.Order order = gateway.find(paymentId).orElse(null);
        if (order == null || order.paid().signum() <= 0) return false;
        SponsoredInvoice invoice = invoices.findById(order.reference()).orElse(null);
        if (invoice == null) {
            log.error("Pagamento {} entrou sem fatura correspondente", order.id());
            return false;
        }
        if (order.paid().compareTo(invoice.getAmount()) < 0) {
            log.error("Pagamento {} menor que a fatura {}: nao confirmado", order.id(), invoice.getId());
            return false;
        }
        if (invoice.getStatus() == InvoiceStatus.CANCELED) {
            log.error("Fatura {} foi paga depois de cancelada: devolver o pagamento {} no Mercado Pago", invoice.getId(), order.id());
            return false;
        }
        service.markInvoicePaid(invoice.getId());
        return true;
    }

    /** Se um aviso do Mercado Pago se perder, a fatura paga nao fica esquecida. */
    @Scheduled(fixedDelayString = "PT30M", initialDelayString = "PT5M")
    void confirmForgotten() {
        if (!gateway.isReady()) return;
        for (SponsoredInvoice invoice : invoices.findByStatusAndPaymentIdNotNullAndPixExpiresAtAfter(InvoiceStatus.PENDING, Instant.now().minus(Duration.ofDays(1)))) {
            try {
                confirm(invoice.getPaymentId());
            } catch (RuntimeException e) {
                log.warn("Fatura {} nao foi conferida agora: {}", invoice.getId(), e.getMessage());
            }
        }
    }

    private SponsoredInvoice owned(String invoiceId, String merchantId) {
        SponsoredInvoice invoice = invoices.findById(invoiceId).orElseThrow(SponsoredInvoiceService::notFound);
        if (merchantId != null && !merchantId.equals(invoice.getMerchantId())) throw SponsoredInvoiceService.notFound();
        return invoice;
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "O PIX não está disponível agora. Tente de novo em alguns minutos.");
    }
}
