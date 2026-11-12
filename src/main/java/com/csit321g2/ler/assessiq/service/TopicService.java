package com.csit321g2.ler.assessiq.service;

import com.csit321g2.ler.assessiq.exception.ResourceNotFoundException;
import com.csit321g2.ler.assessiq.model.Topic;
import com.csit321g2.ler.assessiq.repository.TopicRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class TopicService {

    private final TopicRepository repository;

    public TopicService(TopicRepository repository) {
        this.repository = repository;
    }

    public Topic create(Topic topic) {
        topic.setId(null);
        return repository.save(topic);
    }

    public List<Topic> getAll() {
        return repository.findAll();
    }

    public Topic getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Topic not found: " + id));
    }

    public Topic update(Long id, Topic updated) {
        Topic existing = getById(id);
        existing.setName(updated.getName());
        return repository.save(existing);
    }

    public void delete(Long id) {
        getById(id);
        repository.deleteById(id);
    }
}
