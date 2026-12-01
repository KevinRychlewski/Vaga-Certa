package com.rychlewski.vagacerta.controller;

import com.rychlewski.vagacerta.dto.response.ResumeResponse;
import com.rychlewski.vagacerta.service.ResumeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/resume")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResumeResponse> upload(@AuthenticationPrincipal Jwt jwt,
                                                 @RequestParam("file") MultipartFile file) throws IOException {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(resumeService.upload(userId, file.getBytes()));
    }

    @GetMapping
    public ResponseEntity<ResumeResponse> get(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(resumeService.findByUser(userId));
    }
}
