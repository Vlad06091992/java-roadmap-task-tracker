package io.roadmap.tasktracker.emailsender.kafka;

import io.roadmap.tasktracker.emailsender.event.EmailReportRequestedEvent;
import io.roadmap.tasktracker.emailsender.event.UserRegisteredEvent;
import io.roadmap.tasktracker.emailsender.services.EmailService;
import io.roadmap.tasktracker.emailsender.services.EventInboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringBootTest
@ActiveProfiles("test")
class KafkaMessageListenerTest {

    @Autowired
    private KafkaMessageListener listener;

    @MockitoBean
    private EmailService emailService;

    @MockitoBean
    private EventInboxService eventInboxService;

    @BeforeEach
    void resetMocks() {
        Mockito.reset(emailService, eventInboxService);
    }

    @Test
    @DisplayName("onUserCreated registers the SAME UserRegisteredEvent instance with the inbox service")
    void onUserCreatedForwardsSameEventInstanceToInboxService() {
        UserRegisteredEvent event =
                new UserRegisteredEvent("alice", "a@x.com", "Hello alice !", "1b0f2b5e-6c1d-4a4e-9a3f-0a6c5d7e8f90");

        listener.onUserCreated(event);

        ArgumentCaptor<UserRegisteredEvent> captor = ArgumentCaptor.forClass(UserRegisteredEvent.class);
        verify(eventInboxService).registerProcessedEvent(captor.capture());
        assertThat(captor.getValue()).isSameAs(event);
    }

    @Test
    @DisplayName("onUserCreated does NOT swallow failures: a RuntimeException propagates out of the handler")
    void onUserCreatedPropagatesInboxRegistrationFailure() {
        UserRegisteredEvent event =
                new UserRegisteredEvent("alice", "a@x.com", "Hello alice !", "1b0f2b5e-6c1d-4a4e-9a3f-0a6c5d7e8f90");
        doThrow(new RuntimeException("db down"))
                .when(eventInboxService).registerProcessedEvent(any(UserRegisteredEvent.class));

        assertThatThrownBy(() -> listener.onUserCreated(event))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");

        verify(eventInboxService).registerProcessedEvent(event);
        verifyNoInteractions(emailService);
    }

    @Test
    @DisplayName("onEmailReportRequested sends the report email with exact args and mockDelivery=true")
    void onEmailReportRequestedSendsReportEmailAlwaysMockDelivered() {
        EmailReportRequestedEvent report = new EmailReportRequestedEvent("bob", "b@x.com", "weekly");

        listener.onEmailReportRequested(report);

        verify(emailService).sendSimpleEmail("b@x.com", "Tasks report", "Hello weekly !", true);
        verifyNoInteractions(eventInboxService);
    }

    @Test
    @DisplayName("onEmailReportRequested swallows MailException")
    void onEmailReportRequestedSwallowsMailSendException() {
        EmailReportRequestedEvent report = new EmailReportRequestedEvent("bob", "b@x.com", "weekly");
        doThrow(new MailSendException("smtp down"))
                .when(emailService).sendSimpleEmail(anyString(), anyString(), anyString(), anyBoolean());

        assertThatCode(() -> listener.onEmailReportRequested(report)).doesNotThrowAnyException();

        verify(emailService).sendSimpleEmail("b@x.com", "Tasks report", "Hello weekly !", true);
    }
}