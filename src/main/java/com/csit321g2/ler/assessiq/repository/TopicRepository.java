package com.csit321g2.ler.assessiq.repository;

import com.csit321g2.ler.assessiq.model.Topic;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopicRepository extends JpaRepository<Topic, Long> {
}
