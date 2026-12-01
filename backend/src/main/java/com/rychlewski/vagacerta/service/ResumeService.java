package com.rychlewski.vagacerta.service;

import com.rychlewski.vagacerta.dto.response.ResumeResponse;
import com.rychlewski.vagacerta.entity.Resume;
import com.rychlewski.vagacerta.exception.ResumeNotFoundException;
import com.rychlewski.vagacerta.exception.UserNotFoundException;
import com.rychlewski.vagacerta.repository.ResumeRepository;
import com.rychlewski.vagacerta.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ResumeService {

    private final ResumeRepository resumeRepository;
    private final UserRepository userRepository;
    private final PdfTextExtractor pdfTextExtractor;

    @Transactional
    public ResumeResponse upload(UUID userId, byte[] pdfBytes) {
        String text = pdfTextExtractor.extractText(pdfBytes);

        Resume resume = resumeRepository.findByUserId(userId)
                .orElseGet(() -> newResumeFor(userId));
        resume.setExtractedText(text);

        Resume saved = resumeRepository.saveAndFlush(resume);
        return ResumeResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ResumeResponse findByUser(UUID userId) {
        return resumeRepository.findByUserId(userId)
                .map(ResumeResponse::from)
                .orElseThrow(ResumeNotFoundException::new);
    }

    private Resume newResumeFor(UUID userId) {
        if (!userRepository.existsById(userId)) {
            throw new UserNotFoundException();
        }
        Resume resume = new Resume();
        resume.setUser(userRepository.getReferenceById(userId));
        return resume;
    }
}
