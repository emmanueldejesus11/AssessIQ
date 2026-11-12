package com.csit321g2.ler.assessiq.repository;

import com.csit321g2.ler.assessiq.model.Attempt;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    List<Attempt> findByStudentId(Long studentId);

    List<Attempt> findByQuizId(Long quizId);

    List<Attempt> findByStudentIdAndSubmittedAtIsNotNullOrderBySubmittedAtDesc(Long studentId);

    List<Attempt> findByQuizIdAndSubmittedAtIsNotNull(Long quizId);

    List<Attempt> findByQuizSchoolClassIdAndSubmittedAtIsNotNull(Long classId);
}
