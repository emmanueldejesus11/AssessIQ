package com.csit321g2.ler.assessiq.repository;

import com.csit321g2.ler.assessiq.model.Enrollment;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    List<Enrollment> findByStudentId(Long studentId);

    List<Enrollment> findBySchoolClassId(Long classId);

    boolean existsBySchoolClassIdAndStudentId(Long classId, Long studentId);

    Optional<Enrollment> findBySchoolClassIdAndStudentId(Long classId, Long studentId);
}
