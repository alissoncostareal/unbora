package com.unbora.api.domain.photo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Arrays;
import java.util.stream.Stream;

/** Foto de um lugar enviada por quem tem conta. A imagem fica no armazenamento; aqui, so os dados dela. */
@Entity
@Table(name = "place_uploads", indexes = {
        @Index(name = "idx_place_uploads_place", columnList = "place_id, status"),
        @Index(name = "idx_place_uploads_status", columnList = "status, created_at"),
        @Index(name = "idx_place_uploads_user", columnList = "user_id, created_at")
})
public class PlaceUpload {

    public enum Status { PENDING, APPROVED, REJECTED }

    /** Com tantas denuncias de contas diferentes, a foto sai do ar ate alguem olhar. */
    static final int REPORTS_TO_HIDE = 3;

    @Id
    private String id;

    @Column(name = "place_id", nullable = false, length = 64)
    private String placeId;

    @Column(name = "place_name", nullable = false)
    private String placeName;

    @Column
    private String city;

    @Column(name = "user_id", nullable = false)
    private String userId;

    /** So o primeiro nome aparece no credito. */
    @Column(nullable = false)
    private String author;

    @Column(nullable = false, unique = true, length = 64)
    private String hash;

    /** Texto, e nao enum do banco: um estado novo nao exige mexer na tabela. */
    @Column(nullable = false, length = 16)
    private String status = Status.PENDING.name();

    /** Contas que denunciaram, separadas por espaco. */
    @Column(nullable = false, length = 2000)
    private String reporters = "";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected PlaceUpload() {
    }

    PlaceUpload(String id, String placeId, String placeName, String city, String userId, String author, String hash) {
        this.id = id;
        this.placeId = placeId;
        this.placeName = placeName;
        this.city = city;
        this.userId = userId;
        this.author = author;
        this.hash = hash;
    }

    void approve() {
        status = Status.APPROVED.name();
        reporters = "";
    }

    void reject() {
        status = Status.REJECTED.name();
    }

    void report(String reporter) {
        if (getReports() >= REPORTS_TO_HIDE || Arrays.asList(reporters.split(" ")).contains(reporter)) return;
        reporters = (reporters + " " + reporter).strip();
        if (getReports() >= REPORTS_TO_HIDE && isApproved()) status = Status.PENDING.name();
    }

    boolean isApproved() {
        return Status.APPROVED.name().equals(status);
    }

    public int getReports() {
        return (int) Stream.of(reporters.split(" ")).filter(one -> !one.isEmpty()).count();
    }

    public String getId() {
        return id;
    }

    public String getPlaceId() {
        return placeId;
    }

    public String getPlaceName() {
        return placeName;
    }

    public String getCity() {
        return city;
    }

    public String getAuthor() {
        return author;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
