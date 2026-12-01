package com.rychlewski.vagacerta.service;

import com.rychlewski.vagacerta.exception.InvalidResumeFileException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfTextExtractorTest {

    private final PdfTextExtractor extractor = new PdfTextExtractor();

    @Test
    @DisplayName("Extrai o texto de um PDF válido")
    void extractText_returnsText_whenPdfHasText() throws IOException {
        // Arrange
        byte[] pdf = buildPdf("Java Spring Boot PostgreSQL", 1, false);

        // Act
        String text = extractor.extractText(pdf);

        // Assert
        assertThat(text).isEqualTo("Java Spring Boot PostgreSQL");
    }

    @Test
    @DisplayName("Usa sempre \\n como quebra de linha, em qualquer sistema operacional")
    void extractText_usesUnixLineSeparator() throws IOException {
        // Arrange: um PDF com duas linhas de texto
        byte[] pdf;
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText("Primeira linha");
                content.newLineAtOffset(0, -20);
                content.showText("Segunda linha");
                content.endText();
            }
            document.save(out);
            pdf = out.toByteArray();
        }

        // Act
        String text = extractor.extractText(pdf);

        // Assert
        assertThat(text).isEqualTo("Primeira linha\nSegunda linha");
    }

    @Test
    @DisplayName("Recusa arquivo que não começa com %PDF-")
    void extractText_rejects_whenFileIsNotPdf() {
        byte[] notPdf = "isto é um arquivo de texto".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> extractor.extractText(notPdf))
                .isInstanceOf(InvalidResumeFileException.class)
                .hasMessageContaining("não é um PDF");
    }

    @Test
    @DisplayName("Recusa arquivo vazio ou menor que a assinatura")
    void extractText_rejects_whenFileIsTooShort() {
        assertThatThrownBy(() -> extractor.extractText(new byte[0]))
                .isInstanceOf(InvalidResumeFileException.class);
        assertThatThrownBy(() -> extractor.extractText("%PD".getBytes(StandardCharsets.US_ASCII)))
                .isInstanceOf(InvalidResumeFileException.class);
    }

    @Test
    @DisplayName("Recusa arquivo com assinatura de PDF mas conteúdo corrompido")
    void extractText_rejects_whenPdfIsCorrupted() {
        byte[] corrupted = "%PDF-1.7\nlixo que não é um PDF".getBytes(StandardCharsets.US_ASCII);

        assertThatThrownBy(() -> extractor.extractText(corrupted))
                .isInstanceOf(InvalidResumeFileException.class)
                .hasMessageContaining("corrompido");
    }

    @Test
    @DisplayName("Recusa PDF sem texto (escaneado)")
    void extractText_rejects_whenPdfHasNoText() throws IOException {
        byte[] blankPdf = buildPdf(null, 1, false);

        assertThatThrownBy(() -> extractor.extractText(blankPdf))
                .isInstanceOf(InvalidResumeFileException.class)
                .hasMessageContaining("texto selecionável");
    }

    @Test
    @DisplayName("Recusa PDF protegido por senha")
    void extractText_rejects_whenPdfIsPasswordProtected() throws IOException {
        byte[] protectedPdf = buildPdf("Texto secreto", 1, true);

        assertThatThrownBy(() -> extractor.extractText(protectedPdf))
                .isInstanceOf(InvalidResumeFileException.class)
                .hasMessageContaining("senha");
    }

    @Test
    @DisplayName("Aceita exatamente 10 páginas e recusa 11")
    void extractText_enforcesPageLimit() throws IOException {
        byte[] tenPages = buildPdf("Pagina", 10, false);
        byte[] elevenPages = buildPdf("Pagina", 11, false);

        assertThat(extractor.extractText(tenPages)).contains("Pagina");
        assertThatThrownBy(() -> extractor.extractText(elevenPages))
                .isInstanceOf(InvalidResumeFileException.class)
                .hasMessageContaining("10 páginas");
    }

    @Test
    @DisplayName("Recusa PDF com texto acima de 50 mil caracteres")
    void extractText_rejects_whenTextIsTooLong() throws IOException {
        // Arrange: 10 páginas x 6000 caracteres = 60 mil, dentro do limite de páginas
        byte[] hugeText = buildPdf("a".repeat(6000), 10, false);

        // Act + Assert
        assertThatThrownBy(() -> extractor.extractText(hugeText))
                .isInstanceOf(InvalidResumeFileException.class)
                .hasMessageContaining("longo demais");
    }

    private static byte[] buildPdf(String text, int pages, boolean withPassword) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) {
                PDPage page = new PDPage();
                document.addPage(page);
                if (text != null) {
                    try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                        content.beginText();
                        content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                        content.newLineAtOffset(50, 700);
                        content.showText(text);
                        content.endText();
                    }
                }
            }
            if (withPassword) {
                document.protect(new StandardProtectionPolicy("dono", "usuario", new AccessPermission()));
            }
            document.save(out);
            return out.toByteArray();
        }
    }
}
