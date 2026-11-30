package com.rychlewski.vagacerta.service;

import com.rychlewski.vagacerta.dto.request.LoginRequest;
import com.rychlewski.vagacerta.dto.response.TokenResponse;
import com.rychlewski.vagacerta.entity.User;
import com.rychlewski.vagacerta.exception.InvalidCredentialsException;
import com.rychlewski.vagacerta.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String DUMMY_HASH = "hash-falso";
    private static final String REAL_HASH = "hash-real";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenReturn(DUMMY_HASH);
        authService = new AuthService(userRepository, passwordEncoder, tokenService);
    }

    @Test
    @DisplayName("Login correto, com e-mail sujo, devolve o token")
    void login_returnsToken_whenCredentialsAreValid() {
        // Arrange
        User user = userWithHash(REAL_HASH);
        TokenResponse expected = TokenResponse.bearer("token", 3600);
        when(userRepository.findByEmail("kevin.teste@exemplo.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("senhaSegura123", REAL_HASH)).thenReturn(true);
        when(tokenService.generateToken(user)).thenReturn(expected);

        // Act
        TokenResponse response = authService.login(new LoginRequest("  Kevin.Teste@EXEMPLO.com ", "senhaSegura123"));

        // Assert
        assertThat(response).isEqualTo(expected);
    }

    @Test
    @DisplayName("Senha errada lança credenciais inválidas e não gera token")
    void login_throwsInvalidCredentials_whenPasswordIsWrong() {
        // Arrange
        when(userRepository.findByEmail("kevin.teste@exemplo.com")).thenReturn(Optional.of(userWithHash(REAL_HASH)));
        when(passwordEncoder.matches("senhaErrada999", REAL_HASH)).thenReturn(false);

        // Act + Assert
        assertThatThrownBy(() -> authService.login(new LoginRequest("kevin.teste@exemplo.com", "senhaErrada999")))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(tokenService, never()).generateToken(any());
    }

    @Test
    @DisplayName("E-mail inexistente ainda roda o BCrypt com o hash falso (mesmo tempo de resposta)")
    void login_stillChecksDummyHash_whenEmailDoesNotExist() {
        // Arrange
        when(userRepository.findByEmail("naoexiste@exemplo.com")).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> authService.login(new LoginRequest("naoexiste@exemplo.com", "senhaSegura123")))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(passwordEncoder).matches("senhaSegura123", DUMMY_HASH);
        verify(tokenService, never()).generateToken(any());
    }

    @Test
    @DisplayName("Senha acima de 72 bytes é recusada sem consultar o banco")
    void login_throwsInvalidCredentials_whenPasswordExceeds72Bytes() {
        // Arrange: 37 x "ç" = 74 bytes
        LoginRequest request = new LoginRequest("kevin.teste@exemplo.com", "ç".repeat(37));

        // Act + Assert
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(userRepository, tokenService);
    }

    private static User userWithHash(String hash) {
        User user = new User();
        user.setEmail("kevin.teste@exemplo.com");
        user.setPasswordHash(hash);
        return user;
    }
}
