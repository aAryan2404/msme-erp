package com.msmeerp.erp.auth;

import com.msmeerp.erp.auth.dto.LoginRequest;
import com.msmeerp.erp.auth.dto.LoginResponse;
import com.msmeerp.erp.auth.dto.MeResponse;
import com.msmeerp.erp.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/api/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    // Deliberately NOT in SecurityConfig's permitAll list - proves the
    // whole JwtAuthenticationFilter -> SecurityContext chain works, and
    // gives a client a cheap way to validate a stored token.
    @GetMapping("/api/auth/me")
    public MeResponse me(Authentication authentication) {
        var principal = (AuthenticatedPrincipal) authentication.getPrincipal();
        List<String> authorities = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        return new MeResponse(principal.userId(), principal.tenantId(), principal.username(), authorities);
    }
}
