package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** One physical factory/location belonging to a tenant. */
@Getter
@Setter
@Entity
@Table(name = "plant")
public class Plant extends TenantAwareEntity {

    @Column(nullable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    private String address;

    @Column(nullable = false)
    private String timezone = "Asia/Kolkata";

    private BigDecimal latitude;

    private BigDecimal longitude;

    @Column(nullable = false)
    private String status = "ACTIVE";
}
