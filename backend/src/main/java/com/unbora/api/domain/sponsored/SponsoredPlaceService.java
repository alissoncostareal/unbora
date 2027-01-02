package com.unbora.api.domain.sponsored;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.common.security.InputSanitizer;
import com.unbora.api.domain.sponsored.dto.*;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class SponsoredPlaceService {

    private static final Logger log = LoggerFactory.getLogger(SponsoredPlaceService.class);

    private final SponsoredPlaceRepository repository;
    private final SponsoredInvoiceService invoices;

    public SponsoredPlaceService(
            SponsoredPlaceRepository repository,
            SponsoredInvoiceService invoices
    ) {
        this.repository = repository;
        this.invoices = invoices;
    }

    @PostConstruct
    @Transactional
    public void seedInitialData() {
        // Locais patrocinados devem ser adicionados pelo Admin/Business vinculados a um lojista real
    }

    public List<SponsoredPlaceDto> listAll() {
        return repository.findAllByOrderBySortOrderAscCreatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    public SponsoredPlaceDto getById(String id) {
        return repository.findById(id)
                .map(this::toDto)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Local patrocinado não encontrado."));
    }

    @Transactional
    public SponsoredPlaceDto create(SaveSponsoredPlaceDto dto) {
        if (dto.name() == null || dto.name().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "O nome do estabelecimento é obrigatório.");
        }
        if (dto.city() == null || dto.city().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A cidade é obrigatória.");
        }

        SponsoredPlace entity = new SponsoredPlace();
        entity.setId(UUID.randomUUID().toString());
        applyDto(entity, dto);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());

        SponsoredPlace saved = repository.save(entity);

        // Se for cadastrado com modelo de assinatura paga, gerar fatura inicial se não for cortesia/trial
        if (saved.getBillingModel() == BillingModel.SUBSCRIPTION && saved.getPaymentStatus() == PaymentStatus.PENDING) {
            invoices.issueSubscription(saved, "Assinatura Inicial - " + saved.getPlanTier().name());
        }

        return toDto(saved);
    }

    @Transactional
    public SponsoredPlaceDto update(String id, SaveSponsoredPlaceDto dto) {
        SponsoredPlace entity = repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Local patrocinado não encontrado."));

        applyDto(entity, dto);
        entity.setUpdatedAt(Instant.now());
        return toDto(repository.save(entity));
    }

    @Transactional
    public SponsoredPlaceDto toggleActive(String id) {
        SponsoredPlace entity = repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Local patrocinado não encontrado."));
        entity.setActive(!Boolean.TRUE.equals(entity.getActive()));
        entity.setUpdatedAt(Instant.now());
        return toDto(repository.save(entity));
    }

    @Transactional
    public void delete(String id) {
        SponsoredPlace entity = repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Local patrocinado não encontrado."));
        repository.delete(entity);
    }

    @Transactional
    public void trackImpression(String id) {
        if (id == null || id.isBlank()) return;
        repository.findById(id).ifPresent(p -> {
            p.setImpressionsCount(p.getImpressionsCount() != null ? p.getImpressionsCount() + 1 : 1L);
            repository.save(p);
        });
    }

    @Transactional
    public void trackClick(String id) {
        if (id == null || id.isBlank()) return;
        repository.findById(id).ifPresent(p -> {
            p.setClicksCount(p.getClicksCount() != null ? p.getClicksCount() + 1 : 1L);

            // Modelo por Desempenho (CPC - Custo por Clique)
            if (p.getBillingModel() == BillingModel.CPC_CREDITS || p.getBillingModel() == BillingModel.HYBRID) {
                BigDecimal cpc = p.getCostPerClick() != null ? p.getCostPerClick() : BigDecimal.valueOf(0.75);
                p.setTotalSpent((p.getTotalSpent() != null ? p.getTotalSpent() : BigDecimal.ZERO).add(cpc));
                p.setSpentToday((p.getSpentToday() != null ? p.getSpentToday() : BigDecimal.ZERO).add(cpc));

                BigDecimal currentBal = p.getCreditBalance() != null ? p.getCreditBalance() : BigDecimal.ZERO;
                BigDecimal newBal = currentBal.subtract(cpc);

                if (newBal.compareTo(BigDecimal.ZERO) <= 0) {
                    p.setCreditBalance(BigDecimal.ZERO);
                    p.setActive(false);
                    p.setPaymentStatus(PaymentStatus.OVERDUE);
                    log.warn("[Billing] Créditos esgotados para '{}'. Campanha pausada automaticamente.", p.getName());
                } else {
                    p.setCreditBalance(newBal);
                }
            }

            repository.save(p);
        });
    }

    /**
     * Retorna os locais patrocinados elegíveis para injeção no Slot de Ouro (Método A)
     * Respeita regras de faturamento: apenas estabelecimentos em dia são exibidos!
     */
    public List<SponsoredPlace> getMatchingSponsoredForSearch(
            String city,
            String humor,
            List<String> activities,
            String query
    ) {
        if (city == null || city.isBlank()) return List.of();
        String targetCity = city.trim();
        List<SponsoredPlace> candidates = repository.findByActiveTrueAndSlotBoostTrueAndCityIgnoreCase(targetCity);
        if (candidates.isEmpty()) {
            String normTarget = normalize(targetCity);
            candidates = repository.findAll().stream()
                    .filter(p -> Boolean.TRUE.equals(p.getActive()) && Boolean.TRUE.equals(p.getSlotBoost()))
                    .filter(p -> normalize(p.getCity()).equals(normTarget))
                    .toList();
        }

        // Filtro financeiro: apenas com status pago, trial, cortesia ou saldo de crédito positivo
        candidates = candidates.stream()
                .filter(this::isEligibleForDelivery)
                .toList();

        if (candidates.isEmpty()) return List.of();

        List<String> searchTerms = new ArrayList<>();
        if (humor != null) searchTerms.add(normalize(humor));
        if (activities != null) {
            for (String a : activities) searchTerms.add(normalize(a));
        }
        if (query != null && !query.isBlank()) {
            searchTerms.addAll(Arrays.stream(normalize(query).split("\\s+")).filter(s -> s.length() >= 3).toList());
        }

        if (searchTerms.isEmpty()) {
            return candidates.stream().limit(2).toList();
        }

        List<SponsoredPlace> matching = new ArrayList<>();
        List<SponsoredPlace> others = new ArrayList<>();

        for (SponsoredPlace sp : candidates) {
            String hay = normalize(sp.getName() + " " + sp.getType() + " " + sp.getCategoryTags() + " " + sp.getDescription());
            boolean matched = searchTerms.stream().anyMatch(t -> hay.contains(t) || isTagCompatible(t, hay));
            if (matched) {
                matching.add(sp);
            } else {
                others.add(sp);
            }
        }

        if (!matching.isEmpty()) {
            return matching.stream().limit(2).toList();
        }

        return List.of();
    }

    public List<SponsoredPlace> getActiveHomeHighlights(String city) {
        if (city == null || city.isBlank()) return List.of();
        return repository.findByActiveTrueAndHomeHighlightTrueAndCityIgnoreCase(city.trim()).stream()
                .filter(this::isEligibleForDelivery)
                .toList();
    }

    private boolean isEligibleForDelivery(SponsoredPlace p) {
        return p != null && Boolean.TRUE.equals(p.getSlotBoost()) && isInGoodStanding(p);
    }

    /** Ativo, com lojista e com o pagamento em dia. */
    public static boolean isInGoodStanding(SponsoredPlace p) {
        if (!Boolean.TRUE.equals(p.getActive())) return false;
        // Exige vinculo obrigatorio com lojista (Business)
        if (p.getMerchantId() == null || p.getMerchantId().isBlank()) {
            return false;
        }
        // Exige pagamento ativo confirmado pelo lojista
        if (p.getPaymentStatus() == PaymentStatus.PAID) {
            return true;
        }
        if (p.getBillingModel() == BillingModel.CPC_CREDITS) {
            return p.getCreditBalance() != null && p.getCreditBalance().compareTo(BigDecimal.ZERO) > 0;
        }
        return false;
    }

    // --- Gestão de Faturas & Faturamento ---

    public List<SponsoredPlaceDto> listByMerchant(String merchantId) {
        if (merchantId == null || merchantId.isBlank()) return List.of();
        return repository.findByMerchantIdOrderByCreatedAtDesc(merchantId).stream()
                .map(this::toDto)
                .toList();
    }

    /** O lojista edita a ficha do lugar; plano, preco, saldo e situacao do pagamento nao saem do formulario dele. */
    private static SaveSponsoredPlaceDto withoutBilling(SaveSponsoredPlaceDto d) {
        return new SaveSponsoredPlaceDto(d.name(), d.city(), d.region(), d.country(), d.type(), d.description(),
                d.benefitText(), d.categoryTags(), d.imageUrl(), d.mapsUrl(), d.address(), d.placeId(), d.rating(),
                d.priceLevel(), d.slotBoost(), d.homeHighlight(), d.active(), null,
                null, null, null, null, null, null, d.dailyBudget(), null, null, null,
                d.contactName(), d.contactPhone(), d.contactEmail(), d.cnpjCpf(), null, d.autoRenew(),
                null, d.merchantName(), d.merchantEmail());
    }

    @Transactional
    public SponsoredPlaceDto createForMerchant(String merchantId, SaveSponsoredPlaceDto dto) {
        if (merchantId == null || merchantId.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Identificador de lojista obrigatório.");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "O nome do estabelecimento é obrigatório.");
        }
        if (dto.city() == null || dto.city().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A cidade é obrigatória.");
        }

        SponsoredPlace entity = new SponsoredPlace();
        entity.setId(UUID.randomUUID().toString());
        applyDto(entity, withoutBilling(dto));
        entity.setMerchantId(merchantId);
        entity.setBillingModel(dto.billingModel() != null ? dto.billingModel() : BillingModel.SUBSCRIPTION);
        entity.setPlanTier(dto.planTier() != null ? dto.planTier() : PlanTier.BRONZE);
        entity.setMonthlyPrice(entity.getPlanTier().price(null));
        entity.setCreditBalance(BigDecimal.ZERO);
        entity.setPaymentStatus(PaymentStatus.PENDING);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());

        SponsoredPlace saved = repository.save(entity);

        // Se for cadastrado com modelo de assinatura ou CPC, gerar fatura inicial
        if (saved.getBillingModel() == BillingModel.SUBSCRIPTION && saved.getPaymentStatus() == PaymentStatus.PENDING) {
            invoices.issueSubscription(saved, "Assinatura Inicial - Plano " + (saved.getPlanTier() != null ? saved.getPlanTier().name() : "PADRÃO"));
        } else if (saved.getBillingModel() == BillingModel.CPC_CREDITS && dto.creditBalance() != null && dto.creditBalance().compareTo(BigDecimal.ZERO) > 0) {
            invoices.requestRecharge(saved.getId(), new RechargeCreditsDto(dto.creditBalance(), PaymentMethod.PIX, "Recarga Inicial de Saldo CPC"));
        }

        return toDto(saved);
    }

    @Transactional
    public SponsoredPlaceDto updateForMerchant(String merchantId, String placeId, SaveSponsoredPlaceDto dto) {
        SponsoredPlace entity = repository.findById(placeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Local patrocinado não encontrado."));

        if (entity.getMerchantId() != null && !entity.getMerchantId().equals(merchantId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Você não tem permissão para editar este estabelecimento.");
        }

        applyDto(entity, withoutBilling(dto));
        entity.setMerchantId(merchantId);
        entity.setUpdatedAt(Instant.now());
        return toDto(repository.save(entity));
    }

    private boolean isTagCompatible(String term, String text) {
        if (term.contains("cafe") && (text.contains("cafe") || text.contains("bistro") || text.contains("brunch"))) return true;
        if (term.contains("gastro") && (text.contains("restaurante") || text.contains("comida") || text.contains("bar") || text.contains("bistro"))) return true;
        if (term.contains("musica") && (text.contains("bar") || text.contains("pub") || text.contains("show"))) return true;
        if (term.contains("relax") && (text.contains("parque") || text.contains("cafe") || text.contains("spa") || text.contains("bistro"))) return true;
        return false;
    }

    private void applyDto(SponsoredPlace entity, SaveSponsoredPlaceDto dto) {
        if (dto.name() != null) entity.setName(InputSanitizer.sanitizeText(dto.name(), 120));
        if (dto.city() != null) entity.setCity(InputSanitizer.sanitizeCityOrCountry(dto.city(), 80));
        if (dto.region() != null) entity.setRegion(InputSanitizer.sanitizeCityOrCountry(dto.region(), 80));
        if (dto.country() != null && !dto.country().isBlank()) entity.setCountry(InputSanitizer.sanitizeCityOrCountry(dto.country(), 60));
        if (dto.type() != null) entity.setType(InputSanitizer.sanitizeText(dto.type(), 80));
        if (dto.description() != null) entity.setDescription(InputSanitizer.sanitizeText(dto.description(), 1000));
        if (dto.benefitText() != null) entity.setBenefitText(InputSanitizer.sanitizeText(dto.benefitText(), 255));
        if (dto.categoryTags() != null) entity.setCategoryTags(InputSanitizer.sanitizeText(dto.categoryTags(), 255));
        if (dto.imageUrl() != null) entity.setImageUrl(InputSanitizer.sanitizeText(dto.imageUrl(), 500));
        if (dto.mapsUrl() != null) entity.setMapsUrl(InputSanitizer.sanitizeText(dto.mapsUrl(), 500));
        if (dto.address() != null) entity.setAddress(InputSanitizer.sanitizeText(dto.address(), 255));
        if (dto.placeId() != null) entity.setPlaceId(InputSanitizer.sanitizePlaceId(dto.placeId(), 100));
        if (dto.rating() != null) entity.setRating(Math.max(0.0, Math.min(5.0, dto.rating())));
        if (dto.priceLevel() != null) entity.setPriceLevel(InputSanitizer.sanitizeText(dto.priceLevel(), 30));
        if (dto.slotBoost() != null) entity.setSlotBoost(dto.slotBoost());
        if (dto.homeHighlight() != null) entity.setHomeHighlight(dto.homeHighlight());
        if (dto.active() != null) entity.setActive(dto.active());
        if (dto.sortOrder() != null) entity.setSortOrder(dto.sortOrder());

        // Billing & Monetization fields
        if (dto.billingModel() != null) entity.setBillingModel(dto.billingModel());
        if (dto.planTier() != null) entity.setPlanTier(dto.planTier());
        if (dto.monthlyPrice() != null) {
            BigDecimal price = dto.monthlyPrice().max(BigDecimal.ZERO).min(BigDecimal.valueOf(100000.00));
            entity.setMonthlyPrice(price);
        }
        if (dto.creditBalance() != null) {
            BigDecimal bal = dto.creditBalance().max(BigDecimal.ZERO).min(BigDecimal.valueOf(100000.00));
            entity.setCreditBalance(bal);
        }
        if (dto.costPerClick() != null) {
            BigDecimal cpc = dto.costPerClick().max(BigDecimal.valueOf(0.05)).min(BigDecimal.valueOf(100.00));
            entity.setCostPerClick(cpc);
        }
        if (dto.costPerImpression() != null) entity.setCostPerImpression(dto.costPerImpression().max(BigDecimal.ZERO));
        if (dto.dailyBudget() != null) entity.setDailyBudget(dto.dailyBudget().max(BigDecimal.ZERO));
        if (dto.paymentStatus() != null) entity.setPaymentStatus(dto.paymentStatus());
        if (dto.currentCycleStart() != null && !dto.currentCycleStart().isBlank()) {
            entity.setCurrentCycleStart(LocalDate.parse(dto.currentCycleStart()));
        }
        if (dto.nextBillingDate() != null && !dto.nextBillingDate().isBlank()) {
            entity.setNextBillingDate(LocalDate.parse(dto.nextBillingDate()));
        }
        if (dto.contactName() != null) entity.setContactName(InputSanitizer.sanitizeText(dto.contactName(), 100));
        if (dto.contactPhone() != null) entity.setContactPhone(InputSanitizer.sanitizeText(dto.contactPhone(), 30));
        if (dto.contactEmail() != null) entity.setContactEmail(InputSanitizer.sanitizeText(dto.contactEmail(), 120));
        if (dto.cnpjCpf() != null) entity.setCnpjCpf(InputSanitizer.sanitizeText(dto.cnpjCpf(), 30));
        if (dto.billingNotes() != null) entity.setBillingNotes(InputSanitizer.sanitizeText(dto.billingNotes(), 500));
        if (dto.autoRenew() != null) entity.setAutoRenew(dto.autoRenew());
        if (dto.merchantId() != null) entity.setMerchantId(InputSanitizer.sanitizeUuid(dto.merchantId()));
        if (dto.merchantName() != null) entity.setMerchantName(InputSanitizer.sanitizeText(dto.merchantName(), 120));
        if (dto.merchantEmail() != null) entity.setMerchantEmail(InputSanitizer.sanitizeText(dto.merchantEmail(), 120));
    }

    private SponsoredPlaceDto toDto(SponsoredPlace p) {
        return new SponsoredPlaceDto(
                p.getId(),
                p.getName(),
                p.getCity(),
                p.getRegion(),
                p.getCountry(),
                p.getType(),
                p.getDescription(),
                p.getBenefitText(),
                p.getCategoryTags(),
                p.getImageUrl(),
                p.getMapsUrl(),
                p.getAddress(),
                p.getPlaceId(),
                p.getRating(),
                p.getPriceLevel(),
                p.getSlotBoost(),
                p.getHomeHighlight(),
                p.getActive(),
                p.getSortOrder(),
                p.getImpressionsCount(),
                p.getClicksCount(),
                p.getBillingModel(),
                p.getPlanTier(),
                p.getMonthlyPrice(),
                p.getCreditBalance(),
                p.getCostPerClick(),
                p.getCostPerImpression(),
                p.getDailyBudget(),
                p.getSpentToday(),
                p.getTotalSpent(),
                p.getPaymentStatus(),
                p.getCurrentCycleStart() != null ? p.getCurrentCycleStart().toString() : "",
                p.getNextBillingDate() != null ? p.getNextBillingDate().toString() : "",
                p.getContactName(),
                p.getContactPhone(),
                p.getContactEmail(),
                p.getCnpjCpf(),
                p.getBillingNotes(),
                p.getAutoRenew(),
                p.getMerchantId(),
                p.getMerchantName(),
                p.getMerchantEmail(),
                p.getCreatedAt() != null ? p.getCreatedAt().toString() : "",
                p.getUpdatedAt() != null ? p.getUpdatedAt().toString() : ""
        );
    }

    private static String normalize(String input) {
        if (input == null) return "";
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD);
        return Pattern.compile("\\p{InCombiningDiacriticalMarks}+")
                .matcher(normalized)
                .replaceAll("")
                .toLowerCase(Locale.ROOT)
                .trim();
    }
}
