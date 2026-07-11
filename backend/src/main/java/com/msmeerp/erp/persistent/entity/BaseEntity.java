package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Shared shape for every entity with its own UUID identity: a
 * Hibernate-generated id plus created/updated timestamps.
 *
 * Not every entity extends this - the two employee-profile tables share
 * their primary key with employee (a 1:1 relationship), so they declare
 * their own @Id instead of inheriting one from here.
 *
 * createdAt/updatedAt are Instant, not OffsetDateTime, deliberately -
 * Spring Data's default auditing DateTimeProvider only knows how to
 * populate @CreatedDate/@LastModifiedDate into a handful of types
 * (Instant, LocalDateTime, LocalDate, LocalTime, Date, Long); OffsetDateTime
 * isn't one of them and throws at runtime the first time a row is actually
 * saved (only caught once Testcontainers tests ran against a real Postgres,
 * not by compiling). Instant is also the right fit for a timestamptz column
 * anyway - unambiguous, always UTC.
 */
@Getter
@Setter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private Instant updatedAt;
}
