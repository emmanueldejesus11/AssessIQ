package com.csit321g2.ler.assessiq.config;

import com.csit321g2.ler.assessiq.model.Choice;
import com.csit321g2.ler.assessiq.model.Enrollment;
import com.csit321g2.ler.assessiq.model.Question;
import com.csit321g2.ler.assessiq.model.QuestionType;
import com.csit321g2.ler.assessiq.model.Quiz;
import com.csit321g2.ler.assessiq.model.Role;
import com.csit321g2.ler.assessiq.model.SchoolClass;
import com.csit321g2.ler.assessiq.model.Topic;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.EnrollmentRepository;
import com.csit321g2.ler.assessiq.repository.QuestionRepository;
import com.csit321g2.ler.assessiq.repository.QuizRepository;
import com.csit321g2.ler.assessiq.repository.SchoolClassRepository;
import com.csit321g2.ler.assessiq.repository.TopicRepository;
import com.csit321g2.ler.assessiq.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Inserts demo data on first start (only when the users table is empty) so the API can be tried right away. */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final SchoolClassRepository classRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final TopicRepository topicRepository;
    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository userRepository, SchoolClassRepository classRepository,
                      EnrollmentRepository enrollmentRepository, TopicRepository topicRepository,
                      QuizRepository quizRepository, QuestionRepository questionRepository,
                      PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.classRepository = classRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.topicRepository = topicRepository;
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        User teacher = user("Maria Teacher", "teacher@assessiq.com", "teacher123", Role.TEACHER);
        User student = user("Juan Student", "student@assessiq.com", "student123", Role.STUDENT);

        SchoolClass schoolClass = new SchoolClass();
        schoolClass.setName("Intro to Programming");
        schoolClass.setSectionCode("IP-G2");
        schoolClass.setTeacher(teacher);
        schoolClass = classRepository.save(schoolClass);

        Enrollment enrollment = new Enrollment();
        enrollment.setSchoolClass(schoolClass);
        enrollment.setStudent(student);
        enrollmentRepository.save(enrollment);

        Topic java = topic("Java Basics");
        Topic databases = topic("Databases");

        Quiz quiz = new Quiz();
        quiz.setTitle("Week 1 Quiz");
        quiz.setTimeLimitMinutes(15);
        quiz.setPublished(true);
        quiz.setSchoolClass(schoolClass);
        quiz = quizRepository.save(quiz);

        question(quiz, java, "Which keyword is used to create a subclass in Java?", QuestionType.MULTIPLE_CHOICE, 2,
                choice("extends", true), choice("implements", false), choice("inherits", false), choice("super", false));
        question(quiz, databases, "A primary key can contain duplicate values.", QuestionType.TRUE_FALSE, 1,
                choice("True", false), choice("False", true));
        question(quiz, databases, "What does SQL stand for?", QuestionType.SHORT_ANSWER, 2,
                choice("Structured Query Language", true));

        log.info("Demo data created. Teacher login: teacher@assessiq.com / teacher123 | "
                + "Student login: student@assessiq.com / student123 | Class join code: IP-G2");
    }

    private User user(String name, String email, String password, Role role) {
        User user = new User();
        user.setFullName(name);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(role);
        return userRepository.save(user);
    }

    private Topic topic(String name) {
        Topic topic = new Topic();
        topic.setName(name);
        return topicRepository.save(topic);
    }

    private Choice choice(String text, boolean correct) {
        Choice choice = new Choice();
        choice.setChoiceText(text);
        choice.setCorrect(correct);
        return choice;
    }

    private void question(Quiz quiz, Topic topic, String text, QuestionType type, int points, Choice... choices) {
        Question question = new Question();
        question.setQuiz(quiz);
        question.setTopic(topic);
        question.setQuestionText(text);
        question.setQuestionType(type);
        question.setPoints(points);
        for (Choice choice : choices) {
            choice.setQuestion(question);
            question.getChoices().add(choice);
        }
        questionRepository.save(question);
    }
}
