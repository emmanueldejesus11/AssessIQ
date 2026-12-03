package com.csit321g2.ler.assessiq.config;

import com.csit321g2.ler.assessiq.exception.ForbiddenException;
import com.csit321g2.ler.assessiq.exception.UnauthorizedException;
import com.csit321g2.ler.assessiq.model.Role;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.UserRepository;
import com.csit321g2.ler.assessiq.service.TokenStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Role-based access control.
 * - /api/auth/** is public (register, login, logout).
 * - Every other /api/** call needs "Authorization: Bearer <token>".
 * - TEACHER can call everything.
 * - STUDENT can only call /api/student/**, /api/dashboard/student/** and GET /api/topics.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final TokenStore tokenStore;
    private final UserRepository userRepository;

    public AuthInterceptor(TokenStore tokenStore, UserRepository userRepository) {
        this.tokenStore = tokenStore;
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if (path.startsWith("/api/auth/")) {
            return true;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new UnauthorizedException("Missing or invalid Authorization header (use: Bearer <token>)");
        }
        Long userId = tokenStore.getUserId(header.substring(7));
        if (userId == null) {
            throw new UnauthorizedException("Invalid or expired token, please log in again");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("User no longer exists"));

        if (user.getRole() == Role.STUDENT && !studentAllowed(request.getMethod(), path)) {
            throw new ForbiddenException("Students are not allowed to access this resource");
        }
        request.setAttribute("currentUser", user);
        return true;
    }

    private boolean studentAllowed(String method, String path) {
        if (path.startsWith("/api/student/") || path.startsWith("/api/dashboard/student")) {
            return true;
        }
        return "GET".equalsIgnoreCase(method) && path.startsWith("/api/topics");
    }
}
