/*
 * Copyright (c) 2009 - 2025 Red Hat, Inc.
 *
 * This software is licensed to you under the GNU General Public License,
 * version 2 (GPLv2). There is NO WARRANTY for this software, express or
 * implied, including the implied warranties of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. You should have received a copy of GPLv2
 * along with this software; if not, see
 * http://www.gnu.org/licenses/old-licenses/gpl-2.0.txt.
 *
 * Red Hat trademarks are not licensed under GPLv2. No permission is
 * granted to use or replicate Red Hat trademarks that are incorporated
 * in this software or its documentation.
 */
package org.candlepin.async;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.candlepin.config.ConfigProperties;
import org.candlepin.config.ConfigurationException;
import org.candlepin.config.DevConfig;
import org.candlepin.config.TestConfig;
import org.candlepin.messaging.CPMConsumer;
import org.candlepin.messaging.CPMConsumerConfig;
import org.candlepin.messaging.CPMException;
import org.candlepin.messaging.CPMMessage;
import org.candlepin.messaging.CPMMessageListener;
import org.candlepin.messaging.CPMSession;
import org.candlepin.messaging.CPMSessionConfig;
import org.candlepin.messaging.CPMSessionFactory;
import org.candlepin.model.AsyncJobStatus;
import org.candlepin.model.AsyncJobStatus.JobState;
import org.candlepin.test.TestUtil;
import org.candlepin.util.ObjectMapperFactory;

import com.google.inject.persist.UnitOfWork;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import tools.jackson.databind.ObjectMapper;


class JobMessageReceiverTest {

    private JobManager jobManager;
    private DevConfig config;
    private CPMSessionFactory cpmSessionFactory;
    private ObjectMapper mapper;
    private UnitOfWork unitOfWork;

    // Collected state issued on a per-test basis
    private CPMSession session;
    private CPMConsumer consumer;
    private ThreadLocal<CPMMessageListener> listenerContainer;

    @BeforeEach
    void setUp() throws Exception {
        this.config = TestConfig.defaults();
        this.jobManager = mock(JobManager.class);
        this.unitOfWork = mock(UnitOfWork.class);
        this.mapper = ObjectMapperFactory.getObjectMapper();

        // Set the number of threads/consumers to 1 so we don't have to worry about
        // clobbering any collected state during consumer creation
        this.config.setProperty(ConfigProperties.ASYNC_JOBS_THREADS, "1");

        // Reset collected state between tests
        this.listenerContainer = new ThreadLocal<>();
        this.consumer = this.createMockCPMConsumer(this.listenerContainer);
        this.session = this.createMockCPMSession(this.consumer);
        this.cpmSessionFactory = this.createMockCPMSessionFactory(this.session);
    }

    private CPMSessionFactory createMockCPMSessionFactory(CPMSession session) throws CPMException {
        CPMSessionFactory factory = mock(CPMSessionFactory.class);
        CPMSessionConfig config = new CPMSessionConfig();

        doReturn(true).when(factory).isInitialized();
        doReturn(config).when(factory).createSessionConfig();

        doAnswer(iom -> session)
            .when(factory)
            .createSession();

        doAnswer(iom -> session)
            .when(factory)
            .createSession(any(CPMSessionConfig.class));

        return factory;
    }

    private CPMSession createMockCPMSession(CPMConsumer consumer) throws CPMException {
        CPMSession session = mock(CPMSession.class);

        doAnswer(iom -> new CPMConsumerConfig()).when(session).createConsumerConfig();
        doReturn(consumer).when(session).createConsumer();
        doReturn(consumer).when(session).createConsumer(any(CPMConsumerConfig.class));
        doReturn(session).when(consumer).getSession();

        return session;
    }

    @SuppressWarnings("indentation")
    private CPMConsumer createMockCPMConsumer(ThreadLocal<CPMMessageListener> container) throws CPMException {
        CPMConsumer consumer = mock(CPMConsumer.class);

        doAnswer(iom -> {
            container.set((CPMMessageListener) iom.getArguments()[0]);
            return consumer;
        })
            .when(consumer)
            .setMessageListener(any(CPMMessageListener.class));

        doAnswer(iom -> container.get())
            .when(consumer)
            .getMessageListener();

        return consumer;
    }

