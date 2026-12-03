package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.dto.Dtos.AttemptSummary;
import com.csit321g2.ler.assessiq.dto.Dtos.QuestionDifficulty;
import com.csit321g2.ler.assessiq.dto.Dtos.ReviewRecommendation;
import com.csit321g2.ler.assessiq.dto.Dtos.StudentDashboard;
import com.csit321g2.ler.assessiq.dto.Dtos.TeacherReport;
import com.csit321g2.ler.assessiq.dto.Dtos.TopicPerformance;
import com.csit321g2.ler.assessiq.exception.ForbiddenException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Answer;
import com.csit321g2.ler.assessiq.model.Attempt;
import com.csit321g2.ler.assessiq.model.Question;
import com.csit321g2.ler.assessiq.model.Quiz;
import com.csit321g2.ler.assessiq.model.SchoolClass;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.AttemptRepository;
import com.csit321g2.ler.assessiq.repository.QuizRepository;
import com.csit321g2.ler.assessiq.repository.SchoolClassRepository;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the student and teacher dashboards from submitted attempts. */
@Service
public class AnalyticsService {

    private static final String UNCATEGORIZED = "Uncategorized";
    /** Topics scoring below this percentage are recommended for review. */
    private static final double WEAK_TOPIC_THRESHOLD = 70.0;

    private final AttemptRepository attemptRepository;
    private final QuizRepository quizRepository;
    private final SchoolClassRepository classRepository;

    public AnalyticsService(AttemptRepository attemptRepository, QuizRepository quizRepository,
                            SchoolClassRepository classRepository) {
        this.attemptRepository = attemptRepository;
        this.quizRepository = quizRepository;
        this.classRepository = classRepository;
    }

    /** Score history (newest first) and per-topic performance (weakest topic first). */
    @Transactional(readOnly = true)
    public StudentDashboard studentDashboard(User student) {
        List<Attempt> attempts = attemptRepository
                .findByStudentIdAndSubmittedAtIsNotNullOrderBySubmittedAtDesc(student.getId());
        List<AttemptSummary> history = attempts.stream().map(QuizTakingService::toSummary).toList();
        double average = QuizTakingService.round2(attempts.stream()
                .mapToDouble(a -> QuizTakingService.percentage(a.getScore(), a.getTotalPoints()))
                .average().orElse(0.0));
        return new StudentDashboard(history, average, topicPerformance(attempts));
    }

    /** Class average, weak topics and question difficulty for one quiz. */
    @Transactional(readOnly = true)
    public TeacherReport quizReport(User teacher, Long quizId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz not found: " + quizId));
        assertOwner(teacher, quiz.getSchoolClass());
        return buildReport(attemptRepository.findByQuizIdAndSubmittedAtIsNotNull(quizId));
    }

    /** The same report across every quiz of a class. */
    @Transactional(readOnly = true)
    public TeacherReport classReport(User teacher, Long classId) {
        SchoolClass schoolClass = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        assertOwner(teacher, schoolClass);
        return buildReport(attemptRepository.findByQuizSchoolClassIdAndSubmittedAtIsNotNull(classId));
    }

    /** Review topics for a student: every topic below the threshold, weakest first. */
    @Transactional(readOnly = true)
    public List<ReviewRecommendation> recommendations(User student) {
        List<Attempt> attempts = attemptRepository
                .findByStudentIdAndSubmittedAtIsNotNullOrderBySubmittedAtDesc(student.getId());
        return topicPerformance(attempts).stream()
                .filter(t -> t.percentage() < WEAK_TOPIC_THRESHOLD)
                .map(t -> new ReviewRecommendation(t.topic(), t.percentage(),
                        "Review " + t.topic() + ": you earned " + t.earnedPoints() + " of "
                                + t.possiblePoints() + " points (" + t.percentage() + "%)."))
                .toList();
    }

    // ---------- helpers ----------

    private void assertOwner(User teacher, SchoolClass schoolClass) {
        if (!schoolClass.getTeacher().getId().equals(teacher.getId())) {
            throw new ForbiddenException("You do not own this class");
        }
    }

    private TeacherReport buildReport(List<Attempt> attempts) {
        List<Double> percentages = attempts.stream()
                .map(a -> QuizTakingService.percentage(a.getScore(), a.getTotalPoints()))
                .toList();
        double average = QuizTakingService.round2(percentages.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));
        double highest = percentages.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
        double lowest = percentages.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
        return new TeacherReport(attempts.size(), average, highest, lowest,
                topicPerformance(attempts), questionDifficulty(attempts));
    }

    /** Points earned vs. possible per topic, weakest first. */
    private List<TopicPerformance> topicPerformance(List<Attempt> attempts) {
        Map<String, int[]> totals = new HashMap<>(); // topic -> {earned, possible}
        for (Attempt attempt : attempts) {
            for (Answer answer : attempt.getAnswers()) {
                Question q = answer.getQuestion();
                int[] t = totals.computeIfAbsent(topicName(q), k -> new int[2]);
                t[1] += q.getPoints();
                if (answer.isCorrect()) {
                    t[0] += q.getPoints();
                }
            }
        }
        return totals.entrySet().stream()
                .map(e -> new TopicPerformance(e.getKey(), e.getValue()[0], e.getValue()[1],
                        QuizTakingService.percentage(e.getValue()[0], e.getValue()[1])))
                .sorted(Comparator.comparingDouble(TopicPerformance::percentage))
                .toList();
    }

    /** Share of correct answers per question, hardest question first. */
    private List<QuestionDifficulty> questionDifficulty(List<Attempt> attempts) {
        Map<Long, Question> questions = new LinkedHashMap<>();
        Map<Long, int[]> counts = new HashMap<>(); // question id -> {answered, correct}
        for (Attempt attempt : attempts) {
            for (Answer answer : attempt.getAnswers()) {
                Question q = answer.getQuestion();
                questions.putIfAbsent(q.getId(), q);
                int[] c = counts.computeIfAbsent(q.getId(), k -> new int[2]);
                c[0]++;
                if (answer.isCorrect()) {
                    c[1]++;
                }
            }
        }
        return questions.values().stream()
                .map(q -> {
                    int[] c = counts.get(q.getId());
                    return new QuestionDifficulty(q.getId(), q.getQuestionText(), topicName(q), c[0], c[1],
                            QuizTakingService.round2(c[1] * 100.0 / c[0]));
                })
                .sorted(Comparator.comparingDouble(QuestionDifficulty::correctRate))
                .toList();
    }

    private String topicName(Question q) {
        return q.getTopic() == null ? UNCATEGORIZED : q.getTopic().getName();
    }
}
