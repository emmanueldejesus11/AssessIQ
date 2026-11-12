package com.csit321g2.ler.assessiq.repository;

import com.csit321g2.ler.assessiq.model.Quiz;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    List<Quiz> findBySchoolClassId(Long classId);

    List<Quiz> findBySchoolClassIdInAndPublishedTrue(Collection<Long> classIds);
}
