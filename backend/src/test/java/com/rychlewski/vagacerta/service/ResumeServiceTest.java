package com.rychlewski.vagacerta.service;

import com.rychlewski.vagacerta.dto.response.ResumeResponse;
import com.rychlewski.vagacerta.entity.Resume;
import com.rychlewski.vagacerta.entity.User;
import com.rychlewski.vagacerta.exception.InvalidResumeFileException;
import com.rychlewski.vagacerta.exception.ResumeNotFoundException;
import com.rychlewski.vagacerta.exception.UserNotFoundException;
import com.rychlewski.vagacerta.repository.ResumeRepository;
import com.rychlewski.vagacerta.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumeServiceTest {

    private static final byte[] PDF_BYTES = {1, 2, 3};

    @Mock
    private ResumeRepository resumeRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PdfTextExtractor pdfTextExtractor;

    @InjectMocks
    private ResumeService resumeService;

    @Test
    @DisplayName("Primeiro upload cria um currículo ligado ao usuário")
    void upload_createsResume_whenUserHasNone() {
        // Arrange
        UUID userId = UUID.randomUUID();
        User userReference = new User();
        when(pdfTextExtractor.extractText(PDF_BYTES)).thenReturn("Java Spring");
        when(resumeRepository.findByUserId(userId)).thenReturn(Optional.empty());
        when(userRepository.existsById(userId)).thenReturn(true);
        when(userRepository.getReferenceById(userId)).thenReturn(userReference);
        when(resumeRepository.saveAndFlush(any(Resume.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ResumeResponse response = resumeService.upload(userId, PDF_BYTES);

        // Assert
        ArgumentCaptor<Resume> captor = ArgumentCaptor.forClass(Resume.class);
        verify(resumeRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getUser()).isSameAs(userReference);
        assertThat(response.extractedText()).isEqualTo("Java Spring");
    }

    @Test
    @DisplayName("Novo upload substitui o texto do currículo existente, sem criar outro")
    void upload_replacesText_whenUserAlreadyHasResume() {
        // Arrange
        UUID userId = UUID.randomUUID();
        Resume existing = new Resume();
        existing.setExtractedText("texto antigo");
        when(pdfTextExtractor.extractText(PDF_BYTES)).thenReturn("texto novo");
        when(resumeRepository.findByUserId(userId)).thenReturn(Optional.of(existing));
        when(resumeRepository.saveAndFlush(existing)).thenReturn(existing);

        // Act
        ResumeResponse response = resumeService.upload(userId, PDF_BYTES);

        // Assert
        assertThat(response.extractedText()).isEqualTo("texto novo");
        verify(userRepository, never()).getReferenceById(any());
    }

    @Test
    @DisplayName("PDF inválido não toca no banco")
    void upload_doesNotTouchDatabase_whenPdfIsInvalid() {
        // Arrange
        UUID userId = UUID.randomUUID();
        when(pdfTextExtractor.extractText(PDF_BYTES)).thenThrow(new InvalidResumeFileException("inválido"));

        // Act + Assert
        assertThatThrownBy(() -> resumeService.upload(userId, PDF_BYTES))
                .isInstanceOf(InvalidResumeFileException.class);
        verifyNoInteractions(resumeRepository, userRepository);
    }

    @Test
    @DisplayName("Upload de usuário que não existe mais é recusado")
    void upload_throwsUserNotFound_whenUserWasDeleted() {
        // Arrange
        UUID userId = UUID.randomUUID();
        when(pdfTextExtractor.extractText(PDF_BYTES)).thenReturn("Java Spring");
        when(resumeRepository.findByUserId(userId)).thenReturn(Optional.empty());
        when(userRepository.existsById(userId)).thenReturn(false);

        // Act + Assert
        assertThatThrownBy(() -> resumeService.upload(userId, PDF_BYTES))
                .isInstanceOf(UserNotFoundException.class);
        verify(resumeRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Buscar currículo de quem não enviou nenhum lança 404")
    void findByUser_throwsResumeNotFound_whenUserHasNone() {
        // Arrange
        UUID userId = UUID.randomUUID();
        when(resumeRepository.findByUserId(userId)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> resumeService.findByUser(userId))
                .isInstanceOf(ResumeNotFoundException.class);
    }
}
