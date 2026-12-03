package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.dto.Dtos.RegisterRequest;
import com.csit321g2.ler.assessiq.exception.BadRequestException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.UserRepository;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    public User create(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (repository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("Email is already registered: " + email);
        }
        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setRole(request.role());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        return repository.save(user);
    }

    public List<User> getAll() {
        return repository.findAll();
    }

    public User getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    public User update(Long id, User updated) {
        User existing = getById(id);
        String email = updated.getEmail().trim().toLowerCase();
        if (!email.equalsIgnoreCase(existing.getEmail()) && repository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("Email is already registered: " + email);
        }
        existing.setFullName(updated.getFullName().trim());
        existing.setEmail(email);
        existing.setRole(updated.getRole());
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }

    public User getByEmail(String email) {
        return repository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new ResourceNotFoundException("No user found with email: " + email));
    }
}
