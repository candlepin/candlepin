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
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.candlepin.async.JobArguments;
import org.candlepin.async.JobConfig;
import org.candlepin.async.JobConfigValidationException;
import org.candlepin.async.JobExecutionContext;
import org.candlepin.controller.ManifestManager;
import org.candlepin.model.Consumer;
import org.candlepin.model.Owner;
import org.candlepin.sync.ExportResult;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;

@ExtendWith(MockitoExtension.class)
class ExportJobTest {

    @Mock
    private ManifestManager manifestManager;
    private ExportJob job;

    @BeforeEach
    void setupTest() {
        job = new ExportJob(manifestManager);
    }

    private Owner createTestOwner(String key, String logLevel) {
        Owner owner = TestUtil.createOwner();

        owner.setId(TestUtil.randomString());
        owner.setKey(key);
        owner.setLogLevel(logLevel);

        return owner;
    }

    @Test
    void jobConfigSetConsumer() {
        Owner owner = this.createTestOwner("owner_key", "log_level");
        Consumer consumer = TestUtil.createDistributor(owner);

        JobConfig config = ExportJob.createJobConfig()
            .setConsumer(consumer);

        JobArguments args = config.getJobArguments();

        assertThat(args.containsKey(ExportJob.CONSUMER_KEY)).isTrue();
        assertThat(args.getAsString(ExportJob.CONSUMER_KEY)).isEqualTo(consumer.getUuid());
    }

    @Test
    void jobConfigSetOwner() {
        Owner owner = this.createTestOwner("owner_key", "log_level");

        JobConfig config = ExportJob.createJobConfig()
            .setOwner(owner);

        assertThat(config.getContextOwner()).isEqualTo(owner);
    }

    @Test
    void jobConfigSetCdnLabel() {
        String label = "test_label";

        JobConfig config = ExportJob.createJobConfig()
            .setCdnLabel(label);

        JobArguments args = config.getJobArguments();

        assertThat(args.containsKey(ExportJob.CDN_LABEL)).isTrue();
        assertThat(args.getAsString(ExportJob.CDN_LABEL)).isEqualTo(label);
    }

    @Test
    void jobConfigSetWebAppPrefix() {
        String prefix = "test_prefix";

        JobConfig config = ExportJob.createJobConfig()
            .setWebAppPrefix(prefix);

        JobArguments args = config.getJobArguments();

        assertThat(args.containsKey(ExportJob.WEBAPP_PREFIX)).isTrue();
        assertThat(args.getAsString(ExportJob.WEBAPP_PREFIX)).isEqualTo(prefix);
    }

    @Test
    void jobConfigSetExtensionData() {
        Map<String, String> data = new HashMap<>();
        data.put("key-1", "val-1");
        data.put("key-2", "val-2");
        data.put("key-3", "val-3");

        JobConfig config = ExportJob.createJobConfig()
            .setExtensionData(data);

        JobArguments args = config.getJobArguments();

        assertThat(args.containsKey(ExportJob.EXTENSION_DATA)).isTrue();
        assertThat(args.getAs(ExportJob.EXTENSION_DATA, Map.class)).isEqualTo(data);
    }

    @Test
    void validate() throws Exception {
        Owner owner = this.createTestOwner("owner_key", "log_level");
        Consumer consumer = TestUtil.createDistributor(owner);

        JobConfig config = ExportJob.createJobConfig()
            .setConsumer(consumer)
            .setCdnLabel("test_label");

        config.validate();
    }

    @Test
    void validateCDNLabelNotRequired() throws Exception {
        Owner owner = this.createTestOwner("owner_key", "log_level");
        Consumer consumer = TestUtil.createDistributor(owner);

        JobConfig config = ExportJob.createJobConfig()
            .setConsumer(consumer);

        config.validate();
    }

    @Test
    void validateNoConsumer() {
        Owner owner = this.createTestOwner("owner_key", "log_level");
        Consumer consumer = TestUtil.createDistributor(owner);

        JobConfig config = ExportJob.createJobConfig()
            .setCdnLabel("test_label");

        assertThatExceptionOfType(JobConfigValidationException.class).isThrownBy(config::validate);
    }

    @Test
    void ensureJobSuccess() throws Exception {
        Owner owner = this.createTestOwner("owner_key", "log_level");
        Consumer distributor = TestUtil.createDistributor(owner);

        String manifestId = "1234";
        String cdnLabel = "test_label";
        String appPrefix = "test_prefix";

        ExportResult result = new ExportResult(distributor.getUuid(), manifestId);

        doReturn(result).when(manifestManager).generateAndStoreManifest(
            eq(distributor.getUuid()), eq(cdnLabel), eq(appPrefix));

        JobConfig config = ExportJob.createJobConfig()
            .setConsumer(distributor)
            .setOwner(owner)
            .setCdnLabel(cdnLabel)
            .setWebAppPrefix(appPrefix);

        JobExecutionContext context = mock(JobExecutionContext.class);
        doReturn(config.getJobArguments()).when(context).getJobArguments();

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        job.execute(context);

        verify(context, times(1)).setJobResult(captor.capture());
        Object actualResult = captor.getValue();

        assertThat(actualResult).isEqualTo(result);
    }

}
