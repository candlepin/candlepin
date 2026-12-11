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
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.candlepin.async.JobArguments;
import org.candlepin.async.JobConfig;
import org.candlepin.async.JobExecutionContext;
import org.candlepin.async.JobExecutionException;
import org.candlepin.model.AsyncJobStatus;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.service.CloudRegistrationAdapter;
import org.candlepin.service.exception.cloudregistration.CloudAccountOrgMismatchException;
import org.candlepin.service.exception.cloudregistration.CouldNotAcquireCloudAccountLockException;
import org.candlepin.service.exception.cloudregistration.CouldNotEntitleOrganizationException;
import org.candlepin.service.model.CloudAccountData;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CloudAccountOrgSetupJobTest {

    @Mock
    protected CloudRegistrationAdapter cloudReg;

    @Mock
    protected OwnerCurator ownerCurator;

    @Test
    void jobConfigSetCloudAccountId() {
        String accountId = TestUtil.randomString();
        JobConfig config = CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(accountId);

        JobArguments args = config.getJobArguments();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(""));
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(null));

        assertThat(args.containsKey(CloudAccountOrgSetupJob.CLOUD_ACCOUNT_ID)).isTrue();
        assertThat(args.getAsString(CloudAccountOrgSetupJob.CLOUD_ACCOUNT_ID)).isEqualTo(accountId);
    }

    @Test
    void jobConfigSetCloudOfferingId() {
        String offeringId = TestUtil.randomString();
        JobConfig config = CloudAccountOrgSetupJob.createJobConfig()
            .setCloudOfferingId(offeringId);

        JobArguments args = config.getJobArguments();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> CloudAccountOrgSetupJob.createJobConfig()
            .setCloudOfferingId(""));
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> CloudAccountOrgSetupJob.createJobConfig()
            .setCloudOfferingId(null));

        assertThat(args.containsKey(CloudAccountOrgSetupJob.OFFERING_ID)).isTrue();
        assertThat(args.getAsString(CloudAccountOrgSetupJob.OFFERING_ID)).isEqualTo(offeringId);
    }

    @Test
    void jobConfigSetCloudProvider() {
        String expectedCloudProvider = "azure";
        JobConfig config = CloudAccountOrgSetupJob.createJobConfig()
            .setCloudProvider(expectedCloudProvider);

        JobArguments args = config.getJobArguments();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> CloudAccountOrgSetupJob.createJobConfig()
            .setCloudProvider(null));

        assertThat(args.containsKey(CloudAccountOrgSetupJob.CLOUD_PROVIDER)).isTrue();
        assertThat(args.getAsString(CloudAccountOrgSetupJob.CLOUD_PROVIDER)).isEqualTo(expectedCloudProvider);
    }

    @Test
    void ensureJobSuccessWithNewAnonymousOrganization()
        throws Exception {
        when(cloudReg.setupCloudAccountOrg(anyString(), anyString(), any()))
            .thenReturn(new CloudAccountData("owner_key", true));

        Owner createdOwner = new Owner()
            .setKey("owner_key")
            .setDisplayName("owner_key")
            .setAnonymous(true)
            .setClaimed(false);
        when(ownerCurator.create(any())).thenReturn(createdOwner);

        CloudAccountOrgSetupJob regJob = new CloudAccountOrgSetupJob(cloudReg, ownerCurator);

        String offering = TestUtil.randomString("offering");
        CloudAccountOrgSetupJob.CloudAccountOrgSetupJobConfig jobConfig =
            CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(TestUtil.randomString())
            .setCloudOfferingId(offering)
            .setCloudProvider(TestUtil.randomString());

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        when(status.getJobArguments()).thenReturn(jobConfig.getJobArguments());

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        regJob.execute(context);

        verify(context).setJobResult(captor.capture());
        Object result = captor.getValue();

        assertThat(result).isEqualTo(String.format("Entitled offering %s to owner owner_key (anonymous: true).", offering));
    }

    @Test
    void ensureJobSuccessWithNewNonAnonymousOrganization()
        throws Exception {
        when(cloudReg.setupCloudAccountOrg(anyString(), anyString(), any()))
            .thenReturn(new CloudAccountData("owner_key", false));

        Owner createdOwner = new Owner()
            .setKey("owner_key")
            .setDisplayName("owner_key")
            .setAnonymous(false)
            .setClaimed(false);
        when(ownerCurator.create(any())).thenReturn(createdOwner);

        CloudAccountOrgSetupJob regJob = new CloudAccountOrgSetupJob(cloudReg, ownerCurator);

        String offering = TestUtil.randomString("offering");
        CloudAccountOrgSetupJob.CloudAccountOrgSetupJobConfig jobConfig =
            CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(TestUtil.randomString())
            .setCloudOfferingId(offering)
            .setCloudProvider(TestUtil.randomString());

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        when(status.getJobArguments()).thenReturn(jobConfig.getJobArguments());

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        regJob.execute(context);

        verify(context).setJobResult(captor.capture());
        Object result = captor.getValue();

        assertThat(result).isEqualTo(String.format("Entitled offering %s to owner owner_key (anonymous: false).", offering));
    }

    @Test
    void ensureJobSuccessWithExistingAnonymousOrganization()
        throws Exception {
        when(cloudReg.setupCloudAccountOrg(anyString(), anyString(), any()))
            .thenReturn(new CloudAccountData("owner_key1", true));

        Owner existingOwner = new Owner()
            .setKey("owner_key1")
            .setDisplayName("owner_key1")
            .setAnonymous(false)
            .setClaimed(false);
        when(ownerCurator.getByKey(anyString())).thenReturn(existingOwner);

        Owner updatedOwner = new Owner()
            .setKey("owner_key1")
            .setDisplayName("owner_key1")
            .setAnonymous(true) // <-- updated to true
            .setClaimed(false);
        when(ownerCurator.merge(existingOwner)).thenReturn(updatedOwner);

        CloudAccountOrgSetupJob regJob = new CloudAccountOrgSetupJob(cloudReg, ownerCurator);

        String offering = TestUtil.randomString("offering");
        CloudAccountOrgSetupJob.CloudAccountOrgSetupJobConfig jobConfig =
            CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(TestUtil.randomString())
            .setCloudOfferingId(offering)
            .setCloudProvider(TestUtil.randomString());

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        when(status.getJobArguments()).thenReturn(jobConfig.getJobArguments());

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        regJob.execute(context);

        verify(context).setJobResult(captor.capture());
        Object result = captor.getValue();

        assertThat(result).isEqualTo(String.format("Entitled offering %s to owner owner_key1 (anonymous: true).", offering));
    }

    @Test
    void ensureJobSuccessWithExistingNonAnonymousOrganization()
        throws Exception {
        when(cloudReg.setupCloudAccountOrg(anyString(), anyString(), any()))
            .thenReturn(new CloudAccountData("owner_key1", false));

        Owner existingOwner = new Owner()
            .setKey("owner_key1")
            .setDisplayName("owner_key1")
            .setAnonymous(false)
            .setClaimed(false);
        when(ownerCurator.getByKey(anyString())).thenReturn(existingOwner);

        CloudAccountOrgSetupJob regJob = new CloudAccountOrgSetupJob(cloudReg, ownerCurator);

        String offering = TestUtil.randomString("offering");
        CloudAccountOrgSetupJob.CloudAccountOrgSetupJobConfig jobConfig =
            CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(TestUtil.randomString())
            .setCloudOfferingId(offering)
            .setCloudProvider(TestUtil.randomString());

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        when(status.getJobArguments()).thenReturn(jobConfig.getJobArguments());

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        regJob.execute(context);

        verify(context).setJobResult(captor.capture());
        Object result = captor.getValue();

        assertThat(result).isEqualTo(String.format("Entitled offering %s to owner owner_key1 (anonymous: false).", offering));
    }

    @Test
    void ensureJobExceptionThrownIfLockIsNotAcquired() throws Exception {
        when(cloudReg.setupCloudAccountOrg(anyString(), anyString(), any())).thenThrow(
            CouldNotAcquireCloudAccountLockException.class);

        CloudAccountOrgSetupJob regJob = new CloudAccountOrgSetupJob(cloudReg, ownerCurator);

        CloudAccountOrgSetupJob.CloudAccountOrgSetupJobConfig jobConfig =
            CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(TestUtil.randomString())
            .setCloudOfferingId(TestUtil.randomString())
            .setCloudProvider(TestUtil.randomString());

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        when(status.getJobArguments()).thenReturn(jobConfig.getJobArguments());

        assertThatExceptionOfType(JobExecutionException.class).isThrownBy(() -> regJob.execute(context));
    }

    @Test
    void ensureJobExceptionThrownIfCouldNotEntitleOrganization()
        throws Exception {
        when(cloudReg.setupCloudAccountOrg(anyString(), anyString(), any())).thenThrow(
            CouldNotEntitleOrganizationException.class);

        CloudAccountOrgSetupJob regJob = new CloudAccountOrgSetupJob(cloudReg, ownerCurator);

        CloudAccountOrgSetupJob.CloudAccountOrgSetupJobConfig jobConfig =
            CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(TestUtil.randomString())
            .setCloudOfferingId(TestUtil.randomString())
            .setCloudProvider(TestUtil.randomString());


        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        when(status.getJobArguments()).thenReturn(jobConfig.getJobArguments());

        assertThatExceptionOfType(JobExecutionException.class).isThrownBy(() -> regJob.execute(context));
    }

    @Test
    void shouldThrowJobExceptionWhenCloudAccountOrgMismatchHappens()
        throws Exception {
        when(cloudReg.setupCloudAccountOrg(anyString(), anyString(), any())).thenThrow(
            CloudAccountOrgMismatchException.class);

        CloudAccountOrgSetupJob regJob = new CloudAccountOrgSetupJob(cloudReg, ownerCurator);

        CloudAccountOrgSetupJob.CloudAccountOrgSetupJobConfig jobConfig =
            CloudAccountOrgSetupJob.createJobConfig()
            .setCloudAccountId(TestUtil.randomString())
            .setCloudOfferingId(TestUtil.randomString())
            .setCloudProvider(TestUtil.randomString());

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        when(status.getJobArguments()).thenReturn(jobConfig.getJobArguments());

        assertThatExceptionOfType(JobExecutionException.class).isThrownBy(() -> regJob.execute(context));
    }

    @Test
    void shouldThrowIllegalStateExceptionWithNullCloudAccountData()
        throws Exception {
        when(cloudReg.setupCloudAccountOrg(anyString(), anyString(), any()))
            .thenReturn(null);

        CloudAccountOrgSetupJob regJob = new CloudAccountOrgSetupJob(cloudReg, ownerCurator);

        CloudAccountOrgSetupJob.CloudAccountOrgSetupJobConfig jobConfig =
            CloudAccountOrgSetupJob.createJobConfig()
                .setCloudAccountId(TestUtil.randomString())
                .setCloudOfferingId(TestUtil.randomString())
                .setCloudProvider(TestUtil.randomString());

        AsyncJobStatus status = mock(AsyncJobStatus.class);
        JobExecutionContext context = spy(new JobExecutionContext(status));
        when(status.getJobArguments()).thenReturn(jobConfig.getJobArguments());

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> regJob.execute(context));
    }

    @Test
    void jobConfigValidation() throws Exception {
        CloudAccountOrgSetupJob.CloudAccountOrgSetupJobConfig jobConfig = CloudAccountOrgSetupJob
            .createJobConfig()
            .setCloudAccountId(TestUtil.randomString())
            .setCloudOfferingId(TestUtil.randomString())
            .setCloudProvider(TestUtil.randomString());
        jobConfig.validate();
    }

    @Test
    void anonymousOwnerRecord() {
        new CloudAccountData("owner_key", true);
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new CloudAccountData(null, true));
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new CloudAccountData("", true));
    }

}
