package com.example.emailservice.scheduler;

import com.example.emailservice.model.EmailEntity;
import com.example.emailservice.model.MessageStatus;
import com.example.emailservice.repository.EmailRepository;
import com.example.emailservice.service.EmailSenderService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@Data
@RequiredArgsConstructor
public class RetryScheduler {

    private final EmailRepository emailRepository;
    private final EmailSenderService senderService;

    @Scheduled(fixedDelayString = "${app.retry.delay:300000}")
    public void retryFailed() {
        int maxRetries = Integer.parseInt(System.getProperty("app.retry.max", "5"));
        List<EmailEntity> failed = emailRepository.findByStatusAndAttemptsLessThan("ERROR",
                maxRetries);
        for (EmailEntity e : failed) {
            try {
                senderService.sendEmail(e);
            } catch (Exception ex) {
                log.info("Retry failed for id={}, attempts={}", e.getId(), e.getAttempts());
            }
            EmailEntity fresh = emailRepository.findById(e.getId()).orElse(null);
            if (fresh != null && "ERROR".equals(fresh.getStatus()) && fresh.getAttempts() >= maxRetries) {
                fresh.setStatus(String.valueOf(MessageStatus.PERMANENT_FAILURE));
                emailRepository.save(fresh);
            }
        }
    }
}