    private CPMMessage createCPMMessage(String jobId, String jobKey) {
        CPMMessage message = mock(CPMMessage.class);
        String body = String.format("{ \"jobId\": \"%s\", \"jobKey\": \"%s\" }", jobId, jobKey);

        doReturn(body).when(message).getBody();

        return message;
    }

    private JobMessageReceiver buildJobMessageReceiver() throws Exception {
        JobMessageReceiver receiver = new JobMessageReceiver(this.config, this.cpmSessionFactory,
            this.mapper, this.unitOfWork);

        receiver.initialize(this.jobManager);

        return receiver;
    }

    @Test
    void receiveAddressCannotBeNull() {
        this.config.clearProperty(ConfigProperties.ASYNC_JOBS_RECEIVE_ADDRESS);

        assertThatExceptionOfType(ConfigurationException.class).isThrownBy(() -> new JobMessageReceiver(
            this.config, this.cpmSessionFactory, this.mapper, this.unitOfWork));
    }

    @Test
    void receiveAddressCannotBeEmpty() {
        this.config.setProperty(ConfigProperties.ASYNC_JOBS_RECEIVE_ADDRESS, "");

        assertThatExceptionOfType(ConfigurationException.class).isThrownBy(this::buildJobMessageReceiver);
    }

    @Test
    void createsConsumersListeningOnConfiguredQueue() throws Exception {
        String queue = TestUtil.randomString("test_queue");
        this.config.setProperty(ConfigProperties.ASYNC_JOBS_RECEIVE_ADDRESS, queue);

        ArgumentCaptor<CPMConsumerConfig> captor = ArgumentCaptor.forClass(CPMConsumerConfig.class);

        this.buildJobMessageReceiver();

        verify(this.session).createConsumer(captor.capture());

        CPMConsumerConfig config = captor.getValue();
        assertThat(config).isNotNull();
        assertThat(config.getQueue()).isEqualTo(queue);
    }

    @Test
    void createsConsumersUsingConfiguredFilter() throws Exception {
        String filter = TestUtil.randomString("test_filter");
        this.config.setProperty(ConfigProperties.ASYNC_JOBS_RECEIVE_FILTER, filter);

        ArgumentCaptor<CPMConsumerConfig> captor = ArgumentCaptor.forClass(CPMConsumerConfig.class);

        this.buildJobMessageReceiver();

        verify(this.session).createConsumer(captor.capture());

        CPMConsumerConfig config = captor.getValue();
        assertThat(config).isNotNull();
        assertThat(config.getMessageFilter()).isEqualTo(filter);
    }

    @Test
    void messageAckAndSessionCommitOnSuccess() throws Exception {
        CPMMessage message = this.createCPMMessage("test_id", "test_key");
        this.buildJobMessageReceiver();
        CPMMessageListener listener = this.listenerContainer.get();
        assertThat(listener).isNotNull();

        listener.handleMessage(this.session, this.consumer, message);

        verify(message, times(1)).acknowledge();
        verify(this.session, times(1)).commit();
        verify(this.session, never()).rollback();

        verify(this.unitOfWork, times(1)).begin();
        verify(this.unitOfWork, times(1)).end();
    }

    @Test
    void messageCommitOnJobExecutionException() throws Exception {
        CPMMessage message = this.createCPMMessage("test_id", "test_key");
        this.buildJobMessageReceiver();
        CPMMessageListener listener = this.listenerContainer.get();
        assertThat(listener).isNotNull();

        doThrow(new JobExecutionException()).when(this.jobManager).executeJob(any(JobMessage.class));

        listener.handleMessage(this.session, this.consumer, message);

        verify(message, times(1)).acknowledge();
        verify(this.session, times(1)).commit();
        verify(this.session, never()).rollback();

        verify(this.unitOfWork, times(1)).begin();
        verify(this.unitOfWork, times(1)).end();
    }

