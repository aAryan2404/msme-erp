package com.msmeerp.erp.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** Turns on @CreatedDate/@LastModifiedDate handling (see BaseEntity). */
@Configuration
@EnableJpaAuditing
public class JpaConfig {
}
