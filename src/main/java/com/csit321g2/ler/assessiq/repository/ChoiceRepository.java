package com.csit321g2.ler.assessiq.repository;

import com.csit321g2.ler.assessiq.model.Choice;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChoiceRepository extends JpaRepository<Choice, Long> {

    List<Choice> findByQuestionId(Long questionId);
}