    @Test
    void messageCommitOnTerminalJobStateManagementException() throws Exception {
        CPMMessage message = this.createCPMMessage("test_id", "test_key");
        this.buildJobMessageReceiver();
        CPMMessageListener listener = this.listenerContainer.get();
        assertThat(listener).isNotNull();

        JobStateManagementException exception = new JobStateManagementException(new AsyncJobStatus(),
            JobState.RUNNING, JobState.FAILED, true);

        doThrow(exception).when(this.jobManager).executeJob(any(JobMessage.class));

        listener.handleMessage(this.session, this.consumer, message);

        verify(message, times(1)).acknowledge();
        verify(this.session, times(1)).commit();
        verify(this.session, never()).rollback();

        verify(this.unitOfWork, times(1)).begin();
        verify(this.unitOfWork, times(1)).end();
    }

    @Test
    void messageRollbackOnNonTerminalJobStateManagementException() throws Exception {
        CPMMessage message = this.createCPMMessage("test_id", "test_key");
        this.buildJobMessageReceiver();
        CPMMessageListener listener = this.listenerContainer.get();
        assertThat(listener).isNotNull();

        JobStateManagementException exception = new JobStateManagementException(new AsyncJobStatus(),
            JobState.RUNNING, JobState.FAILED_WITH_RETRY, false);

        doThrow(exception).when(this.jobManager).executeJob(any(JobMessage.class));

        listener.handleMessage(this.session, this.consumer, message);

        verify(message, times(1)).acknowledge();
        verify(this.session, never()).commit();
        verify(this.session, times(1)).rollback();

        verify(this.unitOfWork, times(1)).begin();
        verify(this.unitOfWork, times(1)).end();
    }

    @Test
    void messageRollbackOnMessageDispatchException() throws Exception {
        CPMMessage message = this.createCPMMessage("test_id", "test_key");
        this.buildJobMessageReceiver();
        CPMMessageListener listener = this.listenerContainer.get();
        assertThat(listener).isNotNull();

        doThrow(new JobMessageDispatchException()).when(this.jobManager).executeJob(any(JobMessage.class));

        listener.handleMessage(this.session, this.consumer, message);

        verify(message, times(1)).acknowledge();
        verify(this.session, never()).commit();
        verify(this.session, times(1)).rollback();

        verify(this.unitOfWork, times(1)).begin();
        verify(this.unitOfWork, times(1)).end();
    }

    @Test
    void messageCommitOnTerminalJobException() throws Exception {
        CPMMessage message = this.createCPMMessage("test_id", "test_key");
        this.buildJobMessageReceiver();
        CPMMessageListener listener = this.listenerContainer.get();
        assertThat(listener).isNotNull();

        doThrow(new JobException(true)).when(this.jobManager).executeJob(any(JobMessage.class));

        listener.handleMessage(this.session, this.consumer, message);

        verify(message, times(1)).acknowledge();
        verify(this.session, times(1)).commit();
        verify(this.session, never()).rollback();

        verify(this.unitOfWork, times(1)).begin();
        verify(this.unitOfWork, times(1)).end();
    }

    @Test
    void messageRollbackOnNonTerminalJobException() throws Exception {
        CPMMessage message = this.createCPMMessage("test_id", "test_key");
        this.buildJobMessageReceiver();
        CPMMessageListener listener = this.listenerContainer.get();
        assertThat(listener).isNotNull();

        doThrow(new JobException(false)).when(this.jobManager).executeJob(any(JobMessage.class));

        listener.handleMessage(this.session, this.consumer, message);

        verify(message, times(1)).acknowledge();
        verify(this.session, never()).commit();
        verify(this.session, times(1)).rollback();

        verify(this.unitOfWork, times(1)).begin();
        verify(this.unitOfWork, times(1)).end();
    }

    @Test
    void messageRollbackOnMessageProcessingException() throws Exception {
        CPMMessage message = this.createCPMMessage("test_id", "test_key");

        this.mapper = mock(ObjectMapper.class);
        doThrow(new RuntimeException("kaboom")).when(this.mapper).readValue(anyString(), any(Class.class));

        this.buildJobMessageReceiver();
        CPMMessageListener listener = this.listenerContainer.get();
        assertThat(listener).isNotNull();

        listener.handleMessage(this.session, this.consumer, message);

        verify(message, times(1)).acknowledge();
        verify(this.session, never()).commit();
        verify(this.session, times(1)).rollback();

        verify(this.unitOfWork, times(0)).begin();
        verify(this.unitOfWork, times(1)).end();
    }

