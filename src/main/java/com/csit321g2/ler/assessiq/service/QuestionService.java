package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.BadRequestException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Choice;
import com.csit321g2.ler.assessiq.model.Question;
import com.csit321g2.ler.assessiq.repository.QuestionRepository;
import com.csit321g2.ler.assessiq.util.Refs;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class QuestionService {

    private final QuestionRepository repository;
    private final QuizService quizService;
    private final TopicService topicService;

    public QuestionService(QuestionRepository repository, QuizService quizService, TopicService topicService) {
        this.repository = repository;
        this.quizService = quizService;
        this.topicService = topicService;
    }

    /** Creates a question; any choices sent inside the request are saved with it. */
    public Question create(Question question) {
        question.setId(null);
        question.setQuiz(quizService.getById(Refs.requireId(question.getQuiz(), "quiz")));
        if (question.getTopic() != null) {
            question.setTopic(topicService.getById(Refs.requireId(question.getTopic(), "topic")));
        }
        List<Choice> choices = question.getChoices();
        if (!choices.isEmpty() && choices.stream().noneMatch(Choice::isCorrect)) {
            throw new BadRequestException("At least one choice must be marked correct");
        }
        for (Choice choice : choices) {
            choice.setId(null);
            choice.setQuestion(question);
        }
        return repository.save(question);
    }

    public List<Question> getAll() {
        return repository.findAll();
    }

    public List<Question> getByQuiz(Long quizId) {
        return repository.findByQuizId(quizId);
    }

    public Question getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Question not found: " + id));
    }

    /** Updates the question fields only; manage its choices through /api/choices. */
    public Question update(Long id, Question updated) {
        Question existing = getById(id);
        existing.setQuestionText(updated.getQuestionText());
        existing.setQuestionType(updated.getQuestionType());
        existing.setPoints(updated.getPoints());
        if (updated.getTopic() != null) {
            existing.setTopic(topicService.getById(Refs.requireId(updated.getTopic(), "topic")));
        }
        if (updated.getQuiz() != null) {
            existing.setQuiz(quizService.getById(Refs.requireId(updated.getQuiz(), "quiz")));
        }
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }
}
