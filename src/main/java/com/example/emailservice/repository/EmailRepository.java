package com.example.emailservice.repository;

import com.example.emailservice.model.EmailEntity;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

import java.util.List;

public interface EmailRepository extends ElasticsearchRepository<EmailEntity, String> {

    List<EmailEntity> findByStatusAndAttemptsLessThan(String status, int maxAttempts);
}
