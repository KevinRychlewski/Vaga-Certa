package com.rychlewski.vagacerta.service;

import com.rychlewski.vagacerta.dto.request.RegisterUserRequest;
import com.rychlewski.vagacerta.dto.response.UserResponse;
import com.rychlewski.vagacerta.entity.User;
import com.rychlewski.vagacerta.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UserResponse register(RegisterUserRequest request) {
        User user = new User();
        user.setName(request.name());
        user.setEmail(request.email().strip().toLowerCase(Locale.ROOT));
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Senha muito longa. Use menos caracteres especiais ou emoji");
        }
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new IllegalArgumentException("Usuário " + user.getEmail() + " já está em uso.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        User usuarioSalvo = userRepository.save(user);
        return UserResponse.from(usuarioSalvo);
    }

}
