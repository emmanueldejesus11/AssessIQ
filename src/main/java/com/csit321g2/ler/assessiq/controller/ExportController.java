package com.csit321g2.ler.assessiq.controller;

import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.service.ExportService;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Should-have: teachers export quiz results as CSV. */
@RestController
@RequestMapping("/api/export")
public class ExportController {

    private final ExportService service;

    public ExportController(ExportService service) {
        this.service = service;
    }

    @GetMapping("/quizzes/{quizId}/results.csv")
    public ResponseEntity<String> quizResults(@PathVariable Long quizId, @RequestAttribute("currentUser") User current) {
        return csv("quiz-" + quizId + "-results.csv", service.quizResultsCsv(current, quizId));
    }

    @GetMapping("/classes/{classId}/results.csv")
    public ResponseEntity<String> classResults(@PathVariable Long classId, @RequestAttribute("currentUser") User current) {
        return csv("class-" + classId + "-results.csv", service.classResultsCsv(current, classId));
    }

    private ResponseEntity<String> csv(String filename, String body) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
