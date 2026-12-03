package com.csit321g2.ler.assessiq.dto;

import com.csit321g2.ler.assessiq.model.QuestionType;
import com.csit321g2.ler.assessiq.model.Role;
import com.csit321g2.ler.assessiq.model.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

/** Request/response shapes that are not plain entities. */
public final class Dtos {

    private Dtos() {
    }

    // ---------- authentication ----------
    public record RegisterRequest(
            @NotBlank(message = "is required") String fullName,
            @NotBlank(message = "is required") @Email(message = "must be a valid email") String email,
            @NotBlank(message = "is required") @Size(min = 6, message = "must be at least 6 characters") String password,
            @NotNull(message = "is required") Role role) {
    }

    public record LoginRequest(
            @NotBlank(message = "is required") String email,
            @NotBlank(message = "is required") String password) {
    }

    public record AuthResponse(String token, User user) {
    }

    // ---------- student: join class / take quiz ----------
    public record JoinClassRequest(@NotBlank(message = "is required") String sectionCode) {
    }

    public record AnswerSubmission(
            @NotNull(message = "is required") Long questionId,
            Long selectedChoiceId,
            String answerText) {
    }

    public record SubmitRequest(@NotNull(message = "is required") List<AnswerSubmission> answers) {
    }

    /** A choice as the student sees it: the correct flag is never exposed. */
    public record ChoiceView(Long id, String choiceText) {
    }

    public record QuestionView(Long id, String questionText, QuestionType questionType, int points,
                               List<ChoiceView> choices) {
    }

    public record StartAttemptResponse(Long attemptId, Long quizId, String quizTitle, int timeLimitMinutes,
                                       LocalDateTime startedAt, List<QuestionView> questions) {
    }

    public record AttemptSummary(Long attemptId, Long quizId, String quizTitle, Integer score, Integer totalPoints,
                                 double percentage, LocalDateTime submittedAt) {
    }

    public record AnswerResult(Long questionId, String questionText, Long selectedChoiceId, String answerText,
                               boolean correct) {
    }

    public record AttemptResult(AttemptSummary summary, List<AnswerResult> answers) {
    }

    // ---------- dashboards ----------
    public record TopicPerformance(String topic, int earnedPoints, int possiblePoints, double percentage) {
    }

    public record StudentDashboard(List<AttemptSummary> history, double averagePercentage,
                                   List<TopicPerformance> topicPerformance) {
    }

    /** correctRate is a percentage (0-100) of answers to this question that were correct. */
    public record QuestionDifficulty(Long questionId, String questionText, String topic, int timesAnswered,
                                     int timesCorrect, double correctRate) {
    }

    public record TeacherReport(int totalAttempts, double averagePercentage, double highestPercentage,
                                double lowestPercentage, List<TopicPerformance> topicPerformance,
                                List<QuestionDifficulty> questionDifficulty) {
    }

    // ---------- answer review, recommendations, roster ----------
    public record ReviewItem(Long questionId, String questionText, QuestionType questionType, int points,
                             String yourAnswer, boolean correct, List<String> correctAnswers) {
    }

    public record AttemptReview(AttemptSummary summary, List<ReviewItem> items) {
    }

    public record ReviewRecommendation(String topic, double percentage, String suggestion) {
    }

    public record AddStudentRequest(
            @NotBlank(message = "is required") @Email(message = "must be a valid email") String email) {
    }
}
