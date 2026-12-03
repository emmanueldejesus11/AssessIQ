package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.dto.Dtos.AnswerResult;
import com.csit321g2.ler.assessiq.dto.Dtos.AnswerSubmission;
import com.csit321g2.ler.assessiq.dto.Dtos.AttemptReview;
import com.csit321g2.ler.assessiq.dto.Dtos.ReviewItem;
import com.csit321g2.ler.assessiq.dto.Dtos.AttemptResult;
import com.csit321g2.ler.assessiq.dto.Dtos.AttemptSummary;
import com.csit321g2.ler.assessiq.dto.Dtos.ChoiceView;
import com.csit321g2.ler.assessiq.dto.Dtos.QuestionView;
import com.csit321g2.ler.assessiq.dto.Dtos.StartAttemptResponse;
import com.csit321g2.ler.assessiq.dto.Dtos.SubmitRequest;
import com.csit321g2.ler.assessiq.exception.BadRequestException;
import com.csit321g2.ler.assessiq.exception.ForbiddenException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Answer;
import com.csit321g2.ler.assessiq.model.Attempt;
import com.csit321g2.ler.assessiq.model.Choice;
import com.csit321g2.ler.assessiq.model.Enrollment;
import com.csit321g2.ler.assessiq.model.Question;
import com.csit321g2.ler.assessiq.model.QuestionType;
import com.csit321g2.ler.assessiq.model.Quiz;
import com.csit321g2.ler.assessiq.model.SchoolClass;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.AttemptRepository;
import com.csit321g2.ler.assessiq.repository.EnrollmentRepository;
import com.csit321g2.ler.assessiq.repository.QuestionRepository;
import com.csit321g2.ler.assessiq.repository.QuizRepository;
import com.csit321g2.ler.assessiq.repository.SchoolClassRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The student side of the system: join a class, take a quiz, get it auto-graded, view results. */
@Service
public class QuizTakingService {

    /** Extra seconds allowed after the time limit to cover network delay. */
    private static final int GRACE_SECONDS = 30;

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AttemptRepository attemptRepository;
    private final SchoolClassRepository classRepository;

