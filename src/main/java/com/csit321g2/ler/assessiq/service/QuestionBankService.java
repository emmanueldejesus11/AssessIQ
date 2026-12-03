package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.ForbiddenException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Choice;
import com.csit321g2.ler.assessiq.model.Question;
import com.csit321g2.ler.assessiq.model.Quiz;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.QuestionRepository;
import com.csit321g2.ler.assessiq.repository.QuizRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Should-have: a question bank. Every question a teacher has written in any of their quizzes
 * is searchable and can be copied into another quiz, so no question has to be retyped.
 */
@Service
public class QuestionBankService {

    private final QuestionRepository questionRepository;
    private final QuizRepository quizRepository;

    public QuestionBankService(QuestionRepository questionRepository, QuizRepository quizRepository) {
        this.questionRepository = questionRepository;
        this.quizRepository = quizRepository;
    }

    /** The teacher's questions, optionally filtered by topic and by a keyword in the question text. */
    @Transactional(readOnly = true)
    public List<Question> search(User teacher, Long topicId, String keyword) {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        return questionRepository.findByQuizSchoolClassTeacherId(teacher.getId()).stream()
                .filter(q -> topicId == null || (q.getTopic() != null && q.getTopic().getId().equals(topicId)))
                .filter(q -> kw.isEmpty() || q.getQuestionText().toLowerCase().contains(kw))
                .toList();
    }

    /** Copies a question and its choices into another quiz owned by the same teacher. */
    @Transactional
    public Question copyToQuiz(User teacher, Long questionId, Long targetQuizId) {
        Question source = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question not found: " + questionId));
        Quiz target = quizRepository.findById(targetQuizId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz not found: " + targetQuizId));
        if (!source.getQuiz().getSchoolClass().getTeacher().getId().equals(teacher.getId())) {
            throw new ForbiddenException("You do not own this question");
        }
        if (!target.getSchoolClass().getTeacher().getId().equals(teacher.getId())) {
            throw new ForbiddenException("You do not own the target quiz");
        }

        Question copy = new Question();
        copy.setQuiz(target);
        copy.setTopic(source.getTopic());
        copy.setQuestionText(source.getQuestionText());
        copy.setQuestionType(source.getQuestionType());
        copy.setPoints(source.getPoints());
        for (Choice original : source.getChoices()) {
            Choice choice = new Choice();
            choice.setChoiceText(original.getChoiceText());
            choice.setCorrect(original.isCorrect());
            choice.setQuestion(copy);
            copy.getChoices().add(choice);
        }
        return questionRepository.save(copy);
    }
}
