/*
 * Copyright (c) 2009 - 2023 Red Hat, Inc.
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
import static org.assertj.core.api.Assertions.fail;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.candlepin.async.JobManager.ManagerState;
import org.candlepin.audit.EventSink;
import org.candlepin.auth.Access;
import org.candlepin.auth.SystemPrincipal;
import org.candlepin.auth.UserPrincipal;
import org.candlepin.auth.permissions.OwnerPermission;
import org.candlepin.auth.permissions.Permission;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.Configuration;
import org.candlepin.config.DevConfig;
import org.candlepin.config.TestConfig;
import org.candlepin.controller.mode.CandlepinModeManager;
import org.candlepin.controller.mode.CandlepinModeManager.Mode;
import org.candlepin.guice.CandlepinRequestScope;
import org.candlepin.guice.PrincipalProvider;
import org.candlepin.logging.LoggingUtil;
import org.candlepin.model.AsyncJobStatus;
import org.candlepin.model.AsyncJobStatus.JobState;
import org.candlepin.model.AsyncJobStatusCurator;
import org.candlepin.model.AsyncJobStatusCurator.AsyncJobStatusQueryArguments;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.util.Util;

import com.google.inject.Injector;

import org.apache.commons.lang3.tuple.ImmutablePair;
import org.hibernate.Session;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.mockito.stubbing.Answer;
import org.quartz.CronScheduleBuilder;
import org.quartz.CronTrigger;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.JobPersistenceException;
import org.quartz.ListenerManager;
import org.quartz.Scheduler;
import org.quartz.SchedulerFactory;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.impl.StdSchedulerFactory;
import org.quartz.impl.matchers.GroupMatcher;
import org.slf4j.MDC;
import org.slf4j.event.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;


/**
 * Test suite for the JobManager class
 */
