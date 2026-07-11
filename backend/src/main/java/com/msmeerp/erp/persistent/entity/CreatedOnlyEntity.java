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
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Like BaseEntity, but for tables that only track created_at with no
 * updated_at column - these rows are effectively immutable after insert
 * (department, designation, role, user_role, ...). Kept separate from
 * BaseEntity rather than making updated_at optional there, so a schema
 * mismatch (declaring a column the table doesn't have) fails loudly at
 * entity-design time instead of at Hibernate validate-on-startup time.
 *
 * createdAt is Instant, not OffsetDateTime - see BaseEntity's javadoc for
 * why (Spring Data's auditing DateTimeProvider can't populate OffsetDateTime
 * and throws at first save).
 */
@Getter
@Setter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class CreatedOnlyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
