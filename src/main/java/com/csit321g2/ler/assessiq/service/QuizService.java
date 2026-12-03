package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.ForbiddenException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.User;
import java.time.LocalDateTime;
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
        existing.setRandomizeOrder(updated.isRandomizeOrder());
        existing.setCloseAt(updated.getCloseAt());
        if (updated.getSchoolClass() != null) {
            existing.setSchoolClass(classService.getById(Refs.requireId(updated.getSchoolClass(), "schoolClass")));
        }
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }

    /** Closes the quiz now: students can no longer start it and may review their answers. */
    public Quiz close(User teacher, Long id) {
        Quiz quiz = getById(id);
        assertOwner(teacher, quiz);
        quiz.setCloseAt(LocalDateTime.now());
        return repository.save(quiz);
    }

    public Quiz reopen(User teacher, Long id) {
        Quiz quiz = getById(id);
        assertOwner(teacher, quiz);
        quiz.setCloseAt(null);
        return repository.save(quiz);
    }

    private void assertOwner(User teacher, Quiz quiz) {
        if (!quiz.getSchoolClass().getTeacher().getId().equals(teacher.getId())) {
            throw new ForbiddenException("You do not own this quiz");
        }
    }
}
