package com.example.emailservice;

import com.example.emailservice.model.EmailEntity;
import com.example.emailservice.model.MessageStatus;
import com.example.emailservice.repository.EmailRepository;
import com.example.emailservice.service.EmailSenderService;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

public class EmailSenderServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private EmailRepository emailRepository;

    @InjectMocks
    private EmailSenderService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new EmailSenderService(mailSender, emailRepository);
    }

    @Test
    public void testSendSuccess() throws MessagingException {
        // Arrange
        EmailEntity email = new EmailEntity();
        email.setId("1");
        email.setSubject("Test Subject");
        email.setContent("Test Content");
        email.setRecipients(List.of(new EmailEntity.Recipient("a@b.com")));
        email.setStatus(String.valueOf(MessageStatus.PENDING));
        email.setAttempts(0);
        email.setTimestamp(Instant.now());

        when(emailRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MimeMessage mimeMock = mock(MimeMessage.class);
        when(mailSender.createMimeMessage()).thenReturn(mimeMock);
        // mailSender.send should do nothing (success)
        doNothing().when(mailSender).send(any(MimeMessage.class));

        // Act
        service.sendEmail(email);

        // Assert
        assertThat(email.getStatus()).isEqualTo("SENT");
        assertThat(email.getErrorMessage()).isNull();
        assertThat(email.getAttempts()).isEqualTo(1);
        verify(mailSender, times(1)).send(any(MimeMessage.class));
        verify(emailRepository, times(1)).save(email);
    }

    @Test
    public void testSendFailure() {
        // Arrange
        EmailEntity email = new EmailEntity();
        email.setId("2");
        email.setSubject("Test Subject");
        email.setContent("Test Content");
        email.setRecipients(List.of(new EmailEntity.Recipient("a@b.com")));
        email.setStatus(String.valueOf(MessageStatus.PENDING));
        email.setAttempts(0);
        email.setTimestamp(Instant.now());

        when(emailRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MimeMessage mimeMock = mock(MimeMessage.class);
        when(mailSender.createMimeMessage()).thenReturn(mimeMock);
        // throw MailException on send
        doThrow(new MailException("SMTP fail") {})
                .when(mailSender).send(any(MimeMessage.class));

        // Act & Assert
        assertThatThrownBy(() -> service.sendEmail(email))
                .isInstanceOf(MailException.class)
                .hasMessageContaining("SMTP fail");

        assertThat(email.getStatus()).isEqualTo(String.valueOf(MessageStatus.ERROR));
        assertThat(email.getErrorMessage()).contains("SMTP fail");
        assertThat(email.getAttempts()).isEqualTo(1);
        verify(emailRepository, times(1)).save(email);
    }

    @Test
    public void testSendWithMultipleRecipients() throws MessagingException {
        // Arrange
        EmailEntity email = new EmailEntity();
        email.setId("3");
        email.setSubject("Test Subject");
        email.setContent("Test Content");
        email.setRecipients(List.of(
                new EmailEntity.Recipient("a@b.com"),
                new EmailEntity.Recipient("c@d.com"),
                new EmailEntity.Recipient("e@f.com")
        ));
        email.setStatus(String.valueOf(MessageStatus.PENDING));
        email.setAttempts(0);
        email.setTimestamp(Instant.now());

        when(emailRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MimeMessage mimeMock = mock(MimeMessage.class);
        when(mailSender.createMimeMessage()).thenReturn(mimeMock);
        doNothing().when(mailSender).send(any(MimeMessage.class));

        // Act
        service.sendEmail(email);

        // Assert
        assertThat(email.getStatus()).isEqualTo("SENT");
        assertThat(email.getRecipients()).hasSize(3);
        assertThat(email.getAttempts()).isEqualTo(1);

        // Verify that send was called once with the MimeMessage
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(1)).send(captor.capture());
        verify(emailRepository, times(1)).save(email);
        verify(mimeMock, times(3)).addRecipients(eq(Message.RecipientType.TO), anyString());
    }

    @Test
    public void testAttemptCountIncrement() throws MessagingException {
        // Arrange
        EmailEntity email = new EmailEntity();
        email.setId("4");
        email.setSubject("Test Subject");
        email.setContent("Test Content");
        email.setRecipients(List.of(new EmailEntity.Recipient("a@b.com")));
        email.setStatus(String.valueOf(MessageStatus.PENDING));
        email.setAttempts(2);
        email.setTimestamp(Instant.now());

        when(emailRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MimeMessage mimeMock = mock(MimeMessage.class);
        when(mailSender.createMimeMessage()).thenReturn(mimeMock);
        doNothing().when(mailSender).send(any(MimeMessage.class));

        // Act
        service.sendEmail(email);

        // Assert
        assertThat(email.getAttempts()).isEqualTo(3);
        assertThat(email.getLastAttemptTime()).isNotNull();
        verify(emailRepository).save(email);
    }
}
