package com.csit321g2.ler.assessiq.controller;

import com.csit321g2.ler.assessiq.dto.Dtos.AttemptResult;
import com.csit321g2.ler.assessiq.dto.Dtos.AttemptReview;
import com.csit321g2.ler.assessiq.dto.Dtos.AttemptSummary;
import com.csit321g2.ler.assessiq.dto.Dtos.JoinClassRequest;
import com.csit321g2.ler.assessiq.dto.Dtos.StartAttemptResponse;
import com.csit321g2.ler.assessiq.dto.Dtos.SubmitRequest;
import com.csit321g2.ler.assessiq.model.Enrollment;
import com.csit321g2.ler.assessiq.model.Quiz;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.service.QuizTakingService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Everything a student does: join a class, take a timed quiz, get the auto-graded score. */
@RestController
@RequestMapping("/api/student")
public class StudentController {

    private final QuizTakingService service;

    public StudentController(QuizTakingService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public User me(@RequestAttribute("currentUser") User current) {
        return current;
    }

    @PostMapping("/classes/join")
    public ResponseEntity<Enrollment> joinClass(@Valid @RequestBody JoinClassRequest request,
                                                @RequestAttribute("currentUser") User current) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.joinClass(current, request.sectionCode()));
    }

    @GetMapping("/quizzes")
    public List<Quiz> availableQuizzes(@RequestAttribute("currentUser") User current) {
        return service.getAvailableQuizzes(current);
    }

    @PostMapping("/quizzes/{quizId}/start")
    public ResponseEntity<StartAttemptResponse> start(@PathVariable Long quizId,
                                                      @RequestAttribute("currentUser") User current) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.startAttempt(current, quizId));
    }

    @PostMapping("/attempts/{attemptId}/submit")
    public AttemptResult submit(@PathVariable Long attemptId, @Valid @RequestBody SubmitRequest request,
                                @RequestAttribute("currentUser") User current) {
        return service.submitAttempt(current, attemptId, request);
    }

    @GetMapping("/attempts")
    public List<AttemptSummary> myAttempts(@RequestAttribute("currentUser") User current) {
        return service.getMyAttempts(current);
    }

    @GetMapping("/attempts/{attemptId}")
    public AttemptResult myAttempt(@PathVariable Long attemptId, @RequestAttribute("currentUser") User current) {
        return service.getMyAttempt(current, attemptId);
    }

    /** Correct answers next to the student's own; only after the teacher has closed the quiz. */
    @GetMapping("/attempts/{attemptId}/review")
    public AttemptReview review(@PathVariable Long attemptId, @RequestAttribute("currentUser") User current) {
        return service.getReview(current, attemptId);
    }
}
