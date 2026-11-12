package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Answer;
import com.csit321g2.ler.assessiq.repository.AnswerRepository;
import com.csit321g2.ler.assessiq.util.Refs;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class AnswerService {

    private final AnswerRepository repository;
    private final AttemptService attemptService;
    private final QuestionService questionService;
    private final ChoiceService choiceService;

    public AnswerService(AnswerRepository repository, AttemptService attemptService,
                         QuestionService questionService, ChoiceService choiceService) {
        this.repository = repository;
        this.attemptService = attemptService;
        this.questionService = questionService;
        this.choiceService = choiceService;
    }

    public Answer create(Answer answer) {
        answer.setId(null);
        answer.setAttempt(attemptService.getById(Refs.requireId(answer.getAttempt(), "attempt")));
        answer.setQuestion(questionService.getById(Refs.requireId(answer.getQuestion(), "question")));
        if (answer.getSelectedChoice() != null) {
            answer.setSelectedChoice(choiceService.getById(Refs.requireId(answer.getSelectedChoice(), "selectedChoice")));
        }
        return repository.save(answer);
    }

    public List<Answer> getAll() {
        return repository.findAll();
    }

    public List<Answer> getByAttempt(Long attemptId) {
        return repository.findByAttemptId(attemptId);
    }

    public Answer getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Answer not found: " + id));
    }

    public Answer update(Long id, Answer updated) {
        Answer existing = getById(id);
        existing.setAnswerText(updated.getAnswerText());
        existing.setCorrect(updated.isCorrect());
        if (updated.getSelectedChoice() != null) {
            existing.setSelectedChoice(choiceService.getById(Refs.requireId(updated.getSelectedChoice(), "selectedChoice")));
        }
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }
}
