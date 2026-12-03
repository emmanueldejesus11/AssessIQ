package com.csit321g2.ler.assessiq.controller;

import com.csit321g2.ler.assessiq.model.Quiz;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.service.QuizService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Closing a quiz stops new attempts and unlocks the answer review for students. */
@RestController
@RequestMapping("/api/quizzes/{quizId}")
public class QuizActionController {

    private final QuizService service;

    public QuizActionController(QuizService service) {
        this.service = service;
    }

    @PostMapping("/close")
    public Quiz close(@PathVariable Long quizId, @RequestAttribute("currentUser") User current) {
        return service.close(current, quizId);
    }

    @PostMapping("/reopen")
    public Quiz reopen(@PathVariable Long quizId, @RequestAttribute("currentUser") User current) {
        return service.reopen(current, quizId);
    }
}
