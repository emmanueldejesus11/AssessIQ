package com.csit321g2.ler.assessiq.repository;

import com.csit321g2.ler.assessiq.model.Question;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findByQuizId(Long quizId);

    List<Question> findByQuizSchoolClassTeacherId(Long teacherId);
}
