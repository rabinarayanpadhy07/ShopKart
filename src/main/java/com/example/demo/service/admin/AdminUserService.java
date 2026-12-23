// Admin Service for Modify User functionality
package com.example.demo.service.admin;
import com.example.demo.entity.User;
import com.example.demo.entity.Role;
import com.example.demo.repository.JWTTokenRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.AuthService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.List;

@Service
public class AdminUserService {
    private final UserRepository userRepository;
    private final JWTTokenRepository jwtTokenRepository;
    private final AuthService authService;

    public AdminUserService(UserRepository userRepository, JWTTokenRepository jwtTokenRepository, AuthService authService) {
        this.userRepository = userRepository;
        this.jwtTokenRepository = jwtTokenRepository;
        this.authService = authService;
    }

    @Transactional
    public User modifyUser(Integer userId, String username, String email, String role) {
        Optional<User> userOptional = userRepository.findById(userId);
        if (userOptional.isEmpty()) {
            throw new IllegalArgumentException("User not found");
        }
        User existingUser = userOptional.get();
        if (username != null && !username.trim().isEmpty()) {
            existingUser.setUsername(username.trim());
        }
        if (email != null && !email.trim().isEmpty()) {
            existingUser.setEmail(email.trim());
        }
        if (role != null && !role.trim().isEmpty()) {
            try {
                existingUser.setRole(Role.valueOf(role.trim().toUpperCase()));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid role: " + role);
            }
        }

        // Revoke active in-memory JWTs and any persisted tokens
        authService.invalidateUserTokens(userId);
        jwtTokenRepository.deleteByUserId(userId);

        return userRepository.save(existingUser);
    }

    @Transactional(readOnly = true)
    public User getUserById(Integer userId) {
        return userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }
}
