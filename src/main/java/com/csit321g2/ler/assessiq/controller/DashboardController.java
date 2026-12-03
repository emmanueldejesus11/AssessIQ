package com.csit321g2.ler.assessiq.controller;

import com.csit321g2.ler.assessiq.dto.Dtos.ReviewRecommendation;
import com.csit321g2.ler.assessiq.dto.Dtos.StudentDashboard;
import com.csit321g2.ler.assessiq.dto.Dtos.TeacherReport;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.service.AnalyticsService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final AnalyticsService service;

    public DashboardController(AnalyticsService service) {
        this.service = service;
    }

    /** Score history and per-topic performance of the logged-in student. */
    @GetMapping("/student")
    public StudentDashboard student(@RequestAttribute("currentUser") User current) {
        return service.studentDashboard(current);
    }

    /** Class average, weak topics and question difficulty for one quiz. */
    @GetMapping("/teacher/quizzes/{quizId}")
    public TeacherReport quizReport(@PathVariable Long quizId, @RequestAttribute("currentUser") User current) {
        return service.quizReport(current, quizId);
    }

    /** The same report across all quizzes of one class. */
    @GetMapping("/teacher/classes/{classId}")
    public TeacherReport classReport(@PathVariable Long classId, @RequestAttribute("currentUser") User current) {
        return service.classReport(current, classId);
    }

    /** Topics the student should review (below 70%), weakest first. */
    @GetMapping("/student/recommendations")
    public List<ReviewRecommendation> recommendations(@RequestAttribute("currentUser") User current) {
        return service.recommendations(current);
    }
}
