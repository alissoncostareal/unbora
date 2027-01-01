package com.unbora.api.domain.sponsored;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.domain.sponsored.dto.CreateInvoiceDto;
import com.unbora.api.domain.sponsored.dto.RechargeCreditsDto;
import com.unbora.api.domain.sponsored.dto.SponsoredFinancialOverviewDto;
import com.unbora.api.domain.sponsored.dto.SponsoredInvoiceDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Faturas dos lugares patrocinados e o efeito de cada pagamento. Cobrar de verdade fica com {@link InvoicePayments}. */
@Service
public class SponsoredInvoiceService {

    static final String RECHARGE = "Recarga de Créditos";
    private static final String RECHARGE_NOTES = "Recarga avulsa de créditos de desempenho (CPC)";
    private static final BigDecimal MAX_RECHARGE = BigDecimal.valueOf(50000.00);
    private static final BigDecimal MAX_BALANCE = BigDecimal.valueOf(100000.00);

    private final SponsoredPlaceRepository places;
    private final SponsoredInvoiceRepository invoices;

    public SponsoredInvoiceService(SponsoredPlaceRepository places, SponsoredInvoiceRepository invoices) {
        this.places = places;
        this.invoices = invoices;
    }

    public List<SponsoredInvoiceDto> listInvoices(String placeId, InvoiceStatus status) {
        List<SponsoredInvoice> found = placeId != null && !placeId.isBlank()
                ? invoices.findBySponsoredPlaceIdOrderByCreatedAtDesc(placeId)
                : invoices.findAllByOrderByCreatedAtDesc();
        return found.stream().filter(one -> status == null || one.getStatus() == status).map(SponsoredInvoiceService::toDto).toList();
    }

    public List<SponsoredInvoiceDto> listInvoicesByMerchant(String merchantId) {
        if (merchantId == null || merchantId.isBlank()) return List.of();
        return invoices.findByMerchantIdOrderByCreatedAtDesc(merchantId).stream().map(SponsoredInvoiceService::toDto).toList();
    }

