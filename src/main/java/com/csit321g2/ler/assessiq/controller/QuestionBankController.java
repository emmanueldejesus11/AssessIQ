package com.csit321g2.ler.assessiq.controller;

import com.csit321g2.ler.assessiq.model.Question;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.service.QuestionBankService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/question-bank")
public class QuestionBankController {

    private final QuestionBankService service;

    public QuestionBankController(QuestionBankService service) {
        this.service = service;
    }

    /** GET /api/question-bank?topicId=1&keyword=sql (both filters optional). */
    @GetMapping
    public List<Question> search(@RequestParam(required = false) Long topicId,
                                 @RequestParam(required = false) String keyword,
                                 @RequestAttribute("currentUser") User current) {
        return service.search(current, topicId, keyword);
    }

    @PostMapping("/{questionId}/copy-to/{quizId}")
    public ResponseEntity<Question> copy(@PathVariable Long questionId, @PathVariable Long quizId,
                                         @RequestAttribute("currentUser") User current) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.copyToQuiz(current, questionId, quizId));
    }
}
