package com.rychlewski.vagacerta.controller;

import com.jayway.jsonpath.JsonPath;
import com.rychlewski.vagacerta.TestcontainersConfiguration;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class ResumeIntegrationTest {

    private static final String PASSWORD = "senhaSegura123";

    @Autowired
    private MockMvc mockMvc;

    private String bearerToken;

    @BeforeEach
    void registerAndLogin() throws Exception {
        String email = "curriculo-" + UUID.randomUUID() + "@exemplo.com";
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Kevin Teste", "email": "%s", "password": "%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated());
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        bearerToken = "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    @Test
    @DisplayName("Upload devolve o texto extraído e o GET devolve o mesmo texto")
    void upload_thenGet_returnsExtractedText() throws Exception {
        mockMvc.perform(upload(pdfFile("Java Spring Boot")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extractedText").value("Java Spring Boot"));

        mockMvc.perform(get("/api/resume").header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extractedText").value("Java Spring Boot"));
    }

    @Test
    @DisplayName("Segundo upload substitui o primeiro, mantendo o mesmo currículo")
    void secondUpload_replacesFirst() throws Exception {
        String firstId = JsonPath.read(mockMvc.perform(upload(pdfFile("Versao antiga")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");

        mockMvc.perform(upload(pdfFile("Versao nova")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(firstId))
                .andExpect(jsonPath("$.extractedText").value("Versao nova"));
    }

    @Test
    @DisplayName("GET antes de enviar currículo responde 404")
    void get_beforeUpload_returns404() throws Exception {
        mockMvc.perform(get("/api/resume").header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Currículo não encontrado"));
    }

    @Test
    @DisplayName("Arquivo que não é PDF responde 422")
    void upload_notPdf_returns422() throws Exception {
        MockMultipartFile fakePdf = new MockMultipartFile(
                "file", "curriculo.pdf", "application/pdf", "não sou um PDF".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(upload(fakePdf))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("O arquivo enviado não é um PDF."));
    }

    @Test
    @DisplayName("Request sem a parte 'file' responde 400 em português")
    void upload_withoutFilePart_returns400() throws Exception {
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/resume")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Arquivo ausente"));
    }

    @Test
    @DisplayName("Upload sem token responde 401")
    void upload_withoutToken_returns401() throws Exception {
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/resume").file(pdfFile("Java")))
                .andExpect(status().isUnauthorized());
    }

    private RequestBuilder upload(MockMultipartFile file) {
        return multipart(HttpMethod.PUT, "/api/resume")
                .file(file)
                .header(HttpHeaders.AUTHORIZATION, bearerToken);
    }

    private static MockMultipartFile pdfFile(String text) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText(text);
                content.endText();
            }
            document.save(out);
            return new MockMultipartFile("file", "curriculo.pdf", "application/pdf", out.toByteArray());
        }
    }
}
