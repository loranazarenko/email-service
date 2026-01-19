package com.example.emailservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaConfig {

    @Value("${app.kafka.topic:emailTopic}")
    private String topic;

    @Bean
    public NewTopic emailTopic() {
        return new NewTopic(topic, 1, (short) 1);
    }
}
