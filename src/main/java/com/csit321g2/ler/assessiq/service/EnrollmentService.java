package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.BadRequestException;
import com.csit321g2.ler.assessiq.exception.ForbiddenException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Enrollment;
import com.csit321g2.ler.assessiq.model.Role;
import com.csit321g2.ler.assessiq.model.SchoolClass;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.EnrollmentRepository;
import com.csit321g2.ler.assessiq.util.Refs;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class EnrollmentService {

    private final EnrollmentRepository repository;
    private final SchoolClassService classService;
    private final UserService userService;

    public EnrollmentService(EnrollmentRepository repository, SchoolClassService classService,
                             UserService userService) {
        this.repository = repository;
        this.classService = classService;
        this.userService = userService;
    }

    public Enrollment create(Enrollment enrollment) {
        enrollment.setId(null);
        enrollment.setSchoolClass(classService.getById(Refs.requireId(enrollment.getSchoolClass(), "schoolClass")));
        enrollment.setStudent(resolveStudent(enrollment.getStudent()));
        ensureNotEnrolled(enrollment.getSchoolClass().getId(), enrollment.getStudent().getId());
        return repository.save(enrollment);
    }

    public List<Enrollment> getAll() {
        return repository.findAll();
    }

    public List<Enrollment> getByClass(Long classId) {
        return repository.findBySchoolClassId(classId);
    }

    public Enrollment getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found: " + id));
    }

    public Enrollment update(Long id, Enrollment updated) {
        Enrollment existing = getById(id);
        SchoolClass schoolClass = classService.getById(Refs.requireId(updated.getSchoolClass(), "schoolClass"));
        User student = resolveStudent(updated.getStudent());
        boolean changed = !schoolClass.getId().equals(existing.getSchoolClass().getId())
                || !student.getId().equals(existing.getStudent().getId());
        if (changed) {
            ensureNotEnrolled(schoolClass.getId(), student.getId());
        }
        existing.setSchoolClass(schoolClass);
        existing.setStudent(student);
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }

    private User resolveStudent(User ref) {
        User student = userService.getById(Refs.requireId(ref, "student"));
        if (student.getRole() != Role.STUDENT) {
            throw new BadRequestException("student must be a user with the STUDENT role");
        }
        return student;
    }

    private void ensureNotEnrolled(Long classId, Long studentId) {
        if (repository.existsBySchoolClassIdAndStudentId(classId, studentId)) {
            throw new BadRequestException("Student is already enrolled in this class");
        }
    }

    /** Students enrolled in a class (teacher who owns the class only). */
    public List<User> getStudents(User teacher, Long classId) {
        assertOwner(teacher, classService.getById(classId));
        return repository.findBySchoolClassId(classId).stream().map(Enrollment::getStudent).toList();
    }

    /** Adds a student to a class by email address. */
    public Enrollment enrollByEmail(User teacher, Long classId, String email) {
        SchoolClass schoolClass = classService.getById(classId);
        assertOwner(teacher, schoolClass);
        User student = userService.getByEmail(email);
        if (student.getRole() != Role.STUDENT) {
            throw new BadRequestException("Only users with the STUDENT role can be enrolled");
        }
        ensureNotEnrolled(classId, student.getId());
        Enrollment enrollment = new Enrollment();
        enrollment.setSchoolClass(schoolClass);
        enrollment.setStudent(student);
        return repository.save(enrollment);
    }

    public void removeStudent(User teacher, Long classId, Long studentId) {
        assertOwner(teacher, classService.getById(classId));
        Enrollment enrollment = repository.findBySchoolClassIdAndStudentId(classId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("That student is not enrolled in this class"));
        repository.delete(enrollment);
    }

    private void assertOwner(User teacher, SchoolClass schoolClass) {
        if (!schoolClass.getTeacher().getId().equals(teacher.getId())) {
            throw new ForbiddenException("You do not own this class");
        }
    }
}
