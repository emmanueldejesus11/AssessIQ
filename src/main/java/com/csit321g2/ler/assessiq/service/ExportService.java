package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.ForbiddenException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Attempt;
import com.csit321g2.ler.assessiq.model.Quiz;
import com.csit321g2.ler.assessiq.model.SchoolClass;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.AttemptRepository;
import com.csit321g2.ler.assessiq.repository.QuizRepository;
import com.csit321g2.ler.assessiq.repository.SchoolClassRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds CSV exports of submitted quiz results for the teacher who owns the quiz or class. */
@Service
public class ExportService {

    private static final String HEADER =
            "Attempt ID,Quiz,Student,Email,Score,Total points,Percentage,Submitted at";

    private final AttemptRepository attemptRepository;
    private final QuizRepository quizRepository;
    private final SchoolClassRepository classRepository;

    public ExportService(AttemptRepository attemptRepository, QuizRepository quizRepository,
                         SchoolClassRepository classRepository) {
        this.attemptRepository = attemptRepository;
        this.quizRepository = quizRepository;
        this.classRepository = classRepository;
    }

    @Transactional(readOnly = true)
    public String quizResultsCsv(User teacher, Long quizId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz not found: " + quizId));
        assertOwner(teacher, quiz.getSchoolClass());
        return toCsv(attemptRepository.findByQuizIdAndSubmittedAtIsNotNull(quizId));
    }

    @Transactional(readOnly = true)
    public String classResultsCsv(User teacher, Long classId) {
        SchoolClass schoolClass = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        assertOwner(teacher, schoolClass);
        return toCsv(attemptRepository.findByQuizSchoolClassIdAndSubmittedAtIsNotNull(classId));
    }

    private void assertOwner(User teacher, SchoolClass schoolClass) {
        if (!schoolClass.getTeacher().getId().equals(teacher.getId())) {
            throw new ForbiddenException("You do not own this class");
        }
    }

    private String toCsv(List<Attempt> attempts) {
        StringBuilder sb = new StringBuilder(HEADER).append("\r\n");
        for (Attempt a : attempts) {
            sb.append(cell(String.valueOf(a.getId()))).append(',')
                    .append(cell(a.getQuiz().getTitle())).append(',')
                    .append(cell(a.getStudent().getFullName())).append(',')
                    .append(cell(a.getStudent().getEmail())).append(',')
                    .append(a.getScore()).append(',')
                    .append(a.getTotalPoints()).append(',')
                    .append(QuizTakingService.percentage(a.getScore(), a.getTotalPoints())).append(',')
                    .append(cell(String.valueOf(a.getSubmittedAt()))).append("\r\n");
        }
        return sb.toString();
    }

    /** Quotes a value for CSV and neutralises spreadsheet formulas (cells starting with = + - @). */
    private String cell(String value) {
        String v = value == null ? "" : value;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
