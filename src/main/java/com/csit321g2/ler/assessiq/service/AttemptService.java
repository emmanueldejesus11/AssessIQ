package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.BadRequestException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Attempt;
import com.csit321g2.ler.assessiq.model.Role;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.AttemptRepository;
import com.csit321g2.ler.assessiq.util.Refs;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Plain CRUD over attempts (teacher/admin use). Students take quizzes through QuizTakingService,
 * which also performs the auto-grading.
 */
@Service
public class AttemptService {

    private final AttemptRepository repository;
    private final QuizService quizService;
    private final UserService userService;

    public AttemptService(AttemptRepository repository, QuizService quizService, UserService userService) {
        this.repository = repository;
        this.quizService = quizService;
        this.userService = userService;
    }

    public Attempt create(Attempt attempt) {
        attempt.setId(null);
        attempt.setQuiz(quizService.getById(Refs.requireId(attempt.getQuiz(), "quiz")));
        User student = userService.getById(Refs.requireId(attempt.getStudent(), "student"));
        if (student.getRole() != Role.STUDENT) {
            throw new BadRequestException("student must be a user with the STUDENT role");
        }
        attempt.setStudent(student);
        if (attempt.getStartedAt() == null) {
            attempt.setStartedAt(LocalDateTime.now());
        }
        return repository.save(attempt);
    }

    public List<Attempt> getAll() {
        return repository.findAll();
    }

    public List<Attempt> getByStudent(Long studentId) {
        return repository.findByStudentId(studentId);
    }

    public List<Attempt> getByQuiz(Long quizId) {
        return repository.findByQuizId(quizId);
    }

    public Attempt getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attempt not found: " + id));
    }

    public Attempt update(Long id, Attempt updated) {
        Attempt existing = getById(id);
        existing.setScore(updated.getScore());
        existing.setTotalPoints(updated.getTotalPoints());
        existing.setStartedAt(updated.getStartedAt());
        existing.setSubmittedAt(updated.getSubmittedAt());
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }
}
