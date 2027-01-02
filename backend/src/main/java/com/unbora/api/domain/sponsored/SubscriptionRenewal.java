package com.unbora.api.domain.sponsored;

import com.unbora.api.domain.payment.PaymentGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Emite a fatura do mes seguinte e tira do ar quem nao pagou. Cortesia (renovacao desligada) nao entra. */
@Service
public class SubscriptionRenewal {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionRenewal.class);
    private static final int DAYS_BEFORE = 5;
    private static final int GRACE_DAYS = 3;

    private final SponsoredPlaceRepository places;
    private final SponsoredInvoiceRepository invoices;
    private final SponsoredInvoiceService service;
    private final PaymentGateway gateway;

    public SubscriptionRenewal(SponsoredPlaceRepository places, SponsoredInvoiceRepository invoices, SponsoredInvoiceService service, PaymentGateway gateway) {
        this.places = places;
        this.invoices = invoices;
        this.service = service;
        this.gateway = gateway;
    }

    @Scheduled(cron = "0 15 6 * * *", zone = "America/Fortaleza")
    @Transactional
    public void run() {
        // sem o pagamento ligado ninguem consegue pagar: nao cobra nem tira anuncio do ar
        if (!gateway.isReady()) return;
        renew(LocalDate.now());
    }

    void renew(LocalDate today) {
        for (SponsoredPlace place : places.findByBillingModelAndPaymentStatus(BillingModel.SUBSCRIPTION, PaymentStatus.PAID)) {
            if (!Boolean.TRUE.equals(place.getAutoRenew()) || place.getMerchantId() == null || place.getNextBillingDate() == null
                    || place.getMonthlyPrice() == null || place.getMonthlyPrice().compareTo(BigDecimal.ZERO) <= 0) continue;
            if (place.getNextBillingDate().isAfter(today.plusDays(DAYS_BEFORE))) continue;

            SponsoredInvoice open = invoices.findBySponsoredPlaceIdOrderByCreatedAtDesc(place.getId()).stream()
                    .filter(one -> one.getStatus() == InvoiceStatus.PENDING && !SponsoredInvoiceService.RECHARGE.equals(one.getReferencePeriod()))
                    .findFirst().orElse(null);
            if (open == null) {
                LocalDate due = place.getNextBillingDate().isBefore(today) ? today.plusDays(DAYS_BEFORE) : place.getNextBillingDate();
                service.issueRenewal(place, due);
            } else if (open.getDueDate() != null && open.getDueDate().plusDays(GRACE_DAYS).isBefore(today)) {
                place.setPaymentStatus(PaymentStatus.OVERDUE);
                places.save(place);
                log.info("Anuncio {} saiu do ar: fatura {} vencida", place.getId(), open.getId());
            }
        }
    }
}