    public QuizTakingService(QuizRepository quizRepository, QuestionRepository questionRepository,
                             EnrollmentRepository enrollmentRepository, AttemptRepository attemptRepository,
                             SchoolClassRepository classRepository) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.attemptRepository = attemptRepository;
        this.classRepository = classRepository;
    }

    /** Published quizzes from the classes the student is enrolled in. */
    public List<Quiz> getAvailableQuizzes(User student) {
        List<Long> classIds = enrollmentRepository.findByStudentId(student.getId()).stream()
                .map(e -> e.getSchoolClass().getId())
                .toList();
        if (classIds.isEmpty()) {
            return List.of();
        }
        return quizRepository.findBySchoolClassIdInAndPublishedTrue(classIds).stream()
                .filter(q -> !q.isClosed())
                .toList();
    }

    public Enrollment joinClass(User student, String sectionCode) {
        SchoolClass schoolClass = classRepository.findBySectionCodeIgnoreCase(sectionCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("No class found with section code: " + sectionCode));
        if (enrollmentRepository.existsBySchoolClassIdAndStudentId(schoolClass.getId(), student.getId())) {
            throw new BadRequestException("You are already enrolled in this class");
        }
        Enrollment enrollment = new Enrollment();
        enrollment.setSchoolClass(schoolClass);
        enrollment.setStudent(student);
        return enrollmentRepository.save(enrollment);
    }

    /** Starts the timer and returns the questions WITHOUT the correct answers. */
    @Transactional
    public StartAttemptResponse startAttempt(User student, Long quizId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz not found: " + quizId));
        if (!quiz.isPublished()) {
            throw new BadRequestException("This quiz is not published");
        }
        if (quiz.isClosed()) {
            throw new BadRequestException("This quiz is closed");
        }
        if (!enrollmentRepository.existsBySchoolClassIdAndStudentId(quiz.getSchoolClass().getId(), student.getId())) {
            throw new ForbiddenException("You are not enrolled in the class of this quiz");
        }
        List<Question> questions = new ArrayList<>(questionRepository.findByQuizId(quizId));
        if (questions.isEmpty()) {
            throw new BadRequestException("This quiz has no questions yet");
        }

        Attempt attempt = new Attempt();
        attempt.setQuiz(quiz);
        attempt.setStudent(student);
        attempt.setStartedAt(LocalDateTime.now());
        attempt = attemptRepository.save(attempt);

        if (quiz.isRandomizeOrder()) {
            Collections.shuffle(questions);
        }
        List<QuestionView> views = questions.stream()
                .map(q -> toQuestionView(q, quiz.isRandomizeOrder()))
                .toList();
        return new StartAttemptResponse(attempt.getId(), quiz.getId(), quiz.getTitle(),
                quiz.getTimeLimitMinutes(), attempt.getStartedAt(), views);
    }

    /**
     * Auto-grades the attempt.
     * Multiple choice / true-false: correct when the selected choice is marked correct.
     * Short answer: correct when the text equals (ignoring case and outer spaces) any choice marked correct.
     * Unanswered questions count as wrong.
     */
    @Transactional
    public AttemptResult submitAttempt(User student, Long attemptId, SubmitRequest request) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Attempt not found: " + attemptId));
        if (!attempt.getStudent().getId().equals(student.getId())) {
            throw new ForbiddenException("This attempt belongs to another student");
        }
        if (attempt.getSubmittedAt() != null) {
            throw new BadRequestException("This attempt was already submitted");
        }
        int limit = attempt.getQuiz().getTimeLimitMinutes();
        if (limit > 0 && LocalDateTime.now()
                .isAfter(attempt.getStartedAt().plusMinutes(limit).plusSeconds(GRACE_SECONDS))) {
            throw new BadRequestException("The time limit for this attempt has passed");
        }

        List<Question> questions = questionRepository.findByQuizId(attempt.getQuiz().getId());
        Map<Long, Question> questionById = new HashMap<>();
        for (Question q : questions) {
            questionById.put(q.getId(), q);
        }
        Map<Long, AnswerSubmission> submitted = new HashMap<>();
        for (AnswerSubmission s : request.answers()) {
            if (!questionById.containsKey(s.questionId())) {
                throw new BadRequestException("Question " + s.questionId() + " is not part of this quiz");
            }
            submitted.put(s.questionId(), s);
        }

        int score = 0;
        int total = 0;
        for (Question q : questions) {
            AnswerSubmission sub = submitted.get(q.getId());
            Answer answer = new Answer();
            answer.setAttempt(attempt);
            answer.setQuestion(q);
            boolean correct = false;

            if (sub != null) {
                if (q.getQuestionType() == QuestionType.SHORT_ANSWER) {
                    String text = sub.answerText() == null ? "" : sub.answerText().trim();
                    answer.setAnswerText(text);
                    correct = !text.isEmpty() && q.getChoices().stream()
                            .anyMatch(c -> c.isCorrect() && c.getChoiceText().trim().equalsIgnoreCase(text));
                } else if (sub.selectedChoiceId() != null) {
                    Choice selected = q.getChoices().stream()
                            .filter(c -> c.getId().equals(sub.selectedChoiceId()))
                            .findFirst()
                            .orElseThrow(() -> new BadRequestException("Choice " + sub.selectedChoiceId()
                                    + " does not belong to question " + q.getId()));
                    answer.setSelectedChoice(selected);
                    correct = selected.isCorrect();
                }
            }

            answer.setCorrect(correct);
            if (correct) {
                score += q.getPoints();
            }
            total += q.getPoints();
            attempt.getAnswers().add(answer);
        }

        attempt.setScore(score);
        attempt.setTotalPoints(total);
        attempt.setSubmittedAt(LocalDateTime.now());
        attempt = attemptRepository.save(attempt);
        return toResult(attempt);
    }

    @Transactional(readOnly = true)
    public List<AttemptSummary> getMyAttempts(User student) {
        return attemptRepository.findByStudentIdAndSubmittedAtIsNotNullOrderBySubmittedAtDesc(student.getId())
                .stream().map(QuizTakingService::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public AttemptResult getMyAttempt(User student, Long attemptId) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Attempt not found: " + attemptId));
        if (!attempt.getStudent().getId().equals(student.getId())) {
            throw new ForbiddenException("This attempt belongs to another student");
        }
        if (attempt.getSubmittedAt() == null) {
            throw new BadRequestException("This attempt has not been submitted yet");
        }
        return toResult(attempt);
    }

    /** Shows the student's answers next to the correct ones. Only available once the quiz has closed. */
    @Transactional(readOnly = true)
    public AttemptReview getReview(User student, Long attemptId) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Attempt not found: " + attemptId));
        if (!attempt.getStudent().getId().equals(student.getId())) {
            throw new ForbiddenException("This attempt belongs to another student");
        }
        if (attempt.getSubmittedAt() == null) {
            throw new BadRequestException("This attempt has not been submitted yet");
        }
        if (!attempt.getQuiz().isClosed()) {
            throw new ForbiddenException("Correct answers are available after the quiz closes");
        }
        List<ReviewItem> items = attempt.getAnswers().stream().map(a -> {
            Question q = a.getQuestion();
            String yours = q.getQuestionType() == QuestionType.SHORT_ANSWER
                    ? a.getAnswerText()
                    : (a.getSelectedChoice() == null ? null : a.getSelectedChoice().getChoiceText());
            if (yours == null || yours.isBlank()) {
                yours = "(no answer)";
            }
            List<String> correctAnswers = q.getChoices().stream()
                    .filter(Choice::isCorrect).map(Choice::getChoiceText).toList();
            return new ReviewItem(q.getId(), q.getQuestionText(), q.getQuestionType(), q.getPoints(),
                    yours, a.isCorrect(), correctAnswers);
        }).toList();
        return new AttemptReview(toSummary(attempt), items);
    }

    // ---------- mapping helpers ----------

    private QuestionView toQuestionView(Question q, boolean shuffleChoices) {
        // Short-answer choices ARE the accepted answers, so they are never sent to the student.
        List<ChoiceView> choices = new ArrayList<>();
        if (q.getQuestionType() != QuestionType.SHORT_ANSWER) {
            q.getChoices().forEach(c -> choices.add(new ChoiceView(c.getId(), c.getChoiceText())));
            // True/false keeps its natural order; multiple-choice options are shuffled.
            if (shuffleChoices && q.getQuestionType() == QuestionType.MULTIPLE_CHOICE) {
                Collections.shuffle(choices);
            }
        }
        return new QuestionView(q.getId(), q.getQuestionText(), q.getQuestionType(), q.getPoints(), choices);
    }

    private AttemptResult toResult(Attempt attempt) {
        List<AnswerResult> answers = attempt.getAnswers().stream()
                .map(a -> new AnswerResult(a.getQuestion().getId(), a.getQuestion().getQuestionText(),
                        a.getSelectedChoice() == null ? null : a.getSelectedChoice().getId(),
                        a.getAnswerText(), a.isCorrect()))
                .toList();
        return new AttemptResult(toSummary(attempt), answers);
    }

    public static AttemptSummary toSummary(Attempt a) {
        return new AttemptSummary(a.getId(), a.getQuiz().getId(), a.getQuiz().getTitle(), a.getScore(),
                a.getTotalPoints(), percentage(a.getScore(), a.getTotalPoints()), a.getSubmittedAt());
    }

    public static double percentage(Integer earned, Integer possible) {
        if (earned == null || possible == null || possible == 0) {
            return 0.0;
        }
        return round2(earned * 100.0 / possible);
    }

    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
