package com.csit321g2.ler.assessiq.repository;

import com.csit321g2.ler.assessiq.model.SchoolClass;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SchoolClassRepository extends JpaRepository<SchoolClass, Long> {

    Optional<SchoolClass> findBySectionCodeIgnoreCase(String sectionCode);

    List<SchoolClass> findByTeacherId(Long teacherId);
}
