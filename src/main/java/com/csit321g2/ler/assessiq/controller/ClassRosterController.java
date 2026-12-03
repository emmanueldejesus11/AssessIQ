package com.csit321g2.ler.assessiq.controller;

import com.csit321g2.ler.assessiq.dto.Dtos.AddStudentRequest;
import com.csit321g2.ler.assessiq.model.Enrollment;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.service.EnrollmentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Should-have: teachers organize students into their classes/sections. */
@RestController
@RequestMapping("/api/classes/{classId}/students")
public class ClassRosterController {

    private final EnrollmentService service;

    public ClassRosterController(EnrollmentService service) {
        this.service = service;
    }

    @GetMapping
    public List<User> roster(@PathVariable Long classId, @RequestAttribute("currentUser") User current) {
        return service.getStudents(current, classId);
    }

    @PostMapping
    public ResponseEntity<Enrollment> add(@PathVariable Long classId, @Valid @RequestBody AddStudentRequest request,
                                          @RequestAttribute("currentUser") User current) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.enrollByEmail(current, classId, request.email()));
    }

    @DeleteMapping("/{studentId}")
    public ResponseEntity<Void> remove(@PathVariable Long classId, @PathVariable Long studentId,
                                       @RequestAttribute("currentUser") User current) {
        service.removeStudent(current, classId, studentId);
        return ResponseEntity.noContent().build();
    }
}
