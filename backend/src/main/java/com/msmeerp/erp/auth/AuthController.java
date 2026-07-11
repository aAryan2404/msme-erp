package com.msmeerp.erp.auth;

import com.msmeerp.erp.auth.dto.LoginRequest;
import com.msmeerp.erp.auth.dto.LoginResponse;
import com.msmeerp.erp.auth.dto.MeResponse;
import com.msmeerp.erp.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Authentication", description = "User authentication and authorization endpoints")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/api/auth/login")
    @Operation(
            summary = "User login",
            description = "Authenticate user with tenant slug, username, and password. Returns JWT access token for subsequent requests.")
    @ApiResponses(value = {
        @ApiResponse(
                responseCode = "200",
                description = "Login successful",
                content = @Content(schema = @Schema(implementation = LoginResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid request format"),
        @ApiResponse(responseCode = "401", description = "Invalid tenant, username, or password")
    })
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    // Deliberately NOT in SecurityConfig's permitAll list - proves the
    // whole JwtAuthenticationFilter -> SecurityContext chain works, and
    // gives a client a cheap way to validate a stored token.
    @GetMapping("/api/auth/me")
    @Operation(
            summary = "Get current user info",
            description = "Returns the authenticated user's profile including tenant ID, user ID, username, and assigned authorities. Requires valid JWT token.")
    @SecurityRequirement(name = "Bearer Authentication")
    @ApiResponses(value = {
        @ApiResponse(
                responseCode = "200",
                description = "Current user information",
                content = @Content(schema = @Schema(implementation = MeResponse.class))),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT token"),
        @ApiResponse(responseCode = "403", description = "Token expired or revoked")
    })
    public MeResponse me(Authentication authentication) {
        var principal = (AuthenticatedPrincipal) authentication.getPrincipal();
        List<String> authorities = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        return new MeResponse(principal.userId(), principal.tenantId(), principal.username(), authorities);
    }
}
