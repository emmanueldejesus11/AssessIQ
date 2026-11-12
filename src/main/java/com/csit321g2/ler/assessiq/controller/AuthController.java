package com.csit321g2.ler.assessiq.controller;

import com.csit321g2.ler.assessiq.dto.Dtos.AuthResponse;
import com.csit321g2.ler.assessiq.dto.Dtos.LoginRequest;
import com.csit321g2.ler.assessiq.dto.Dtos.RegisterRequest;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.service.AuthService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<User> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/logout")
    public Map<String, String> logout(@RequestHeader(value = "Authorization", required = false) String header) {
        authService.logout(header);
        return Map.of("message", "Logged out");
    }
}
