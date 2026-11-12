package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.dto.Dtos.AuthResponse;
import com.csit321g2.ler.assessiq.dto.Dtos.LoginRequest;
import com.csit321g2.ler.assessiq.dto.Dtos.RegisterRequest;
import com.csit321g2.ler.assessiq.exception.UnauthorizedException;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserService userService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenStore tokenStore;

    public AuthService(UserService userService, UserRepository userRepository,
                       PasswordEncoder passwordEncoder, TokenStore tokenStore) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenStore = tokenStore;
    }

    public User register(RegisterRequest request) {
        return userService.create(request);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        return new AuthResponse(tokenStore.issue(user.getId()), user);
    }

    public void logout(String authorizationHeader) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            tokenStore.remove(authorizationHeader.substring(7));
        }
    }
}
