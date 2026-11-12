package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Quiz;
import com.csit321g2.ler.assessiq.repository.QuizRepository;
import com.csit321g2.ler.assessiq.util.Refs;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class QuizService {

    private final QuizRepository repository;
    private final SchoolClassService classService;

    public QuizService(QuizRepository repository, SchoolClassService classService) {
        this.repository = repository;
        this.classService = classService;
    }

    public Quiz create(Quiz quiz) {
        quiz.setId(null);
        quiz.setSchoolClass(classService.getById(Refs.requireId(quiz.getSchoolClass(), "schoolClass")));
        return repository.save(quiz);
    }

    public List<Quiz> getAll() {
        return repository.findAll();
    }

    public List<Quiz> getByClass(Long classId) {
        return repository.findBySchoolClassId(classId);
    }

    public Quiz getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz not found: " + id));
    }

    public Quiz update(Long id, Quiz updated) {
        Quiz existing = getById(id);
        existing.setTitle(updated.getTitle());
        existing.setTimeLimitMinutes(updated.getTimeLimitMinutes());
        existing.setPublished(updated.isPublished());
        if (updated.getSchoolClass() != null) {
            existing.setSchoolClass(classService.getById(Refs.requireId(updated.getSchoolClass(), "schoolClass")));
        }
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }
}
