package com.example.emailservice.service;

import com.example.emailservice.model.EmailEntity;
import com.example.emailservice.model.MessageStatus;
import com.example.emailservice.repository.EmailRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.stream.Collectors;

import static jakarta.mail.Message.RecipientType.TO;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailSenderService {

    private final JavaMailSender mailSender;
    private final EmailRepository emailRepository;

    public void sendEmail(EmailEntity emailEntity) throws MessagingException {
        if (emailEntity.getAttempts() == null) {
            emailEntity.setAttempts(0);
        }
        emailEntity.setAttempts(emailEntity.getAttempts() + 1);
        emailEntity.setLastAttemptTime(Instant.now());

        try {
            if (emailEntity.getRecipients() == null || emailEntity.getRecipients().isEmpty()) {
                log.warn("No recipients for email #{}", emailEntity.getId());
                emailEntity.setStatus(String.valueOf(MessageStatus.ERROR));
                emailEntity.setErrorMessage("No recipients");
                emailRepository.save(emailEntity);
                throw new MessagingException("No recipients");
            }

            MimeMessage mime = mailSender.createMimeMessage();
            mime.setSubject(emailEntity.getSubject());
            mime.setText(Objects.toString(emailEntity.getContent(), ""), "utf-8", "html");

            if (emailEntity.getFrom() != null && emailEntity.getFrom().getEmail() != null) {
                mime.setFrom(emailEntity.getFrom().getEmail());
            } else {
                mime.setFrom("noreply@profitsoft.ua");
            }

            if (emailEntity.getRecipients() != null) {
                for (EmailEntity.Recipient recipient : emailEntity.getRecipients()) {
                    if (recipient != null && recipient.getEmail() != null) {
                        mime.addRecipients(TO, recipient.getEmail());
                    }
                }
            }

            mailSender.send(mime);

            emailEntity.setStatus(String.valueOf(MessageStatus.SENT));
            emailEntity.setErrorMessage(null);

            if (emailEntity.getTimestamp() != null) {
                long delay = Duration.between(emailEntity.getTimestamp(), Instant.now()).toMillis();
                emailEntity.setDelayTime(delay);
            }

            String recipients = emailEntity.getRecipients().stream()
                    .map(EmailEntity.Recipient::getEmail)
                    .collect(Collectors.joining(", "));

            log.info("Email #{} sent successfully for : {} ({}ms",
                    emailEntity.getId(),
                    recipients,
                    emailEntity.getDelayTime() != null ? emailEntity.getDelayTime() : "N/A");
        } catch (MailException | MessagingException ex) {
            String err = ex.getClass().getName() + ": " + ex.getMessage();
            emailEntity.setStatus(String.valueOf(MessageStatus.ERROR));
            emailEntity.setErrorMessage(err);

            String recipients = emailEntity.getRecipients() != null ?
                    emailEntity.getRecipients().stream()
                            .map(EmailEntity.Recipient::getEmail)
                            .collect(Collectors.joining(", ")) : "unknown";

            log.warn("Failed to send email #{} for {} (attempt {}): {}",
                    emailEntity.getId(),
                    recipients,
                    emailEntity.getAttempts(),
                    err);
            throw ex;
        } finally {
            emailRepository.save(emailEntity);
        }
    }
}