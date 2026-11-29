package com.rychlewski.vagacerta.service;

import com.rychlewski.vagacerta.dto.request.RegisterUserRequest;
import com.rychlewski.vagacerta.dto.response.UserResponse;
import com.rychlewski.vagacerta.entity.User;
import com.rychlewski.vagacerta.exception.EmailAlreadyInUseException;
import com.rychlewski.vagacerta.exception.PasswordTooLongException;
import com.rychlewski.vagacerta.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    @DisplayName("Salva o usuário com e-mail normalizado e senha com hash")
    void register_savesUserWithNormalizedEmailAndHashedPassword() {
        // Arrange
        RegisterUserRequest request = new RegisterUserRequest(
                "Kevin Teste", "  Kevin.Teste@EXEMPLO.com  ", "senhaSegura123");
        when(userRepository.existsByEmail("kevin.teste@exemplo.com")).thenReturn(false);
        when(passwordEncoder.encode("senhaSegura123")).thenReturn("hash-falso");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        userService.register(request);

        // Assert
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User savedUser = captor.getValue();
        assertThat(savedUser.getName()).isEqualTo("Kevin Teste");
        assertThat(savedUser.getEmail()).isEqualTo("kevin.teste@exemplo.com");
        assertThat(savedUser.getPasswordHash()).isEqualTo("hash-falso");
    }

    @Test
    @DisplayName("Devolve a resposta montada a partir do usuário retornado pelo save")
    void register_returnsResponseBuiltFromSavedUser() {
        // Arrange
        UUID generatedId = UUID.randomUUID();
        RegisterUserRequest request = new RegisterUserRequest(
                "Kevin Teste", "kevin.teste@exemplo.com", "senhaSegura123");
        when(userRepository.existsByEmail("kevin.teste@exemplo.com")).thenReturn(false);
        when(passwordEncoder.encode("senhaSegura123")).thenReturn("hash-falso");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(generatedId);
            return user;
        });

        // Act
        UserResponse response = userService.register(request);

        // Assert
        assertThat(response.id()).isEqualTo(generatedId);
        assertThat(response.name()).isEqualTo("Kevin Teste");
        assertThat(response.email()).isEqualTo("kevin.teste@exemplo.com");
    }

    @Test
    @DisplayName("Recusa e-mail já cadastrado, mesmo escrito com maiúsculas, e não salva")
    void register_throwsEmailAlreadyInUse_whenNormalizedEmailExists() {
        // Arrange
        RegisterUserRequest request = new RegisterUserRequest(
                "Kevin Teste", "Kevin.Teste@EXEMPLO.com", "senhaSegura123");
        when(userRepository.existsByEmail("kevin.teste@exemplo.com")).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(EmailAlreadyInUseException.class);
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("Recusa senha acima de 72 bytes sem consultar o banco")
    void register_throwsPasswordTooLong_whenPasswordExceeds72Bytes() {
        // Arrange: "ç" ocupa 2 bytes em UTF-8, então 37 deles = 74 bytes
        String password = "ç".repeat(37);
        RegisterUserRequest request = new RegisterUserRequest(
                "Kevin Teste", "kevin.teste@exemplo.com", password);

        // Act + Assert
        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(PasswordTooLongException.class);
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Aceita senha com exatamente 72 bytes")
    void register_acceptsPassword_whenPasswordHasExactly72Bytes() {
        // Arrange: 36 x "ç" = 72 bytes, o limite exato
        String password = "ç".repeat(36);
        RegisterUserRequest request = new RegisterUserRequest(
                "Kevin Teste", "kevin.teste@exemplo.com", password);
        when(userRepository.existsByEmail("kevin.teste@exemplo.com")).thenReturn(false);
        when(passwordEncoder.encode(password)).thenReturn("hash-falso");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        UserResponse response = userService.register(request);

        // Assert
        assertThat(response.email()).isEqualTo("kevin.teste@exemplo.com");
        verify(passwordEncoder).encode(password);
    }
}
