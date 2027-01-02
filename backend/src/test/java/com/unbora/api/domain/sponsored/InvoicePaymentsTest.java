package com.unbora.api.domain.sponsored;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.domain.carousel.CarouselRepository;
import com.unbora.api.domain.carousel.CarouselsService;
import com.unbora.api.domain.payment.PaymentGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class InvoicePaymentsTest {

    private final SponsoredPlaceRepository places = mock(SponsoredPlaceRepository.class);
    private final SponsoredInvoiceRepository repository = mock(SponsoredInvoiceRepository.class);
    private final PaymentGateway gateway = mock(PaymentGateway.class);
    private final SponsoredInvoiceService service = new SponsoredInvoiceService(places, repository);
    private final InvoicePayments payments = new InvoicePayments(repository, service, gateway);
    private final SponsoredPlace place = new SponsoredPlace();
    private final SponsoredInvoice invoice = new SponsoredInvoice();

    @BeforeEach
    void setUp() {
        place.setId("p1");
        place.setMerchantId("m1");
        place.setPlanTier(PlanTier.BRONZE);
        place.setMonthlyPrice(new BigDecimal("99.00"));
        place.setBillingModel(BillingModel.SUBSCRIPTION);
        place.setPaymentStatus(PaymentStatus.PENDING);
        place.setAutoRenew(true);
        invoice.setId("f1");
        invoice.setSponsoredPlaceId("p1");
        invoice.setMerchantId("m1");
        invoice.setAmount(new BigDecimal("99.00"));
        invoice.setReferencePeriod("1/2027");
        when(gateway.isReady()).thenReturn(true);
        when(places.findById("p1")).thenReturn(Optional.of(place));
        when(repository.findById("f1")).thenReturn(Optional.of(invoice));
        when(repository.findLocked("f1")).thenReturn(Optional.of(invoice));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private void bankSays(String paid) {
        when(gateway.find("ORD1")).thenReturn(Optional.of(new PaymentGateway.Order("ORD1", "f1", new BigDecimal(paid))));
    }

    @Test
    void soOBancoConfirmaEOValorPrecisaBater() {
        bankSays("0");
        assertFalse(payments.confirm("ORD1"));
        bankSays("1.00");
        assertFalse(payments.confirm("ORD1"));
        assertEquals(InvoiceStatus.PENDING, invoice.getStatus());
        bankSays("99.00");
        assertTrue(payments.confirm("ORD1"));
        assertEquals(PaymentStatus.PAID, place.getPaymentStatus());
        LocalDate next = place.getNextBillingDate();
        assertTrue(payments.confirm("ORD1"));
        assertEquals(next, place.getNextBillingDate(), "aviso repetido nao da outro mes");
    }

    @Test
    void faturaDeOutroLojistaNaoAparece() {
        assertThrows(ApiException.class, () -> payments.pix("f1", "m2", "x@exemplo.test"));
        verify(gateway, never()).createPix(any());
    }

    @Test
    void codigoValidoEReaproveitado() {
        invoice.setPaymentId("ORD1");
        invoice.setPixCopyPaste("codigo");
        invoice.setPixExpiresAt(Instant.now().plusSeconds(86400));
        bankSays("0");
        assertEquals("codigo", payments.pix("f1", "m1", "x@exemplo.test").pixCopyPaste());
        verify(gateway, never()).createPix(any());
    }

    @Test
    void recargaNaoQuitaMensalidade() {
        invoice.setReferencePeriod(SponsoredInvoiceService.RECHARGE);
        service.markInvoicePaid("f1");
        assertEquals(PaymentStatus.PENDING, place.getPaymentStatus());
    }

    @Test
    void trocarDePlanoCancelaAFaturaAntiga() {
        when(repository.findBySponsoredPlaceIdOrderByCreatedAtDesc("p1")).thenReturn(List.of(invoice));
        service.changePlan("p1", PlanTier.GOLD, null);
        assertEquals(InvoiceStatus.CANCELED, invoice.getStatus());
        bankSays("99.00");
        assertFalse(payments.confirm("ORD1"));
        assertEquals(PaymentStatus.PENDING, place.getPaymentStatus());
    }

    @Test
    void renovaAntesDoVencimentoETiraDoArQuemNaoPagou() {
        LocalDate today = LocalDate.of(2027, 2, 1);
        place.setPaymentStatus(PaymentStatus.PAID);
        place.setNextBillingDate(today.plusDays(4));
        when(places.findByBillingModelAndPaymentStatus(BillingModel.SUBSCRIPTION, PaymentStatus.PAID)).thenReturn(List.of(place));
        SubscriptionRenewal renewal = new SubscriptionRenewal(places, repository, service, gateway);
        renewal.renew(today);
        verify(repository, times(1)).save(argThat(one -> one.getDueDate().equals(today.plusDays(4)) && one.getAmount().equals(new BigDecimal("99.00"))));

        invoice.setDueDate(today.plusDays(4));
        when(repository.findBySponsoredPlaceIdOrderByCreatedAtDesc("p1")).thenReturn(List.of(invoice));
        renewal.renew(today.plusDays(7));
        assertEquals(PaymentStatus.PAID, place.getPaymentStatus());
        renewal.renew(today.plusDays(8));
        assertEquals(PaymentStatus.OVERDUE, place.getPaymentStatus());
    }

    @Test
    void semPagamentoLigadoNinguemECobradoNemSaiDoAr() {
        when(gateway.isReady()).thenReturn(false);
        new SubscriptionRenewal(places, repository, service, gateway).run();
        verifyNoInteractions(places);
    }

    @Test
    void destaqueSoApareceComPagamentoEmDia() {
        place.setName("Bar Teste");
        place.setCity("Fortaleza");
        place.setRegion("Grande Fortaleza");
        place.setActive(true);
        place.setHomeHighlight(true);
        when(places.findAllByOrderBySortOrderAscCreatedAtDesc()).thenReturn(List.of(place));
        CarouselsService carousels = new CarouselsService(mock(CarouselRepository.class), places);
        assertTrue(carousels.list(true, null, null).isEmpty());
        place.setPaymentStatus(PaymentStatus.PAID);
        assertEquals(1, carousels.list(true, null, null).size());
    }
}
