package com.rychlewski.vagacerta.service;

import com.rychlewski.vagacerta.dto.request.RegisterUserRequest;
import com.rychlewski.vagacerta.dto.response.UserResponse;
import com.rychlewski.vagacerta.entity.User;
import com.rychlewski.vagacerta.exception.EmailAlreadyInUseException;
import com.rychlewski.vagacerta.exception.PasswordTooLongException;
import com.rychlewski.vagacerta.exception.UserNotFoundException;
import com.rychlewski.vagacerta.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UserResponse register(RegisterUserRequest request) {
        User user = new User();
        user.setName(request.name());
        user.setEmail(CredentialRules.normalizeEmail(request.email()));
        if (CredentialRules.exceedsBcryptLimit(request.password())) {
            throw new PasswordTooLongException("Senha muito longa. Use menos caracteres especiais ou emoji");
        }
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new EmailAlreadyInUseException("Este e-mail já está cadastrado");
        }
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        User usuarioSalvo = userRepository.save(user);
        return UserResponse.from(usuarioSalvo);
    }

    @Transactional(readOnly = true)
    public UserResponse findById(UUID id) {
        return userRepository.findById(id)
                .map(UserResponse::from)
                .orElseThrow(UserNotFoundException::new);
    }
}