    @Test
    void startWithClosedAndOpenSessions() throws Exception {
        this.config.setProperty(ConfigProperties.ASYNC_JOBS_THREADS, "3");

        CPMSession initialSession1 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        CPMSession initialSession2 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        CPMSession initialSession3 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        doReturn(true).when(initialSession1).isClosed();
        doReturn(false).when(initialSession2).isClosed();
        doReturn(true).when(initialSession3).isClosed();

        CPMSession recreatedSession1 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        CPMSession recreatedSession3 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));

        doReturn(initialSession1).doReturn(initialSession2).doReturn(initialSession3)
        // Session 2 is open and should not be recreated
        .doReturn(recreatedSession1).doReturn(recreatedSession3)
            .when(this.cpmSessionFactory)
            .createSession(any(CPMSessionConfig.class));

        JobMessageReceiver receiver = buildJobMessageReceiver();

        receiver.start();

        verify(recreatedSession1).start();
        verify(recreatedSession3).start();
    }

    @Test
    void startWithCPMExceptionWhenCreatingSession() throws Exception {
        this.config.setProperty(ConfigProperties.ASYNC_JOBS_THREADS, "3");

        CPMSession initialSession1 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        CPMSession initialSession2 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        CPMSession initialSession3 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        doReturn(true).when(initialSession1).isClosed();
        doReturn(true).when(initialSession2).isClosed();
        doReturn(true).when(initialSession3).isClosed();

        CPMSession recreatedSession1 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        doReturn(false).when(recreatedSession1).isClosed();

        doReturn(initialSession1).doReturn(initialSession2).doReturn(initialSession3)
        // Throw a CPMException when we attempt to recreate initialSession2
        .doReturn(recreatedSession1).doThrow(new CPMException())
            .when(this.cpmSessionFactory)
            .createSession(any(CPMSessionConfig.class));

        JobMessageReceiver receiver = buildJobMessageReceiver();

        assertThatExceptionOfType(JobException.class).isThrownBy(() -> receiver.start());
        // We should only start the first session
        verify(recreatedSession1).start();

        // When we attempt to start again, we should start recreate initialSession2 and initialSession3

        CPMSession recreatedSession2 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        doReturn(false).when(recreatedSession2).isClosed();
        CPMSession recreatedSession3 = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        doReturn(false).when(recreatedSession3).isClosed();

        doReturn(recreatedSession2).doReturn(recreatedSession3)
            .when(this.cpmSessionFactory)
            .createSession(any(CPMSessionConfig.class));

        receiver.start();
        // Session1 was already opened, but we should attempt to start open sessions as well.
        verify(recreatedSession1, times(2)).start();
        verify(recreatedSession2).start();
        verify(recreatedSession3).start();
    }

    @Test
    void startShouldStartAnOpenSession() throws Exception {
        this.config.setProperty(ConfigProperties.ASYNC_JOBS_THREADS, "1");

        CPMSession session = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        doReturn(false).when(session).isClosed();
        doReturn(session).when(this.cpmSessionFactory).createSession(any(CPMSessionConfig.class));
        JobMessageReceiver receiver = buildJobMessageReceiver();

        receiver.start();

        verify(session).start();
    }

    @Test
    void startWhenNotSuspended() throws Exception {
        CPMSession session = createMockCPMSession(createMockCPMConsumer(new ThreadLocal<>()));
        doReturn(true).when(session).isClosed();
        doReturn(session).when(this.cpmSessionFactory).createSession(any(CPMSessionConfig.class));

        JobMessageReceiver receiver = buildJobMessageReceiver();

        // Initial start to create the session and move out of suspend mode
        receiver.start();
        verify(session).start();

        // Running start again should not do anything
        receiver.start();
        verify(session).start();
    }

}
