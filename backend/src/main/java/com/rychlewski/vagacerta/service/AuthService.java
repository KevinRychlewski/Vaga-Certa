package com.rychlewski.vagacerta.service;

import com.rychlewski.vagacerta.dto.request.LoginRequest;
import com.rychlewski.vagacerta.dto.response.TokenResponse;
import com.rychlewski.vagacerta.entity.User;
import com.rychlewski.vagacerta.exception.InvalidCredentialsException;
import com.rychlewski.vagacerta.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final String dummyPasswordHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyPasswordHash = passwordEncoder.encode("hash-falso-para-igualar-o-tempo");
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        if (CredentialRules.exceedsBcryptLimit(request.password())) {
            throw new InvalidCredentialsException();
        }

        Optional<User> user = userRepository.findByEmail(CredentialRules.normalizeEmail(request.email()));

        String hashToCheck = user.map(User::getPasswordHash).orElse(dummyPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hashToCheck);

        if (user.isEmpty() || !passwordMatches) {
            throw new InvalidCredentialsException();
        }
        return tokenService.generateToken(user.get());
    }
}
