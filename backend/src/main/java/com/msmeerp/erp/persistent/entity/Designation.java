package com.msmeerp.erp.persistent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "designation")
public class Designation extends TenantAwareCreatedOnlyEntity {

    @Column(nullable = false)
    private String name;
}
