package com.unbora.api.domain.sponsored;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface SponsoredInvoiceRepository extends JpaRepository<SponsoredInvoice, String> {

    List<SponsoredInvoice> findAllByOrderByCreatedAtDesc();

    List<SponsoredInvoice> findBySponsoredPlaceIdOrderByCreatedAtDesc(String sponsoredPlaceId);

    List<SponsoredInvoice> findByMerchantIdOrderByCreatedAtDesc(String merchantId);

    List<SponsoredInvoice> findByStatusOrderByDueDateAsc(InvoiceStatus status);

    List<SponsoredInvoice> findByStatusAndPaymentIdNotNullAndPixExpiresAtAfter(InvoiceStatus status, Instant after);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM SponsoredInvoice i WHERE i.id = ?1")
    Optional<SponsoredInvoice> findLocked(String id);

    /** So mexe na cobranca: gravar a fatura inteira poderia desfazer um pagamento que entrou no meio. */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE SponsoredInvoice i SET i.paymentId = ?2, i.pixCopyPaste = ?3, i.pixExpiresAt = ?4 WHERE i.id = ?1 AND i.status = com.unbora.api.domain.sponsored.InvoiceStatus.PENDING")
    void saveCharge(String id, String paymentId, String pixCopyPaste, Instant expiresAt);
}
