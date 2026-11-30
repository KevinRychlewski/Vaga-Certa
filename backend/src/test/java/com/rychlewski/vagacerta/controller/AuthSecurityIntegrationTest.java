package com.rychlewski.vagacerta.controller;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.rychlewski.vagacerta.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "DB_URL=jdbc:postgresql://substituido-pelo-testcontainers",
        "DB_USERNAME=substituido-pelo-testcontainers",
        "DB_PASSWORD=substituido-pelo-testcontainers",
        "JWT_SECRET=segredo-apenas-para-testes-com-mais-de-32-bytes"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthSecurityIntegrationTest {

    private static final String PASSWORD = "senhaSegura123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Test
    @DisplayName("Fluxo completo: cadastro, login e /me com token válido")
    void registerLoginAndMe_withValidToken_returnsOwnData() throws Exception {
        // Arrange
        String email = uniqueEmail();
        register(email);
        String token = login(email);

        // Act + Assert
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("Cadastro nunca devolve senha nem hash na resposta")
    void register_responseNeverContainsPassword() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(uniqueEmail())))
                .andExpect(status().isCreated())
                .andExpect(content().string(not(containsString(PASSWORD))))
                .andExpect(content().string(not(containsString("$2a$"))));
    }

    @Test
    @DisplayName("/me sem token responde 401 em ProblemDetail com WWW-Authenticate")
    void me_withoutToken_returns401ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.title").value("Não autenticado"));
    }

    @Test
    @DisplayName("Token adulterado (assinatura não bate) é recusado")
    void me_withTamperedToken_returns401() throws Exception {
        // Arrange
        String email = uniqueEmail();
        register(email);
        String token = login(email);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        // Act + Assert
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token assinado com outro segredo (falsificado) é recusado")
    void me_withTokenSignedByAnotherSecret_returns401() throws Exception {
        // Arrange
        byte[] otherSecret = "segredo-do-atacante-com-mais-de-32-bytes!!".getBytes(StandardCharsets.UTF_8);
        JwtEncoder attackerEncoder = new NimbusJwtEncoder(
                new ImmutableSecret<>(new SecretKeySpec(otherSecret, "HmacSHA256")));
        String forged = encode(attackerEncoder, UUID.randomUUID().toString(), Instant.now().plus(1, ChronoUnit.HOURS));

        // Act + Assert
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token vencido é recusado")
    void me_withExpiredToken_returns401() throws Exception {
        // Arrange: assinado com o segredo certo, mas venceu há 10 minutos
        String expired = encode(jwtEncoder, UUID.randomUUID().toString(), Instant.now().minus(10, ChronoUnit.MINUTES));

        // Act + Assert
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token sem assinatura (alg: none) é recusado")
    void me_withUnsignedAlgNoneToken_returns401() throws Exception {
        // Arrange: ataque clássico, um token que diz "não tenho assinatura"
        Base64.Encoder base64 = Base64.getUrlEncoder().withoutPadding();
        String header = base64.encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        long exp = Instant.now().plus(1, ChronoUnit.HOURS).getEpochSecond();
        String payload = base64.encodeToString(
                ("{\"sub\":\"" + UUID.randomUUID() + "\",\"exp\":" + exp + "}").getBytes(StandardCharsets.UTF_8));
        String unsigned = header + "." + payload + ".";

        // Act + Assert
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + unsigned))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Senha errada e e-mail inexistente dão exatamente a mesma resposta")
    void login_wrongPasswordAndUnknownEmail_returnIdenticalResponses() throws Exception {
        // Arrange
        String email = uniqueEmail();
        register(email);

        // Act
        String wrongPassword = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, "senhaErrada999")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(uniqueEmail(), PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        // Assert
        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    @Test
    @DisplayName("Rota sem regra explícita exige token")
    void unknownProtectedRoute_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    private void register(String email) throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email)))
                .andExpect(status().isCreated());
    }

    private String login(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private static String encode(JwtEncoder encoder, String subject, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(subject)
                .issuedAt(expiresAt.minus(1, ChronoUnit.HOURS))
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String uniqueEmail() {
        return "teste-" + UUID.randomUUID() + "@exemplo.com";
    }

    private static String registerBody(String email) {
        return """
                {"name": "Kevin Teste", "email": "%s", "password": "%s"}
                """.formatted(email, PASSWORD);
    }

    private static String loginBody(String email, String password) {
        return """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
    }
}
