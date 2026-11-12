package com.csit321g2.ler.assessiq.controller;

import com.csit321g2.ler.assessiq.model.SchoolClass;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.service.SchoolClassService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/classes")
public class SchoolClassController {

    private final SchoolClassService service;

    public SchoolClassController(SchoolClassService service) {
        this.service = service;
    }

    /** If the body has no "teacher", the logged-in teacher becomes the owner. */
    @PostMapping
    public ResponseEntity<SchoolClass> create(@Valid @RequestBody SchoolClass body,
                                              @RequestAttribute("currentUser") User current) {
        if (body.getTeacher() == null) {
            body.setTeacher(current);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
    }

    @GetMapping
    public List<SchoolClass> getAll() {
        return service.getAll();
    }

    @GetMapping("/mine")
    public List<SchoolClass> mine(@RequestAttribute("currentUser") User current) {
        return service.getByTeacher(current.getId());
    }

    @GetMapping("/{id}")
    public SchoolClass getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @PutMapping("/{id}")
    public SchoolClass update(@PathVariable Long id, @Valid @RequestBody SchoolClass body) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
