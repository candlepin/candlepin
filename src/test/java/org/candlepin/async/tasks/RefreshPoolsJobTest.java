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
package org.candlepin.async.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.anyBoolean;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.candlepin.async.JobArguments;
import org.candlepin.async.JobConfig;
import org.candlepin.async.JobConfigValidationException;
import org.candlepin.async.JobExecutionContext;
import org.candlepin.async.JobExecutionException;
import org.candlepin.controller.Refresher;
import org.candlepin.controller.RefresherFactory;
import org.candlepin.model.AsyncJobStatus;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.service.SubscriptionServiceAdapter;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;


@ExtendWith(MockitoExtension.class)
class RefreshPoolsJobTest {

    @Mock protected OwnerCurator ownerCurator;
    @Mock protected RefresherFactory refresherFactory;
    @Mock protected SubscriptionServiceAdapter subAdapter;
    @Mock protected Refresher refresher;

    private RefreshPoolsJob buildRefreshPoolsJob() {
        return new RefreshPoolsJob(this.ownerCurator, this.refresherFactory, this.subAdapter);
    }

    private Owner createTestOwner(String key, String logLevel) {
        Owner owner = TestUtil.createOwner();

        owner.setId(TestUtil.randomString());
        owner.setKey(key);
        owner.setLogLevel(logLevel);

        return owner;
    }

    @Test
    void jobConfigSetOwner() {
        Owner owner = this.createTestOwner("owner_key", "log_level");

        JobConfig config = RefreshPoolsJob.createJobConfig()
            .setOwner(owner);

        assertThat(config.getContextOwner()).isEqualTo(owner);
    }

    @Test
    void jobConfigSetLazyRegeneration() {
        JobConfig config = RefreshPoolsJob.createJobConfig()
            .setLazyRegeneration(true);

        JobArguments args = config.getJobArguments();

        assertThat(args.containsKey(RefreshPoolsJob.LAZY_REGEN)).isTrue();
        assertThat(args.getAsBoolean(RefreshPoolsJob.LAZY_REGEN)).isTrue();
    }

    @Test
    void validate() throws Exception {
        Owner owner = this.createTestOwner("owner_key", "log_level");

        JobConfig config = RefreshPoolsJob.createJobConfig()
            .setOwner(owner)
            .setLazyRegeneration(false);

        config.validate();
    }

    @Test
    void validateNoOwner() {
        JobConfig config = RefreshPoolsJob.createJobConfig()
            .setLazyRegeneration(true);

        assertThatExceptionOfType(JobConfigValidationException.class).isThrownBy(config::validate);
    }

    @Test
    void validateNoLazyRegeneration() {
        Owner owner = this.createTestOwner("owner_key", "log_level");

        JobConfig config = RefreshPoolsJob.createJobConfig()
            .setOwner(owner);

        assertThatExceptionOfType(JobConfigValidationException.class).isThrownBy(config::validate);
    }

    @Test
    void ensureJobSuccess() throws Exception {
        Owner owner = createTestOwner("my-test-owner", "test-log-level");
        owner.setDisplayName("my-test-owner-displayname");
        JobConfig jobConfig = RefreshPoolsJob.createJobConfig()
            .setOwner(owner)
            .setLazyRegeneration(true);

        RefreshPoolsJob job = this.buildRefreshPoolsJob();

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        doReturn(jobConfig.getJobArguments()).when(status).getJobArguments();

        doReturn(owner).when(ownerCurator).getByKey("my-test-owner");
        doReturn(refresher).when(refresherFactory).getRefresher(subAdapter);
        doReturn(refresher).when(refresher).add(owner);
        doReturn(refresher).when(refresher).setLazyCertificateRegeneration(anyBoolean());

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        job.execute(context);

        verify(context, times(1)).setJobResult(captor.capture());
        Object result = captor.getValue();

        assertThat(result).isEqualTo("Pools refreshed for owner: my-test-owner-displayname");
    }

    @Test
    void ensureJobFailure() {
        Owner owner = createTestOwner("my-test-owner", "test-log-level");

        JobConfig jobConfig = RefreshPoolsJob.createJobConfig()
            .setOwner(owner)
            .setLazyRegeneration(false);

        RefreshPoolsJob job = this.buildRefreshPoolsJob();

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        doReturn(jobConfig.getJobArguments()).when(status).getJobArguments();

        doReturn(owner).when(ownerCurator).getByKey("my-test-owner");
        doReturn(refresher).when(refresherFactory).getRefresher(subAdapter);
        doReturn(refresher).when(refresher).add(owner);
        doReturn(refresher).when(refresher).setLazyCertificateRegeneration(anyBoolean());
        doThrow(new RuntimeException("something went wrong with refresh")).when(refresher).run();

        Exception e = assertThatExceptionOfType(JobExecutionException.class).isThrownBy(() -> job.execute(context)).actual();
        assertThat(e.getMessage()).isEqualTo("something went wrong with refresh");
    }

    @Test
    void ensureJobExceptionThrownIfOwnerNotFound() {
        Owner owner = createTestOwner("my-test-owner", "test-log-level");

        JobConfig jobConfig = RefreshPoolsJob.createJobConfig()
            .setOwner(owner)
            .setLazyRegeneration(false);

        RefreshPoolsJob job = this.buildRefreshPoolsJob();

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        doReturn(jobConfig.getJobArguments()).when(status).getJobArguments();

        doReturn(null).when(ownerCurator).getByKey("my-test-owner");

        Exception e = assertThatExceptionOfType(JobExecutionException.class).isThrownBy(() -> job.execute(context)).actual();
        assertThat(e.getMessage()).isEqualTo("Nothing to do; owner no longer exists: " + owner.getKey());
    }
}