@Execution(ExecutionMode.CONCURRENT)
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class JobManagerTest {

    private static class StateCollectingStatus extends AsyncJobStatus {
        private final List<JobState> states = new ArrayList<>();
        private final String id;

        public StateCollectingStatus(String id) {
            this.id = id;
        }

        @Override
        public String getId() {
            return this.id;
        }

        @Override
        public AsyncJobStatus setState(final JobState state) {
            super.setState(state);
            this.states.add(state);
            return this;
        }

        public List<JobState> getCollectedStates() {
            return this.states;
        }
    }

    /** Job class to use for testing */
    private static class TestJob implements AsyncJob {
        public static final String JOB_KEY = "TestJob";

        @Override
        public void execute(JobExecutionContext context) throws JobExecutionException {
            // intentionally left empty
        }
    }


    private static final String JOB_ID = "jobId";

    private DevConfig config;
    private SchedulerFactory schedulerFactory;
    private ListenerManager listenerManager;
    private CandlepinModeManager modeManager;
    private AsyncJobStatusCurator jobCurator;
    private OwnerCurator ownerCurator;
    private JobMessageDispatcher dispatcher;
    private JobMessageReceiver receiver;
    private PrincipalProvider principalProvider;
    private CandlepinRequestScope requestScope;
    private Injector injector;
    private EventSink eventSink;

    private Scheduler scheduler;
    private List<ImmutablePair<String, String>> scheduledJobs;


    @BeforeAll
    static void beforeAll() {
        JobManager.registerJob(TestJob.JOB_KEY, TestJob.class);
    }

    @BeforeEach
    void setUp() throws Exception {
        MDC.clear();

        this.config = TestConfig.defaults();
        this.schedulerFactory = mock(SchedulerFactory.class);
        this.listenerManager = mock(ListenerManager.class);
        this.modeManager = mock(CandlepinModeManager.class);
        this.ownerCurator = mock(OwnerCurator.class);
        this.dispatcher = mock(JobMessageDispatcher.class);
        this.receiver = mock(JobMessageReceiver.class);
        this.jobCurator = mock(AsyncJobStatusCurator.class);
        this.principalProvider = mock(PrincipalProvider.class);
        this.requestScope = mock(CandlepinRequestScope.class);
        this.injector = mock(Injector.class);
        this.eventSink = mock(EventSink.class);

        this.scheduler = mock(Scheduler.class);
        this.scheduledJobs = new LinkedList<>();

        Session session = mock(Session.class);

        doReturn(this.eventSink).when(this.injector).getInstance(EventSink.class);
        doReturn(this.jobCurator).when(this.injector).getInstance(AsyncJobStatusCurator.class);
        doReturn(session).when(this.jobCurator).currentSession();
        doAnswer(returnsFirstArg()).when(this.jobCurator).merge(Mockito.any(AsyncJobStatus.class));
        doAnswer(returnsFirstArg()).when(this.jobCurator).create(Mockito.any(AsyncJobStatus.class));
        doReturn(this.scheduler).when(this.schedulerFactory).getScheduler();
        doReturn(this.listenerManager).when(this.scheduler).getListenerManager();

        doAnswer(new Answer<Date>() {
            @Override
            public Date answer(InvocationOnMock invocation) {
                Object[] args = invocation.getArguments();
                String key = null;
                String schedule = null;

                if (args[0] != null) {
                    if (((JobDetail) args[0]).getKey() != null) {
                        key = ((JobDetail) args[0]).getKey().getName();
                    }
                    else {
                        key = "null job key";
                    }
                }

                if (args[1] instanceof CronTrigger) {
                    schedule = ((CronTrigger) args[1]).getCronExpression();
                }
                else {
                    schedule = "unknown trigger: " +
                        (args[1] != null ? args[1].getClass().getName() : "null");
                }

                scheduledJobs.add(new ImmutablePair<>(key, schedule));
                return null; // This is probably bad, but at the time of writing, it'll work.
            }
        }).when(this.scheduler).scheduleJob(Mockito.any(JobDetail.class), Mockito.any(Trigger.class));
    }

    private void verifyScheduledJob(String key, String schedule) {
        String actual = null;

        for (ImmutablePair<String, String> job : this.scheduledJobs) {
            if (key.equals(job.getKey())) {
                actual = job.getValue();
            }
        }

        if (schedule != null) {
            assertThat(actual).isEqualTo(schedule);
        }
        else {
            assertThat(actual).isNull();
        }
    }

    private void verifyNotScheduled(String key) {
        for (ImmutablePair<String, String> job : this.scheduledJobs) {
            assertThat(job.getKey()).isNotEqualTo(key);
        }
    }

    private JobManager createJobManager() {
        return createJobManager(this.dispatcher, this.config);
    }

    private JobManager createJobManager(Configuration config) {
        return createJobManager(this.dispatcher, config);
    }

    private JobManager createJobManager(JobMessageDispatcher dispatcher, Configuration config) {
        return new JobManager(config, this.schedulerFactory, this.modeManager, this.jobCurator,
            this.ownerCurator, dispatcher, this.receiver, this.principalProvider, this.requestScope,
            () -> this.eventSink, this.injector);
    }

    private JobArguments buildJobArguments(Map<String, Object> args) {
        Map<String, String> serialized = new HashMap<>();

        if (args != null) {
            for (Map.Entry<String, Object> entry : args.entrySet()) {
                serialized.put(entry.getKey(), JobArguments.serialize(entry.getValue()));
            }
        }

        return new JobArguments(serialized);
    }

    private AsyncJobStatus createJobStatus(String jobId) {
        return createJobStatus(jobId, null, null);
    }

    private AsyncJobStatus createJobStatus(String jobId, Owner owner) {
        return createJobStatus(jobId, owner, null);
    }

    private AsyncJobStatus createJobStatus(String jobId, Owner owner, JobState state) {
        AsyncJobStatus status = spy(new AsyncJobStatus());

        // TODO: Stop doing this when we stop relying on Hibernate to generate the ID for us
        when(status.getId()).thenReturn(jobId);


        if (state != null) {
            status.setState(state);
        }

        status.setContextOwner(owner);

        return status;
    }

    private AsyncJobStatus injectMockedJobStatus(AsyncJobStatus status) {
        String id = status.getId();

        doReturn(status).when(this.jobCurator).get(id);
        doReturn(status).when(this.jobCurator).lockAndLoad(id);

        return status;
    }

    @Test
    void jobShouldFailWhenJobStatusIsNotFound() {
        doReturn(null).when(jobCurator).get(anyString());

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        Throwable throwable = assertThatExceptionOfType(JobInitializationException.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY))).actual();
        assertThat(throwable.getMessage()).contains("Unable to find");
    }

    public static Stream<Arguments> terminalJobStatesProviderSansCanceled() {
        return Arrays.stream(JobState.values())
            .filter(state -> state != null && state.isTerminal())
            .filter(state -> state != null && state != JobState.CANCELED)
            .map(state -> Arguments.of(state));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("terminalJobStatesProviderSansCanceled")
    void jobShouldFailWhenJobStateIsTerminal(JobState state) {
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(state);

        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        Throwable throwable = assertThatExceptionOfType(JobInitializationException.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY))).actual();
        assertThat(throwable.getMessage()).contains("unknown or terminal state");
    }

    @Test
    void shouldFailWhenJobCouldNotBeConstructed() {
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY);

        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        Throwable throwable = assertThatExceptionOfType(JobInitializationException.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY))).actual();
        assertThat(throwable.getMessage()).contains("Unable to instantiate");
    }

    @Test
    void jobShouldBeExecuted() throws Exception {
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED);

        final AsyncJob spy = mock(AsyncJob.class);
        doReturn(spy).when(injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        verify(spy).execute(any());
    }

    @Test
    void jobManagerDoesNotExecuteCanceledJob() throws Exception {
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.CANCELED);

        final AsyncJob spy = mock(AsyncJob.class);
        doReturn(spy).when(injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        verify(spy, never()).execute(any());
    }

    public static Stream<Arguments> loggingContextArgProvider() {
        Owner owner1 = new Owner()
            .setId("test_owner_id-1")
            .setKey("test_owner-1")
            .setDisplayName("owner_name-1");

        Owner owner2 = new Owner()
            .setId("test_owner_id-2")
            .setKey("test_owner-2")
            .setDisplayName("owner_name-2")
            .setLogLevel(Level.DEBUG);

        String jobLogLevel = Level.TRACE.name();

        return Stream.of(
            Arguments.of(null, null, null),
            Arguments.of(null, jobLogLevel, jobLogLevel),
            Arguments.of(owner1, null, owner1.getLogLevel()),
            Arguments.of(owner1, jobLogLevel, jobLogLevel),
            Arguments.of(owner2, null, owner2.getLogLevel()),
            Arguments.of(owner2, jobLogLevel, jobLogLevel));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("loggingContextArgProvider")
    void loggingContextConfiguration(Owner owner, String jobLogLevel, String expectedLogLevel)
        throws Exception {

        int metadataEntries = 3;

        // Setup environment
        AsyncJobStatus status = this.createJobStatus(JOB_ID, owner)
            .setJobKey(TestJob.JOB_KEY)
            .setLogLevel(jobLogLevel);

        Map<String, String> mdcCapture = new HashMap<>();
        AsyncJob captureJob = jdata -> { mdcCapture.putAll(MDC.getCopyOfContextMap()); };

        doReturn(captureJob).when(injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        if (owner != null) {
            doReturn(owner).when(this.ownerCurator).get(owner.getId());
        }

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        assertThat(mdcCapture)
                .containsEntry("requestType", "job")
                .containsEntry("requestUuid", status.getId())
                .containsEntry("jobKey", status.getJobKey())
                .containsEntry("logLevel", expectedLogLevel);

        if (owner != null) {
            assertThat(mdcCapture).containsEntry(LoggingUtil.MDC_OWNER_KEY, owner.getKey());
        }
        else {
            assertThat(mdcCapture.get(LoggingUtil.MDC_OWNER_KEY)).isNull();
        }
    }

    @Test
    void environmentSetupGracefullyHandlesOwnerLookupFailure() throws Exception {
        Owner owner = new Owner()
            .setId("dead owner id")
            .setKey("test_owner")
            .setDisplayName("test_owner");

        AsyncJobStatus status = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setContextOwner(owner));

        doReturn(JOB_ID).when(status).getId();
        doReturn(mock(AsyncJob.class)).when(injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));
        // This should not fail
    }

    @Test
    void mdcStateIsMaintained() throws Exception {
        AsyncJobStatus status = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY));

        doReturn(JOB_ID).when(status).getId();
        doReturn(mock(AsyncJob.class)).when(injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        MDC.put("some_shared_key", "global_value");
        MDC.put("some_other_key", "global_value");

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        // We should only have the two values we set directly
        assertThat(MDC.get("some_shared_key")).isEqualTo("global_value");
        assertThat(MDC.get("some_other_key")).isEqualTo("global_value");
        assertThat(MDC.get("job_metadata")).isNull();
    }

    @Test
    void jobManagerUsesHostnameAsDefaultNodeName() throws Exception {
        JobManager manager = this.createJobManager(config);
        manager.initialize();
        manager.start();

        AsyncJobStatus result = manager.queueJob(JobConfig.forJob(TestJob.JOB_KEY));
        assertThat(result).isNotNull();

        String origin = result.getOrigin();
        assertThat(origin).isEqualTo(Util.getHostname());
    }

    @Test
    void jobManagerUsesConfiguredNameAsNodeNameWhenPresent() throws Exception {
        String nodeName = "custom node name";
        this.config.setProperty(ConfigProperties.ASYNC_JOBS_NODE_NAME, nodeName);

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        AsyncJobStatus result = manager.queueJob(JobConfig.forJob(TestJob.JOB_KEY));
        assertThat(result).isNotNull();

        String origin = result.getOrigin();
        assertThat(origin).isEqualTo(nodeName);
    }

    @Test
    void shouldSendEvents() throws Exception {
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED);

        doReturn(mock(AsyncJob.class)).when(injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        verify(this.eventSink).sendEvents();
    }

    @Test
    void shouldRollbackEventsOfFailedJob() {
        final AsyncJob job = jdata -> {
            throw new JobExecutionException();
        };

        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED);

        doReturn(job).when(injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        try {
            manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));
            fail("Should not happen");
        }
        catch (JobException e) {
            verify(this.eventSink).rollback();
        }
    }

    @Test
    void successfulJobShouldEndAsCompleted() throws Exception {
        final StateCollectingStatus status = new StateCollectingStatus(JOB_ID);
        status.setJobKey(TestJob.JOB_KEY);

        doReturn(mock(AsyncJob.class)).when(injector).getInstance(TestJob.class);
        doReturn(new AsyncJobStatus().setState(JobState.QUEUED)).when(jobCurator).get(anyString());
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        List<JobState> collected = status.getCollectedStates();

        assertThat(collected).isNotNull();
        assertThat(collected).hasSize(2);
        assertThat(collected).contains(JobState.RUNNING, JobState.FINISHED);
    }

    @Test
    void executeJobProperlyRecoversFromExceptions() throws Exception {
        StateCollectingStatus status = new StateCollectingStatus(JOB_ID);
        status.setJobKey(TestJob.JOB_KEY);

        AsyncJob mockJob = mock(AsyncJob.class);
        doThrow(new RuntimeException("test exception")).when(mockJob).execute(any(JobExecutionContext.class));

        doReturn(mockJob).when(injector).getInstance(TestJob.class);
        doReturn(new AsyncJobStatus().setState(JobState.QUEUED)).when(jobCurator).get(anyString());
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        assertThatExceptionOfType(Throwable.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));

        List<JobState> jobStates = status.getCollectedStates();

        assertThat(jobStates).isNotNull();
        assertThat(jobStates).hasSize(2);
        assertThat(jobStates).contains(JobState.RUNNING, JobState.FAILED);
    }

    @Test
    void executeJobRetriesOnException() throws Exception {
        StateCollectingStatus status = new StateCollectingStatus(JOB_ID);
        status.setMaxAttempts(2)
            .setJobKey(TestJob.JOB_KEY);

        AsyncJob mockJob = mock(AsyncJob.class);
        doThrow(new RuntimeException("test exception")).when(mockJob).execute(any(JobExecutionContext.class));

        doReturn(mockJob).when(injector).getInstance(TestJob.class);
        doReturn(new AsyncJobStatus().setState(JobState.QUEUED)).when(jobCurator).get(anyString());
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        // Note that this won't go through the cycle multiple times
        assertThatExceptionOfType(Throwable.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));

        List<JobState> jobStates = status.getCollectedStates();

        assertThat(jobStates).isNotNull();
        assertThat(jobStates).hasSize(3);
        assertThat(jobStates).contains(JobState.RUNNING, JobState.FAILED_WITH_RETRY, JobState.QUEUED);
    }

    @Test
    void executeJobDoesNotRetryOnTerminalException() throws Exception {
        StateCollectingStatus status = new StateCollectingStatus(JOB_ID);
        status.setMaxAttempts(100)
            .setJobKey(TestJob.JOB_KEY);


        AsyncJob mockJob = mock(AsyncJob.class);
        JobExecutionException exception = new JobExecutionException("test exception", true);
        doThrow(exception).when(mockJob).execute(any(JobExecutionContext.class));

        doReturn(mockJob).when(injector).getInstance(TestJob.class);
        doReturn(new AsyncJobStatus().setState(JobState.QUEUED)).when(jobCurator).get(anyString());
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        assertThatExceptionOfType(Throwable.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));

        List<JobState> jobStates = status.getCollectedStates();

        assertThat(jobStates).isNotNull();
        assertThat(jobStates).hasSize(2);
        assertThat(jobStates).contains(JobState.RUNNING, JobState.FAILED);
    }

    @Test
    void executeJobProperlyRecoversFromErrors() throws Exception {
        StateCollectingStatus status = new StateCollectingStatus(JOB_ID);
        status.setJobKey(TestJob.JOB_KEY);

        AsyncJob mockJob = mock(AsyncJob.class);
        doThrow(new Error("test error, do not retry")).when(mockJob).execute(any(JobExecutionContext.class));

        doReturn(mockJob).when(injector).getInstance(TestJob.class);
        doReturn(new AsyncJobStatus().setState(JobState.QUEUED)).when(jobCurator).get(anyString());
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        assertThatExceptionOfType(Throwable.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));

        List<JobState> jobStates = status.getCollectedStates();

        assertThat(jobStates).isNotNull();
        assertThat(jobStates).hasSize(2);
        assertThat(jobStates).contains(JobState.RUNNING, JobState.FAILED);
    }

    @Test
    void executeJobIgnoresRetriesOnError() throws Exception {
        StateCollectingStatus status = new StateCollectingStatus(JOB_ID);
        status.setMaxAttempts(100)
            .setJobKey(TestJob.JOB_KEY);

        AsyncJob mockJob = mock(AsyncJob.class);
        doThrow(new Error("test error, do not retry")).when(mockJob).execute(any(JobExecutionContext.class));

        doReturn(mockJob).when(injector).getInstance(TestJob.class);
        doReturn(new AsyncJobStatus().setState(JobState.QUEUED)).when(jobCurator).get(anyString());
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        assertThatExceptionOfType(Throwable.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));

        List<JobState> collected = status.getCollectedStates();

        assertThat(collected).isNotNull();
        assertThat(collected).hasSize(2);
        assertThat(collected).contains(JobState.RUNNING, JobState.FAILED);
    }

    @Test
    void shouldSetJobExecutor() throws Exception {
        final AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY);

        doReturn(mock(AsyncJob.class)).when(injector).getInstance(TestJob.class);
        doReturn(new AsyncJobStatus().setState(JobState.QUEUED)).when(jobCurator).get(anyString());
        this.injectMockedJobStatus(status);

        final JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        assertThat(status.getExecutor()).isNotEmpty();
    }

    @Test
    void failedJobShouldEndAsFailed() {
        final StateCollectingStatus status = new StateCollectingStatus(JOB_ID);
        status.setJobKey(TestJob.JOB_KEY);

        final AsyncJob mock = jdata -> {
            throw new JobExecutionException();
        };

        doReturn(mock).when(injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobManager manager = createJobManager();
        manager.initialize();
        manager.start();

        try {
            manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));
            fail("Should not happen");
        }
        catch (JobException e) {
            List<JobState> collected = status.getCollectedStates();

            assertThat(collected).isNotNull();
            assertThat(collected).hasSize(2);
            assertThat(collected).contains(JobState.RUNNING, JobState.FAILED);
        }
    }

    @Test
    void startTimeIsSetOnExecution() throws Exception {
        AsyncJob job = jdata -> { /* do nothing */ };
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED);

        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        assertThat(status.getStartTime()).isNull();
        Date start = new Date();

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        Date end = new Date();

        assertThat(status.getStartTime()).isNotNull();
        assertThat(status.getStartTime()).isAfterOrEqualTo(start);
        assertThat(status.getStartTime()).isBeforeOrEqualTo(end);
    }

    @Test
    void endTimeIsSetOnExecution() throws Exception {
        AsyncJob job = jdata -> { /* do nothing */ };
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED);

        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        assertThat(status.getEndTime()).isNull();
        Date start = new Date();

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        Date end = new Date();

        assertThat(status.getEndTime()).isNotNull();
        assertThat(status.getEndTime()).isAfterOrEqualTo(start);
        assertThat(status.getEndTime()).isBeforeOrEqualTo(end);
    }

    @Test
    void endTimeIsSetOnExecutionFailure() {
        AsyncJob job = jdata -> { throw new JobExecutionException("kaboom"); };
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED);

        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        assertThat(status.getEndTime()).isNull();
        Date start = new Date();

        try {
            JobManager manager = this.createJobManager();
            manager.initialize();
            manager.start();

            manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

            fail("Expected exception was not thrown by JobManager.executeJob");
        }
        catch (JobException e) {
            // This is expected
            assertThat(e.getMessage()).isEqualTo("kaboom");
        }

        Date end = new Date();

        assertThat(status.getEndTime()).isNotNull();
        assertThat(status.getEndTime()).isAfterOrEqualTo(start);
        assertThat(status.getEndTime()).isBeforeOrEqualTo(end);
    }

    @Test
    void attemptCountIsIncrementedOnExecution() throws Exception {
        AsyncJob job = jdata -> { /* do nothing */ };
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED);

        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        assertThat(status.getAttempts()).isZero();

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

        assertThat(status.getAttempts()).isOne();
    }

    @Test
    void attemptCountRemainsIncrementedOnExecutionFailure() {
        AsyncJob job = jdata -> { throw new JobExecutionException("kaboom"); };
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED);

        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        assertThat(status.getAttempts()).isZero();

        try {
            JobManager manager = this.createJobManager();
            manager.initialize();
            manager.start();

            manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

            fail("Expected exception was not thrown by JobManager.executeJob");
        }
        catch (JobException e) {
            // This is expected
            assertThat(e.getMessage()).isEqualTo("kaboom");
        }

        assertThat(status.getAttempts()).isOne();
    }

    @Test
    void failingWithRetryGeneratesNewJobMessage() throws Exception  {
        AsyncJob job = jdata -> { throw new JobExecutionException("kaboom"); };
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED)
            .setMaxAttempts(3);

        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        ArgumentCaptor<JobMessage> captor = ArgumentCaptor.forClass(JobMessage.class);

        try {
            JobManager manager = this.createJobManager();
            manager.initialize();
            manager.start();

            manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

            fail("Expected exception was not thrown by JobManager.executeJob");
        }
        catch (JobException e) {
            // This is expected
            assertThat(e.getMessage()).isEqualTo("kaboom");
        }

        JobManager manager = this.createJobManager();

        // Verify input is passed through, unmodified
        verify(this.dispatcher, times(1)).postJobMessage(captor.capture());
        JobMessage message = captor.getValue();

        assertThat(message).isNotNull();
        assertThat(message.getJobId()).isEqualTo(JOB_ID);
        assertThat(message.getJobKey()).isEqualTo(TestJob.JOB_KEY);

        assertThat(status.getState()).isEqualTo(JobState.QUEUED);
    }

    @Test
    void failingWithRetryDoesNotRetryWhenAttemptsExhaused() throws Exception  {
        AsyncJob job = jdata -> { throw new JobExecutionException("kaboom"); };
        AsyncJobStatus status = this.createJobStatus(JOB_ID)
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED)
            .incrementAttempts()
            .setMaxAttempts(2);

        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        verify(this.dispatcher, never()).postJobMessage(Mockito.any(JobMessage.class));

        try {
            JobManager manager = this.createJobManager();
            manager.initialize();
            manager.start();

            manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

            fail("Expected exception was not thrown by JobManager.executeJob");
        }
        catch (JobException e) {
            // This is expected
            assertThat(e.getMessage()).isEqualTo("kaboom");
        }

        verify(this.dispatcher, never()).postJobMessage(Mockito.any(JobMessage.class));
        assertThat(status.getState()).isEqualTo(JobState.FAILED);
    }

    @Test
    void failingWithRetryDoesNotRetryOnTerminalFailure() throws Exception {
        AsyncJob job = jdata -> { throw new JobExecutionException("kaboom", true); };
        AsyncJobStatus status = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED)
            .setMaxAttempts(3));

        // TODO: Stop doing this when we stop relying on Hibernate to generate the ID for us
        doReturn(JOB_ID).when(status).getId();

        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        verify(this.dispatcher, never()).postJobMessage(Mockito.any(JobMessage.class));

        try {
            JobManager manager = this.createJobManager();
            manager.initialize();
            manager.start();

            manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY));

            fail("Expected exception was not thrown by JobManager.executeJob");
        }
        catch (JobException e) {
            // This is expected
            assertThat(e.getMessage()).isEqualTo("kaboom");
        }

        verify(this.dispatcher, never()).postJobMessage(Mockito.any(JobMessage.class));
        assertThat(status.getState()).isEqualTo(JobState.FAILED);
    }

    @Test
    void failedStateUpdateResultsInStateManagementExceptionDuringRetryExecution() {
        AsyncJobStatus status = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED)
            .setMaxAttempts(3));

        AsyncJob job = jdata -> {
            doThrow(new RuntimeException()).when(jobCurator).merge(status);
            throw new JobExecutionException("kaboom");
        };

        // TODO: Stop doing this when we stop relying on Hibernate to generate the ID for us
        doReturn(JOB_ID).when(status).getId();
        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        assertThatExceptionOfType(JobStateManagementException.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));
    }

    @Test
    void tryingToExecuteJobInRunningStateThrowsIllegalStateException() {
        AsyncJobStatus status = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.RUNNING)
            .setMaxAttempts(3))
            .setExecutor("random.hostname.com");  // this job was running on another node previously

        // TODO: Stop doing this when we stop relying on Hibernate to generate the ID for us
        doReturn(JOB_ID).when(status).getId();
        this.injectMockedJobStatus(status);

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));
    }

    @Test
    void tryingToExecuteJobInRunningStateOnTheSameExecutorShouldContinueExecutingTheJob() {
        AsyncJobStatus status = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.RUNNING)
            .setMaxAttempts(3))
            .setExecutor(Util.getHostname()); // this job was running on the current node previously

        AsyncJob job = jdata -> { /* do nothing */ };

        // TODO: Stop doing this when we stop relying on Hibernate to generate the ID for us
        doReturn(JOB_ID).when(status).getId();
        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        assertDoesNotThrow(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));
    }

    @Test
    void failedMessageDispatchResultsInMessageDispatchExceptionDuringRetryExecution()
        throws Exception {

        AsyncJobStatus status = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED)
            .setMaxAttempts(3));

        AsyncJob job = jdata -> {
            throw new JobExecutionException("kaboom");
        };

        // TODO: Stop doing this when we stop relying on Hibernate to generate the ID for us
        doReturn(JOB_ID).when(status).getId();
        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobMessageDispatcher dispatcher = mock(JobMessageDispatcher.class);
        doThrow(new JobMessageDispatchException()).when(dispatcher).postJobMessage(any());

        JobManager manager = this.createJobManager(dispatcher, this.config);
        manager.initialize();
        manager.start();

        assertThatExceptionOfType(JobMessageDispatchException.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));
    }

    @Test
    void jobExecutionFailsWithNoJobKey() {
        AsyncJobStatus status = spy(new AsyncJobStatus()
            .setState(JobState.QUEUED)
            .setMaxAttempts(3));

        AsyncJob job = jdata -> { /* do nothing */ };

        doReturn(JOB_ID).when(status).getId();
        doReturn(job).when(this.injector).getInstance(TestJob.class);
        this.injectMockedJobStatus(status);

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        assertThatExceptionOfType(JobInitializationException.class).isThrownBy(() -> manager.executeJob(new JobMessage(JOB_ID, TestJob.JOB_KEY)));
    }

    @Test
    void jobScheduling() {
        String schedule = "%d * * * * ?";
        int jobs = 3;

        for (int i = 0; i < jobs; ++i) {
            String cfgName = ConfigProperties.jobConfig(TestJob.JOB_KEY + '-' + i,
                ConfigProperties.ASYNC_JOBS_JOB_SCHEDULE);

            this.config.setProperty(cfgName, String.format(schedule, i));
        }

        JobManager manager = this.createJobManager();
        manager.initialize();

        for (int i = 0; i < jobs; ++i) {
            this.verifyScheduledJob(TestJob.JOB_KEY + '-' + i, String.format(schedule, i));
        }
    }

    @Test
    void jobSchedulingDoesNotScheduleManualJobs() {
        this.config.setProperty(
            ConfigProperties.jobConfig(TestJob.JOB_KEY, ConfigProperties.ASYNC_JOBS_JOB_SCHEDULE),
            ConfigProperties.ASYNC_JOBS_MANUAL_SCHEDULE);

        JobManager manager = this.createJobManager();
        manager.initialize();

        // Verify the job is not scheduled
        this.verifyNotScheduled(TestJob.JOB_KEY);
    }

    @Test
    void verifyModeChangeSuspendsSchedulerOnSuspendMode() throws Exception {
        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        manager.handleModeChange(this.modeManager, Mode.NORMAL, Mode.SUSPEND);

        verify(this.scheduler, times(1)).standby();
        verify(this.receiver, times(1)).suspend();
    }

    @Test
    void verifyModeChangeResumesSchedulerOnNormalMode() throws Exception {
        JobManager manager = this.createJobManager();
        manager.initialize();

        reset(this.scheduler);
        reset(this.receiver);

        manager.handleModeChange(this.modeManager, Mode.SUSPEND, Mode.NORMAL);

        verify(this.scheduler, times(1)).start();
        verify(this.receiver, times(1)).start();
    }

    @Test
    void managerCanBeInitializedAfterCreation() {
        JobManager manager = this.createJobManager();
        manager.initialize();
    }

    @Test
    void managerCanBeShutdownAfterCreation() {
        JobManager manager = this.createJobManager();
        manager.shutdown();
    }

    @Test
    void managerCannotBeSuspendedBeforeInit() {
        JobManager manager = this.createJobManager();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(manager::suspend);
    }

    @Test
    void managerCannotBeResumedBeforeInit() {
        JobManager manager = this.createJobManager();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(manager::resume);
    }

    @Test
    void managerCannotBeInitializedTwice() {
        JobManager manager = this.createJobManager();

        manager.initialize();
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(manager::initialize);
    }

    @Test
    void managerCannotBeInitializedAfterShutdown() {
        JobManager manager = this.createJobManager();
        manager.shutdown();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(manager::initialize);
    }

    @Test
    void managerCannotBeSuspendedAfterShutdown() {
        JobManager manager = this.createJobManager();
        manager.shutdown();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(manager::suspend);
    }

    @Test
    void managerCannotBeResumedAfterShutdown() {
        JobManager manager = this.createJobManager();
        manager.shutdown();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(manager::resume);
    }

    @Test
    void managerStartsInSuspendModeWhenCandlepinIsSuspended() {
        JobManager manager = this.createJobManager();

        doReturn(Mode.SUSPEND).when(this.modeManager).getCurrentMode();

        manager.initialize();
        manager.start();

        ManagerState state = manager.getManagerState();
        assertThat(state).isEqualTo(ManagerState.SUSPENDED);
    }

    @Test
    void initializationAttemptsToRecoverAbandonedJobs() {
        AsyncJobStatus ejob1 = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.RUNNING));

        AsyncJobStatus ejob2 = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.RUNNING));

        AsyncJobStatusQueryArguments input = new AsyncJobStatusQueryArguments()
            .setJobStates(Collections.singleton(JobState.RUNNING))
            .setExecutors(Collections.singleton(Util.getHostname()));

        doReturn(Arrays.asList(ejob1, ejob2)).when(this.jobCurator)
            .findJobs(eq(input));

        JobManager manager = this.createJobManager();
        manager.initialize();

        verify(this.jobCurator, times(1)).findJobs(eq(input));

        assertThat(ejob1.getState()).isEqualTo(JobState.QUEUED);
        assertThat(ejob2.getState()).isEqualTo(JobState.QUEUED);
    }

    @Test
    void jobIsQueuedIfConstraintsPass() throws Exception {
        Map<String, Object> ejobData1 = new HashMap<>();
        ejobData1.put("arg1", "val1");

        Map<String, Object> ejobData2 = new HashMap<>();
        ejobData2.put("arg1", "val2");

        AsyncJobStatus ejob1 = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED)
            .setJobArguments(this.buildJobArguments(ejobData1)));

        AsyncJobStatus ejob2 = spy(new AsyncJobStatus()
            .setJobKey(TestJob.JOB_KEY)
            .setState(JobState.QUEUED)
            .setJobArguments(this.buildJobArguments(ejobData2)));

        JobConfig builder = JobConfig.forJob(TestJob.JOB_KEY)
            .addConstraint(JobConstraints.uniqueByArguments("arg1"))
            .setJobArgument("arg1", "val3");

        doReturn(Arrays.asList(ejob1, ejob2)).when(this.jobCurator).getNonTerminalJobs();

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        AsyncJobStatus result = manager.queueJob(builder);

        assertThat(result).isNotNull();
        assertThat(result.getState()).isEqualTo(JobState.QUEUED);
    }

    @Test
    void jobDoesNotQueueIfConstraintFails() throws Exception {
        JobConfig builder = JobConfig.forJob(TestJob.JOB_KEY)
            .addConstraint((curator, job) -> Arrays.asList("job-1", "job-2", "job-3"));

        JobManager manager = this.createJobManager();
        manager.initialize();
        manager.start();

        AsyncJobStatus result = manager.queueJob(builder);

        assertThat(result).isNotNull();
        assertThat(result.getState()).isEqualTo(JobState.ABORTED);

        // The job result should contain details about the jobs that blocked it
        assertThat(result.getJobResult()).isNotNull();
        assertThat(result.getJobResult()).contains("Job blocked by the following existing jobs:");
    }

    @Test
    void jobStatusFound() {
        String jobId = "jobId";

        Owner owner = new Owner()
            .setId("test_owner")
            .setKey("ownerKey")
            .setDisplayName("owner");

        JobManager manager = this.createJobManager();

        doReturn(new SystemPrincipal()).when(this.principalProvider).get();
        this.injectMockedJobStatus(this.createJobStatus(jobId, owner));

        AsyncJobStatus result = manager.findJob(jobId);

        assertThat(result).isNotNull();
        assertThat(jobId).isEqualTo(result.getId());
    }

    @Test
    void jobStatusFoundWithPermissions() {
        String jobId = "jobId";

        Owner owner = new Owner()
            .setId("test_owner")
            .setKey("ownerKey")
            .setDisplayName("owner");

        List<Permission> permissions = List.of(new OwnerPermission(owner, Access.READ_ONLY));
        JobManager manager = this.createJobManager();

        doReturn(new UserPrincipal("user", permissions, false)).when(this.principalProvider).get();
        this.injectMockedJobStatus(this.createJobStatus(jobId, owner));

        AsyncJobStatus result = manager.findJob(jobId);

        assertThat(result).isNotNull();
        assertThat(jobId).isEqualTo(result.getId());
    }

    @Test
    void jobStatusNotFound() {
        String jobId = "jobId";
        JobManager manager = this.createJobManager();

        assertThat(manager.findJob(jobId)).isNull();
    }

    @Test
    void findJobs() {
        AsyncJobStatus status1 = this.createJobStatus("test_job-1");
        AsyncJobStatus status2 = this.createJobStatus("test_job-2");
        AsyncJobStatus status3 = this.createJobStatus("test_job-3");
        List<AsyncJobStatus> expected = Arrays.asList(status1, status2, status3);

        Set<String> jobKeys = Util.asSet("job_key-1", "job_key-2", "job_key-3");
        Set<JobState> jobStates = Util.asSet(JobState.QUEUED, JobState.RUNNING, JobState.FINISHED);
        Set<String> ownerIds = Util.asSet("owner-1", "owner-2", "owner-3");
        Date start = Util.yesterday();
        Date end = Util.tomorrow();

        AsyncJobStatusQueryArguments input = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys)
            .setJobStates(jobStates)
            .setOwnerIds(ownerIds)
            .setStartDate(start)
            .setEndDate(end);

        ArgumentCaptor<AsyncJobStatusQueryArguments> captor =
            ArgumentCaptor.forClass(AsyncJobStatusQueryArguments.class);

        doReturn(expected).when(this.jobCurator).findJobs(eq(input));

        JobManager manager = this.createJobManager();
        List<AsyncJobStatus> output = manager.findJobs(input);

        // Verify output is passed through properly
        assertThat(output).isNotNull();
        assertThat(output).isEqualTo(expected);

        // Verify input is passed through, unmodified
        verify(this.jobCurator, times(1)).findJobs(captor.capture());

        AsyncJobStatusQueryArguments captured = captor.getValue();

        assertThat(captured).isNotNull();
        assertThat(captured).isEqualTo(input);
    }

    @Test
    void findJobsHandlesNull() {
        AsyncJobStatus status1 = this.createJobStatus("test_job-1");
        AsyncJobStatus status2 = this.createJobStatus("test_job-2");
        AsyncJobStatus status3 = this.createJobStatus("test_job-3");
        List<AsyncJobStatus> expected = Arrays.asList(status1, status2, status3);

        ArgumentCaptor<AsyncJobStatusQueryArguments> captor =
            ArgumentCaptor.forClass(AsyncJobStatusQueryArguments.class);

        doReturn(expected).when(this.jobCurator).findJobs(eq(null));

        JobManager manager = this.createJobManager();
        List<AsyncJobStatus> output = manager.findJobs(null);

        // Verify output is passed through properly
        assertThat(output).isNotNull();
        assertThat(output).isEqualTo(expected);

        // Verify input is passed through, unmodified
        verify(this.jobCurator, times(1)).findJobs(captor.capture());

        AsyncJobStatusQueryArguments captured = captor.getValue();
        assertThat(captured).isNull();
    }

    private AsyncJobStatusQueryArguments generateQueryArguments() {
        return new AsyncJobStatusQueryArguments()
            .setJobIds(Util.asSet("job_id-1", "job_id-2", "job_id-3"))
            .setJobKeys(Util.asSet("job_key-1", "job_key-2", "job_key-3"))
            .setJobStates(Util.asSet(JobState.CREATED, JobState.QUEUED, JobState.RUNNING, JobState.FINISHED))
            .setOwnerIds(Util.asSet("owner-1", "owner-2", "owner-3"))
            .setPrincipalNames(Util.asSet("principal-1", "principal-2", "principal-3"))
            .setOrigins(Util.asSet("origin-1", "origin-2", "origin-3"))
            .setExecutors(Util.asSet("executor-1", "executor-2", "executor-3"))
            .setStartDate(Util.yesterday())
            .setEndDate(Util.tomorrow());
    }

    @Test
    void cleanupJobs() {
        Set<JobState> jobStates = Arrays.stream(JobState.values())
            .filter(JobState::isTerminal)
            .collect(Collectors.toSet());

        AsyncJobStatusQueryArguments input = this.generateQueryArguments()
            .setJobStates(jobStates);

        int expected = new Random().nextInt();

        ArgumentCaptor<AsyncJobStatusQueryArguments> captor =
            ArgumentCaptor.forClass(AsyncJobStatusQueryArguments.class);

        doReturn(expected).when(this.jobCurator).deleteJobs(eq(input));

        JobManager manager = this.createJobManager();
        int output = manager.cleanupJobs(input);

        // Verify output is passed through properly
        assertThat(output).isEqualTo(expected);

        // Verify input is passed through, unmodified
        verify(this.jobCurator, times(1)).deleteJobs(captor.capture());

        AsyncJobStatusQueryArguments captured = captor.getValue();

        assertThat(captured).isNotNull();
        assertThat(captured).isEqualTo(input);
    }

    @Test
    void cleanupJobsLimitsJobStatesToTerminalStates() {
        Set<JobState> jobStates = Util.asSet(JobState.values());

        AsyncJobStatusQueryArguments input = this.generateQueryArguments()
            .setJobStates(jobStates);

        int expected = new Random().nextInt();

        ArgumentCaptor<AsyncJobStatusQueryArguments> captor =
            ArgumentCaptor.forClass(AsyncJobStatusQueryArguments.class);

        doReturn(expected).when(this.jobCurator).deleteJobs(eq(input));

        JobManager manager = this.createJobManager();
        int output = manager.cleanupJobs(input);

        verify(this.jobCurator, times(1)).deleteJobs(captor.capture());

        AsyncJobStatusQueryArguments captured = captor.getValue();

        assertThat(captured).isNotNull();
        Collection<JobState> actual = captured.getJobStates();

        assertThat(actual).isNotNull();
        assertThat(actual).isNotEmpty();
        assertThat(actual).size().isLessThan(jobStates.size());

        for (JobState state : actual) {
            assertThat(state).isNotNull();
            assertThat(state.isTerminal()).isTrue();
        }
    }

    @Test
    void cleanupJobsDoesNotDeleteWhenAllStatesAreFiltered() {
        Set<JobState> jobStates = Arrays.stream(JobState.values())
            .filter(state -> !state.isTerminal())
            .collect(Collectors.toSet());

        AsyncJobStatusQueryArguments input = new AsyncJobStatusQueryArguments()
            .setJobStates(jobStates);

        ArgumentCaptor<AsyncJobStatusQueryArguments> captor =
            ArgumentCaptor.forClass(AsyncJobStatusQueryArguments.class);

        doThrow(new RuntimeException("this should not happen"))
            .when(this.jobCurator)
            .deleteJobs(any(AsyncJobStatusQueryArguments.class));

        JobManager manager = this.createJobManager();
        int output = manager.cleanupJobs(input);

        verify(this.jobCurator, never()).deleteJobs(any(AsyncJobStatusQueryArguments.class));
        assertThat(output).isZero();
    }

    @Test
    void cleanupJobsDefaultsToTerminalStates() {
        ArgumentCaptor<AsyncJobStatusQueryArguments> captor =
            ArgumentCaptor.forClass(AsyncJobStatusQueryArguments.class);

        JobManager manager = this.createJobManager();
        int output = manager.cleanupJobs(null);

        verify(this.jobCurator, times(1)).deleteJobs(captor.capture());

        AsyncJobStatusQueryArguments captured = captor.getValue();

        assertThat(captured).isNotNull();
        Collection<JobState> actual = captured.getJobStates();
        Set<JobState> expected = Arrays.stream(JobState.values())
            .filter(state -> state != null && state.isTerminal())
            .collect(Collectors.toSet());

        assertThat(expected).isNotEmpty();

        assertThat(actual).isNotNull();
        assertThat(actual).hasSize(expected.size());

        for (JobState state : expected) {
            assertThat(actual).contains(state);
        }
    }

    @Test
    void abortNonTerminalJobs() {
        Set<JobState> states = Arrays.stream(JobState.values())
            .filter(state -> !state.isTerminal())
            .collect(Collectors.toSet());

        AsyncJobStatusQueryArguments input = this.generateQueryArguments()
            .setJobStates(states);

        int expected = new Random().nextInt();

        ArgumentCaptor<AsyncJobStatusQueryArguments> captor =
            ArgumentCaptor.forClass(AsyncJobStatusQueryArguments.class);

        doReturn(expected).when(this.jobCurator).updateJobState(eq(input), eq(JobState.ABORTED));

        JobManager manager = this.createJobManager();
        int output = manager.abortNonTerminalJobs(input);

        // Verify output is passed through properly
        assertThat(output).isEqualTo(expected);

        // Verify input is passed through, unmodified
        verify(this.jobCurator, times(1)).updateJobState(captor.capture(), eq(JobState.ABORTED));

        AsyncJobStatusQueryArguments captured = captor.getValue();

        assertThat(captured).isNotNull();
        assertThat(captured).isEqualTo(input);
    }

    @Test
    void abortNonTerminalJobsLimitsJobStatesToNonTerminalStates() {
        Set<JobState> jobStates = Util.asSet(JobState.values());

        AsyncJobStatusQueryArguments input = this.generateQueryArguments()
            .setJobStates(jobStates);

        int expected = new Random().nextInt();

        ArgumentCaptor<AsyncJobStatusQueryArguments> captor =
            ArgumentCaptor.forClass(AsyncJobStatusQueryArguments.class);

        doReturn(expected).when(this.jobCurator).updateJobState(eq(input), eq(JobState.ABORTED));

        JobManager manager = this.createJobManager();
        int output = manager.abortNonTerminalJobs(input);

        assertThat(output).isEqualTo(expected);

        verify(this.jobCurator, times(1)).updateJobState(captor.capture(), eq(JobState.ABORTED));

        AsyncJobStatusQueryArguments captured = captor.getValue();

        assertThat(captured).isNotNull();
        Collection<JobState> actual = captured.getJobStates();

        assertThat(actual).isNotNull();
        assertThat(actual).isNotEmpty();
        assertThat(actual).size().isLessThan(jobStates.size());

        for (JobState state : actual) {
            assertThat(state).isNotNull();
            assertThat(state.isTerminal()).isFalse();
        }
    }

    @Test
    void abortNonTerminalJobsDefaultsToNoneTerminalStates() {
        ArgumentCaptor<AsyncJobStatusQueryArguments> captor =
            ArgumentCaptor.forClass(AsyncJobStatusQueryArguments.class);

        JobManager manager = this.createJobManager();
        int output = manager.abortNonTerminalJobs(null);

        verify(this.jobCurator, times(1)).updateJobState(captor.capture(), eq(JobState.ABORTED));

        AsyncJobStatusQueryArguments captured = captor.getValue();

        assertThat(captured).isNotNull();
        Collection<JobState> actual = captured.getJobStates();
        Set<JobState> expected = Arrays.stream(JobState.values())
            .filter(state -> !state.isTerminal())
            .collect(Collectors.toSet());

        assertThat(expected).isNotEmpty();

        assertThat(actual).isNotNull();
        assertThat(actual).hasSize(expected.size());

        for (JobState state : expected) {
            assertThat(actual).contains(state);
        }
    }

    @Test
    void cancelJob() {
        String jobId = "job_id";
        AsyncJobStatus expected = this.createJobStatus(jobId, null, JobState.QUEUED);
        this.injectMockedJobStatus(expected);

        JobManager manager = this.createJobManager();
        AsyncJobStatus output = manager.cancelJob(expected.getId());

        assertThat(output).isNotNull();
        assertThat(output.getId()).isEqualTo(expected.getId());
        assertThat(output.getState()).isEqualTo(JobState.CANCELED);
    }

    @Test
    void cancelJobDisablesRetryForRunningJobs() {
        String jobId = "job_id";
        AsyncJobStatus expected = this.createJobStatus(jobId, null, JobState.RUNNING)
            .setMaxAttempts(5);

        this.injectMockedJobStatus(expected);

        JobManager manager = this.createJobManager();
        AsyncJobStatus output = manager.cancelJob(expected.getId());

        assertThat(output).isNotNull();
        assertThat(output.getId()).isEqualTo(expected.getId());
        assertThat(output.getState()).isEqualTo(JobState.RUNNING);
        assertThat(output.getMaxAttempts()).isOne();
    }

    public static Stream<Arguments> terminalJobStatesProvider() {
        return Arrays.stream(JobState.values())
            .filter(state -> state != null && state.isTerminal())
            .map(state -> Arguments.of(state));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("terminalJobStatesProvider")
    void cancelJobWontCancelTerminalJobs(JobState state) {
        assertThat(state).isNotNull();
        assertThat(state.isTerminal()).isTrue();

        String jobId = "job_id";
        AsyncJobStatus expected = this.createJobStatus(jobId, null, state);
        this.injectMockedJobStatus(expected);

        JobManager manager = this.createJobManager();
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> manager.cancelJob(expected.getId()));
    }

    @Test
    void schedulerCanBeDisabled() {
        this.config.setProperty(ConfigProperties.ASYNC_JOBS_SCHEDULER_ENABLED, "false");

        JobManager manager = this.createJobManager();

        // This should return false
        assertThat(manager.isSchedulerEnabled()).isFalse();

        manager.initialize();
        manager.start();

        // Ensure the scheduler wasn't actually invoked
        verifyNoInteractions(this.schedulerFactory);
        verifyNoInteractions(this.scheduler);
    }

    @Test
    void schedulerDefaultsEnabled() throws Exception {
        JobManager manager = this.createJobManager();

        assertThat(manager.isSchedulerEnabled()).isTrue();

        manager.initialize();
        manager.start();

        // If mockito ever gets a way to verify the inverse of "zero interactions", do that here
        // instead of specifically looking for the start op.
        verify(this.scheduler, atLeastOnce()).start();
    }

    @Test
    void schedulerReceivesConfig() throws Exception {
        StdSchedulerFactory schedulerFactory = mock(StdSchedulerFactory.class);
        this.schedulerFactory = schedulerFactory;

        doReturn(this.scheduler).when(this.schedulerFactory).getScheduler();

        this.config.setProperty("org.quartz.testcfg1", "val1");
        this.config.setProperty("org.quartz.testcfg2", "val2");

        Properties expected = this.config.toProperties();

        JobManager manager = this.createJobManager();

        assertThat(manager.isSchedulerEnabled()).isTrue();

        manager.initialize();

        verify(schedulerFactory, times(1)).initialize(eq(expected));
    }

    @Test
    void schedulerRemovesDeadJobsOnStartup() throws Exception {
        StdSchedulerFactory schedulerFactory = mock(StdSchedulerFactory.class);
        this.schedulerFactory = schedulerFactory;

        doReturn(this.scheduler).when(this.schedulerFactory).getScheduler();

        JobKey jobkey1 = new JobKey("job-1", "test_job_group");
        JobKey jobkey2 = new JobKey("job-2", "test_job_group");
        JobKey jobkey3 = new JobKey("job-3", "test_job_group");
        JobKey jobkey4 = new JobKey("job-4", "test_job_group");

        doReturn(Util.asSet(jobkey1, jobkey2, jobkey3, jobkey4)).when(this.scheduler)
            .getJobKeys(any(GroupMatcher.class));

        doThrow(new JobPersistenceException("kaboom")).when(this.scheduler).getJobDetail(eq(jobkey2));
        doThrow(new JobPersistenceException("kaboom")).when(this.scheduler).getJobDetail(eq(jobkey4));

        Trigger dummyTrigger = TriggerBuilder.newTrigger()
            .withIdentity("fun-job", "cp_async_config")
            .withSchedule(CronScheduleBuilder.cronSchedule("0 * * ? * *"))
            .build();
        doReturn(List.of(dummyTrigger)).when(this.scheduler).getTriggersOfJob(jobkey2);
        doReturn(new ArrayList<>()).when(this.scheduler).getTriggersOfJob(jobkey4);

        JobManager manager = this.createJobManager();
        manager.initialize();

        verify(this.scheduler, times(1)).getJobDetail(jobkey1);
        verify(this.scheduler, times(1)).getJobDetail(jobkey2);
        verify(this.scheduler, times(1)).getJobDetail(jobkey3);
        verify(this.scheduler, times(1)).getJobDetail(jobkey4);
        verify(this.scheduler, times(1)).getTriggersOfJob(jobkey2);
        verify(this.scheduler, times(1))
            .unscheduleJobs(List.of(dummyTrigger.getKey()));
        verify(this.scheduler, times(1)).deleteJob(jobkey4);
    }


}
