package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.auth.LoginRequest;
import com.proyecto.servicios.model.auth.RefreshRequest;
import com.proyecto.servicios.model.auth.RegisterRequest;
import com.proyecto.servicios.model.auth.TokenResponse;
import com.proyecto.servicios.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Autenticacion local heredada (sin segundo factor ni sesion de servidor).
 *
 * <p>Deshabilitada por defecto: la identidad de web y movil la emite {@code onboarding-clientes} con 2FA y
 * una sola sesion vigente. Con estos endpoints publicos cualquiera podria registrarse u obtener un token
 * que esquiva el 2FA y el control de sesion unica (ambos servicios comparten la clave de firma). Solo se
 * habilita con {@code security.auth-local.habilitado=true} para pruebas aisladas.
 */
@RestController
@ConditionalOnProperty(name = "security.auth-local.habilitado", havingValue = "true")
@RequestMapping("/auth")
@Tag(name = "Autenticacion", description = "Login, refresh y logout con JWT")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesion y obtener tokens")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        TokenResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/register")
    @Operation(summary = "Registrar un nuevo usuario")
    public ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotar refresh token y obtener nuevos tokens")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revocar refresh token")
    public ResponseEntity<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        String refreshToken = null;
        if (authorization != null && authorization.startsWith("Refresh ")) {
            refreshToken = authorization.substring("Refresh ".length());
        }
        authService.logout(refreshToken);
        return ResponseEntity.noContent().build();
    }
}