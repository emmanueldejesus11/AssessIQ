package com.csit321g2.ler.assessiq.controller;

import com.csit321g2.ler.assessiq.model.*;
import com.csit321g2.ler.assessiq.service.ChoiceService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/choices")
public class ChoiceController {

    private final ChoiceService service;

    public ChoiceController(ChoiceService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Choice> create(@Valid @RequestBody Choice body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
    }

    @GetMapping
    public List<Choice> getAll() {
        return service.getAll();
    }

    @GetMapping("/{id}")
    public Choice getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @PutMapping("/{id}")
    public Choice update(@PathVariable Long id, @Valid @RequestBody Choice body) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/by-question/{questionId}")
    public List<Choice> getByQuestion(@PathVariable Long questionId) {
        return service.getByQuestion(questionId);
    }
}
