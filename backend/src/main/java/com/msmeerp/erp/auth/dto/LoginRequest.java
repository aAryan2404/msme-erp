package com.msmeerp.erp.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * tenantSlug is required here (rather than inferred) because at login time
 * there is no authenticated session yet to infer a tenant from - the
 * client must say which tenant's app_user table to check the username
 * against.
 */
public record LoginRequest(
        @NotBlank String tenantSlug, @NotBlank String username, @NotBlank String password) {
}