    @Transactional
    public SponsoredInvoiceDto createInvoice(String placeId, CreateInvoiceDto dto) {
        SponsoredPlace place = place(placeId);
        if (dto.amount() == null || dto.amount().signum() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "O valor da fatura deve ser maior que zero.");
        }
        SponsoredInvoice invoice = draft(place, dto.amount(), dto.referencePeriod() != null ? dto.referencePeriod() : currentPeriod(), dto.notes());
        invoice.setDueDate(dto.dueDate() != null && !dto.dueDate().isBlank() ? LocalDate.parse(dto.dueDate()) : LocalDate.now().plusDays(5));
        if (dto.paymentMethod() != null) invoice.setPaymentMethod(dto.paymentMethod());
        return toDto(invoices.save(invoice));
    }

    /** Primeira fatura de uma assinatura. */
    @Transactional
    public void issueSubscription(SponsoredPlace place, String notes) {
        BigDecimal price = place.getMonthlyPrice();
        if (price == null || price.signum() <= 0) return;
        invoices.save(draft(place, price, currentPeriod(), notes));
    }

    @Transactional
    public void issueRenewal(SponsoredPlace place, LocalDate due) {
        SponsoredInvoice invoice = draft(place, place.getMonthlyPrice(), due.getMonthValue() + "/" + due.getYear(),
                "Renovação mensal - Plano " + place.getPlanTier().name());
        invoice.setDueDate(due);
        invoices.save(invoice);
    }

    /** O administrador coloca saldo na hora: a fatura ja nasce paga. */
    @Transactional
    public SponsoredInvoiceDto rechargeCredits(String placeId, RechargeCreditsDto dto) {
        SponsoredPlace place = place(placeId);
        SponsoredInvoice invoice = recharge(place, dto);
        addCredits(place, dto.amount());
        place.setPaymentStatus(PaymentStatus.PAID);
        place.setActive(true);
        places.save(place);
        invoice.setDueDate(LocalDate.now());
        invoice.setPaidAt(Instant.now());
        invoice.setStatus(InvoiceStatus.PAID);
        return toDto(invoices.save(invoice));
    }

    /** Pedido de recarga do lojista: o saldo so entra quando o pagamento e confirmado. */
    @Transactional
    public SponsoredInvoiceDto requestRecharge(String placeId, RechargeCreditsDto dto) {
        return toDto(invoices.save(recharge(place(placeId), dto)));
    }

    @Transactional
    public SponsoredInvoiceDto changePlan(String placeId, PlanTier tier, BillingModel model) {
        SponsoredPlace place = place(placeId);
        BigDecimal price = tier.price(place.getMonthlyPrice());
        place.setPlanTier(tier);
        if (model != null) place.setBillingModel(model);
        place.setMonthlyPrice(price);
        place.setPaymentStatus(PaymentStatus.PENDING);
        places.save(place);

        // pagar a fatura do plano anterior, mais barato, nao pode quitar o novo
        for (SponsoredInvoice old : invoices.findBySponsoredPlaceIdOrderByCreatedAtDesc(placeId)) {
            if (old.getStatus() == InvoiceStatus.PENDING && !RECHARGE.equals(old.getReferencePeriod())) cancel(old);
        }
        SponsoredInvoice invoice = draft(place, price, "Upgrade para " + tier.name(),
                "Alteração de plano para " + tier.name() + " (R$ " + price + "/mês)");
        invoice.setDueDate(LocalDate.now().plusDays(3));
        return toDto(invoices.save(invoice));
    }

    /** Confirmar duas vezes nao credita duas vezes: a fatura fica travada enquanto o pagamento entra. */
    @Transactional
    public SponsoredInvoiceDto markInvoicePaid(String invoiceId) {
        SponsoredInvoice invoice = invoices.findLocked(invoiceId).orElseThrow(SponsoredInvoiceService::notFound);
        if (invoice.getStatus() == InvoiceStatus.PAID) return toDto(invoice);

        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaidAt(Instant.now());
        invoice.setUpdatedAt(Instant.now());
        places.findById(invoice.getSponsoredPlaceId()).ifPresent(place -> {
            if (RECHARGE.equals(invoice.getReferencePeriod())) {
                addCredits(place, invoice.getAmount());
                // recarga nao paga a mensalidade de quem esta em plano
                if (place.getBillingModel() == BillingModel.CPC_CREDITS) activate(place);
            } else {
                LocalDate today = LocalDate.now();
                // quem renova antes do vencimento nao perde os dias que ja pagou
                boolean early = place.getPaymentStatus() == PaymentStatus.PAID && place.getNextBillingDate() != null && place.getNextBillingDate().isAfter(today);
                LocalDate start = early ? place.getNextBillingDate() : today;
                activate(place);
                place.setCurrentCycleStart(start);
                place.setNextBillingDate(start.plusMonths(1));
            }
            places.save(place);
        });
        return toDto(invoices.save(invoice));
    }

    @Transactional
    public SponsoredInvoiceDto cancelInvoice(String invoiceId) {
        SponsoredInvoice invoice = invoices.findLocked(invoiceId).orElseThrow(SponsoredInvoiceService::notFound);
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new ApiException(HttpStatus.CONFLICT, "Esta fatura já foi paga e não pode ser cancelada.");
        }
        return toDto(cancel(invoice));
    }

    private SponsoredInvoice cancel(SponsoredInvoice invoice) {
        invoice.setStatus(InvoiceStatus.CANCELED);
        invoice.setUpdatedAt(Instant.now());
        return invoices.save(invoice);
    }

    private SponsoredPlace place(String id) {
        return places.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Local patrocinado não encontrado."));
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Fatura não encontrada.");
    }

    private static SponsoredInvoice recharge(SponsoredPlace place, RechargeCreditsDto dto) {
        BigDecimal amount = dto.amount();
        if (amount == null || amount.compareTo(BigDecimal.ONE) < 0 || amount.compareTo(MAX_RECHARGE) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "O valor da recarga deve estar entre R$ 1,00 e R$ 50.000,00.");
        }
        SponsoredInvoice invoice = draft(place, amount, RECHARGE, dto.notes() != null && !dto.notes().isBlank() ? dto.notes() : RECHARGE_NOTES);
        invoice.setDueDate(LocalDate.now().plusDays(3));
        if (dto.paymentMethod() != null) invoice.setPaymentMethod(dto.paymentMethod());
        return invoice;
    }

    private static SponsoredInvoice draft(SponsoredPlace place, BigDecimal amount, String period, String notes) {
        SponsoredInvoice invoice = new SponsoredInvoice();
        invoice.setId(UUID.randomUUID().toString());
        invoice.setSponsoredPlaceId(place.getId());
        invoice.setPlaceName(place.getName());
        invoice.setMerchantId(place.getMerchantId());
        invoice.setAmount(amount);
        invoice.setDueDate(LocalDate.now().plusDays(5));
        invoice.setStatus(InvoiceStatus.PENDING);
        invoice.setPaymentMethod(PaymentMethod.PIX);
        invoice.setReferencePeriod(period);
        invoice.setNotes(notes);
        invoice.setCreatedAt(Instant.now());
        invoice.setUpdatedAt(Instant.now());
        return invoice;
    }

    private static String currentPeriod() {
        return LocalDate.now().getMonthValue() + "/" + LocalDate.now().getYear();
    }

    private static void addCredits(SponsoredPlace place, BigDecimal amount) {
        BigDecimal current = place.getCreditBalance() != null ? place.getCreditBalance() : BigDecimal.ZERO;
        place.setCreditBalance(current.add(amount).min(MAX_BALANCE));
    }

    private static void activate(SponsoredPlace place) {
        place.setPaymentStatus(PaymentStatus.PAID);
        place.setActive(true);
    }

    public SponsoredFinancialOverviewDto getFinancialOverview() {
        List<SponsoredPlace> places = this.places.findAll();
        List<SponsoredInvoice> invoices = this.invoices.findAll();

        BigDecimal mrr = places.stream()
                .filter(p -> Boolean.TRUE.equals(p.getActive()) && p.getBillingModel() == BillingModel.SUBSCRIPTION && p.getPaymentStatus() == PaymentStatus.PAID)
                .map(p -> p.getMonthlyPrice() != null ? p.getMonthlyPrice() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalRevenue = invoices.stream()
                .filter(i -> i.getStatus() == InvoiceStatus.PAID)
                .map(SponsoredInvoice::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalPending = invoices.stream()
                .filter(i -> i.getStatus() == InvoiceStatus.PENDING)
                .map(SponsoredInvoice::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalOverdue = invoices.stream()
                .filter(i -> i.getStatus() == InvoiceStatus.OVERDUE || (i.getStatus() == InvoiceStatus.PENDING && i.getDueDate() != null && i.getDueDate().isBefore(LocalDate.now())))
                .map(SponsoredInvoice::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalWalletBalance = places.stream()
                .map(p -> p.getCreditBalance() != null ? p.getCreditBalance() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long activeSubs = places.stream()
                .filter(p -> Boolean.TRUE.equals(p.getActive()) && p.getBillingModel() == BillingModel.SUBSCRIPTION)
                .count();

        long activeCpc = places.stream()
                .filter(p -> Boolean.TRUE.equals(p.getActive()) && p.getBillingModel() == BillingModel.CPC_CREDITS)
                .count();

        long totalInv = invoices.size();
        long pendingInv = invoices.stream().filter(i -> i.getStatus() == InvoiceStatus.PENDING).count();
        long overdueInv = invoices.stream().filter(i -> i.getStatus() == InvoiceStatus.OVERDUE || (i.getStatus() == InvoiceStatus.PENDING && i.getDueDate() != null && i.getDueDate().isBefore(LocalDate.now()))).count();

        Map<String, Long> byTier = places.stream()
                .collect(Collectors.groupingBy(p -> p.getPlanTier().name(), Collectors.counting()));

        Map<String, Long> byModel = places.stream()
                .collect(Collectors.groupingBy(p -> p.getBillingModel().name(), Collectors.counting()));

        return new SponsoredFinancialOverviewDto(
                mrr,
                totalRevenue,
                totalPending,
                totalOverdue,
                totalWalletBalance,
                activeSubs,
                activeCpc,
                totalInv,
                pendingInv,
                overdueInv,
                byTier,
                byModel
        );
    }

    static SponsoredInvoiceDto toDto(SponsoredInvoice i) {
        // so existe codigo para pagar enquanto ha uma cobranca real aberta
        boolean payable = i.getStatus() == InvoiceStatus.PENDING && i.getPaymentId() != null;
        return new SponsoredInvoiceDto(
                i.getId(),
                i.getSponsoredPlaceId(),
                i.getPlaceName(),
                i.getMerchantId(),
                i.getAmount(),
                i.getDueDate() != null ? i.getDueDate().toString() : "",
                i.getPaidAt() != null ? i.getPaidAt().toString() : "",
                i.getStatus(),
                i.getPaymentMethod(),
                i.getReferencePeriod(),
                payable ? i.getPixCopyPaste() : null,
                i.getNotes(),
                i.getCreatedAt() != null ? i.getCreatedAt().toString() : "",
                i.getUpdatedAt() != null ? i.getUpdatedAt().toString() : ""
        );
    }
}
