package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.BadRequestException;
import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Role;
import com.csit321g2.ler.assessiq.model.SchoolClass;
import com.csit321g2.ler.assessiq.model.User;
import com.csit321g2.ler.assessiq.repository.SchoolClassRepository;
import com.csit321g2.ler.assessiq.util.Refs;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SchoolClassService {

    private final SchoolClassRepository repository;
    private final UserService userService;

    public SchoolClassService(SchoolClassRepository repository, UserService userService) {
        this.repository = repository;
        this.userService = userService;
    }

    public SchoolClass create(SchoolClass schoolClass) {
        schoolClass.setId(null);
        schoolClass.setTeacher(resolveTeacher(schoolClass.getTeacher()));
        return repository.save(schoolClass);
    }

    public List<SchoolClass> getAll() {
        return repository.findAll();
    }

    public List<SchoolClass> getByTeacher(Long teacherId) {
        return repository.findByTeacherId(teacherId);
    }

    public SchoolClass getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + id));
    }

    public SchoolClass update(Long id, SchoolClass updated) {
        SchoolClass existing = getById(id);
        existing.setName(updated.getName());
        existing.setSectionCode(updated.getSectionCode());
        if (updated.getTeacher() != null) {
            existing.setTeacher(resolveTeacher(updated.getTeacher()));
        }
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }

    private User resolveTeacher(User ref) {
        User teacher = userService.getById(Refs.requireId(ref, "teacher"));
        if (teacher.getRole() != Role.TEACHER) {
            throw new BadRequestException("teacher must be a user with the TEACHER role");
        }
        return teacher;
    }
}
