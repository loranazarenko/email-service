package com.example.emailservice.listener;

import com.example.emailservice.dto.EmailRequestMessage;
import com.example.emailservice.model.EmailEntity;
import com.example.emailservice.model.MessageStatus;
import com.example.emailservice.repository.EmailRepository;
import com.example.emailservice.service.EmailSenderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailListener {

    private final EmailRepository emailRepository;
    private final EmailSenderService senderService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "${app.kafka.topic:email-requests}",
            groupId = "${app.kafka.groupid:email-service}")
    public void handleEmailRequest(String payload) {
        try {
            EmailRequestMessage message = objectMapper.readValue(payload, EmailRequestMessage.class);
            log.info("Receive event from Kafka: {}", message.getSubject());

            EmailEntity email = EmailEntity.builder()
                    .subject(message.getSubject())
                    .content(message.getContent())
                    .recipients(
                            message.getRecipients() == null ? null :
                                    message.getRecipients().stream()
                                            .map(EmailEntity.Recipient::new)
                                            .collect(Collectors.toList())
                    )
                    .status(String.valueOf(MessageStatus.PENDING))
                    .attempts(0)
                    .timestamp(Instant.now())
                    .from(new EmailEntity.FromInfo(null, null))
                    .build();

            EmailEntity savedEmail = emailRepository.save(email);
            log.info("Email #{} save for {}",
                    savedEmail.getId(),
                    savedEmail.getRecipients().stream()
                            .map(EmailEntity.Recipient::getEmail)
                            .collect(Collectors.joining(", ")));

            try {
                senderService.sendEmail(savedEmail);
                log.info("Email sent for: {}",
                        savedEmail.getRecipients().stream()
                                .map(EmailEntity.Recipient::getEmail)
                                .collect(Collectors.joining(", ")));
            } catch (Exception e) {
                log.error("Error for {}: {}",
                        savedEmail.getRecipients().stream()
                                .map(EmailEntity.Recipient::getEmail)
                                .collect(Collectors.joining(", ")),
                        e.getMessage());
            }

        } catch (Exception ex) {
            log.error("Critical error : {}", ex.getMessage(), ex);
            throw new RuntimeException(ex);
        }
    }
}
