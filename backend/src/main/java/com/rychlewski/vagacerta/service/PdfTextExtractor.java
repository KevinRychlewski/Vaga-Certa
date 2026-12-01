package com.rychlewski.vagacerta.service;

import com.rychlewski.vagacerta.exception.InvalidResumeFileException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

@Component
public class PdfTextExtractor {

    private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private static final int MAX_PAGES = 10;

    public String extractText(byte[] pdfBytes) {
        if (!startsWithPdfSignature(pdfBytes)) {
            throw new InvalidResumeFileException("O arquivo enviado não é um PDF.");
        }

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            if (document.getNumberOfPages() > MAX_PAGES) {
                throw new InvalidResumeFileException(
                        "O currículo pode ter no máximo " + MAX_PAGES + " páginas.");
            }

            String text = new PDFTextStripper().getText(document).replace("\u0000", "");
            if (text.isBlank()) {
                throw new InvalidResumeFileException(
                        "Este PDF não tem texto selecionável (parece escaneado ou feito de imagens). "
                                + "Exporte o currículo direto do editor de texto e envie de novo.");
            }
            return text.strip();

        } catch (InvalidPasswordException e) {
            throw new InvalidResumeFileException("Este PDF está protegido por senha. Envie uma versão sem senha.");
        } catch (IOException e) {
            throw new InvalidResumeFileException("Não foi possível ler este PDF. O arquivo pode estar corrompido.");
        }
    }

    private static boolean startsWithPdfSignature(byte[] bytes) {
        return bytes != null
                && bytes.length >= PDF_SIGNATURE.length
                && Arrays.equals(bytes, 0, PDF_SIGNATURE.length, PDF_SIGNATURE, 0, PDF_SIGNATURE.length);
    }
}
