package com.rychlewski.vagacerta.dto.response;

import com.rychlewski.vagacerta.entity.Resume;

import java.time.Instant;
import java.util.UUID;

public record ResumeResponse(UUID id, String extractedText, Instant updatedAt) {

    public static ResumeResponse from(Resume resume) {
        return new ResumeResponse(resume.getId(), resume.getExtractedText(), resume.getUpdatedAt());
    }
}
