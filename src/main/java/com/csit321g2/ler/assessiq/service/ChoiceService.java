package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Choice;
import com.csit321g2.ler.assessiq.repository.ChoiceRepository;
import com.csit321g2.ler.assessiq.util.Refs;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ChoiceService {

    private final ChoiceRepository repository;
    private final QuestionService questionService;

    public ChoiceService(ChoiceRepository repository, QuestionService questionService) {
        this.repository = repository;
        this.questionService = questionService;
    }

    public Choice create(Choice choice) {
        choice.setId(null);
        choice.setQuestion(questionService.getById(Refs.requireId(choice.getQuestion(), "question")));
        return repository.save(choice);
    }

    public List<Choice> getAll() {
        return repository.findAll();
    }

    public List<Choice> getByQuestion(Long questionId) {
        return repository.findByQuestionId(questionId);
    }

    public Choice getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Choice not found: " + id));
    }

    public Choice update(Long id, Choice updated) {
        Choice existing = getById(id);
        existing.setChoiceText(updated.getChoiceText());
        existing.setCorrect(updated.isCorrect());
        if (updated.getQuestion() != null) {
            existing.setQuestion(questionService.getById(Refs.requireId(updated.getQuestion(), "question")));
        }
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }
}
