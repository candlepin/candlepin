/*
 * Copyright (c) 2009 - 2026 Red Hat, Inc.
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
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.candlepin.async.JobConfig;
import org.candlepin.async.JobConfigValidationException;
import org.candlepin.async.JobExecutionContext;
import org.candlepin.audit.EventFactory;
import org.candlepin.audit.EventSink;
import org.candlepin.auth.Principal;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.Configuration;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.StandardTranslator;
import org.candlepin.dto.api.server.v1.ConsumerDTO;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerCurator;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerType.ConsumerTypeEnum;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.EnvironmentCurator;
import org.candlepin.model.HypervisorId;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.resource.ConsumerResource;
import org.candlepin.service.SubscriptionServiceAdapter;
import org.candlepin.service.impl.HypervisorUpdateAction;
import org.candlepin.test.TestUtil;
import org.candlepin.util.ObjectMapperFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import tools.jackson.databind.ObjectMapper;

import java.util.Date;

import jakarta.persistence.EntityManager;


class HypervisorUpdateJobTest {

    private Owner owner;
    private Principal principal;
    private String hypervisorJson;

    private ObjectMapper objectMapper;
    private OwnerCurator ownerCurator;
    private ConsumerCurator consumerCurator;
    private ConsumerResource consumerResource;
    private ConsumerTypeCurator consumerTypeCurator;
    private HypervisorUpdateAction hypervisorUpdateAction;
    private SubscriptionServiceAdapter subAdapter;
    private Configuration config;
    private EventSink sink;
    private EventFactory evtFactory;
    private EntityManager entityManager;

    private ModelTranslator translator;

    @BeforeEach
    void init() {
        owner = mock(Owner.class);
        principal = mock(Principal.class);
        ownerCurator = mock(OwnerCurator.class);
        consumerCurator = mock(ConsumerCurator.class);
        consumerResource = mock(ConsumerResource.class);
        consumerTypeCurator = mock(ConsumerTypeCurator.class);
        subAdapter = mock(SubscriptionServiceAdapter.class);
        config = mock(Configuration.class);
        sink = mock(EventSink.class);
        evtFactory = mock(EventFactory.class);
        entityManager = mock(EntityManager.class);
        when(owner.getId()).thenReturn("joe");

        objectMapper = ObjectMapperFactory.getObjectMapper();

        ConsumerType ctype = new ConsumerType(ConsumerTypeEnum.HYPERVISOR);
        ctype.setId("test-ctype");

        when(consumerTypeCurator.getByLabel(ConsumerTypeEnum.HYPERVISOR.getLabel())).thenReturn(ctype);
        when(consumerTypeCurator.getByLabel(eq(ConsumerTypeEnum.HYPERVISOR.getLabel()), anyBoolean()))
            .thenReturn(ctype);
        when(config.getBoolean(ConfigProperties.USE_SYSTEM_UUID_FOR_MATCHING)).thenReturn(true);

        when(owner.getKey()).thenReturn("joe");
        when(principal.getUsername()).thenReturn("joe user");

        EnvironmentCurator environmentCurator = mock(EnvironmentCurator.class);
        translator = new StandardTranslator(consumerTypeCurator, environmentCurator, ownerCurator);

        hypervisorJson = "{\"hypervisors\":" +
            "[{" +
            "\"name\" : \"hypervisor_999\"," +
            "\"hypervisorId\" : {\"hypervisorId\":\"uuid_999\"}," +
            "\"guestIds\" : [{\"guestId\" : \"guestId_1_999\"}]" +
            "}]}";

        hypervisorUpdateAction = new HypervisorUpdateAction(
            consumerCurator, consumerTypeCurator, consumerResource, subAdapter, translator, config,
            sink, evtFactory);

        TestUtil.mockTransactionalFunctionality(entityManager, this.consumerCurator);
    }

    @Test
    void createJobDetail() {
        JobConfig config = createJobConfig(null);

        assertDoesNotThrow(config::validate);
    }

    @Test
    void ownerMustBePresent() {
        JobConfig config = HypervisorUpdateJob.createJobConfig()
            .setData(hypervisorJson)
            .setCreateMissing(true)
            .setPrincipal(principal)
            .setReporter(null);

        assertThatExceptionOfType(JobConfigValidationException.class).isThrownBy(config::validate);
    }

    @Test
    void createFlagMustBePresent() {
        JobConfig config = HypervisorUpdateJob.createJobConfig()
            .setOwner(owner)
            .setData(hypervisorJson)
            .setPrincipal(principal)
            .setReporter(null);

        assertThatExceptionOfType(JobConfigValidationException.class).isThrownBy(config::validate);
    }

    @Test
    void hypervisorDataMustBePresent() {
        JobConfig config = HypervisorUpdateJob.createJobConfig()
            .setOwner(owner)
            .setCreateMissing(true)
            .setPrincipal(principal)
            .setReporter(null);

        assertThatExceptionOfType(JobConfigValidationException.class).isThrownBy(config::validate);
    }

    @Test
    void hypervisorUpdateExecCreate() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);

        JobConfig config = createJobConfig(null);

        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);
        verify(consumerCurator).create(any(Consumer.class));
    }

    @Test
    void reporterIdOnCreateTest() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);

        JobConfig config = createJobConfig("createReporterId");
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);
        ArgumentCaptor<Consumer> argument = ArgumentCaptor.forClass(Consumer.class);
        verify(consumerCurator).create(argument.capture());
        Consumer created = argument.getValue();
        assertThat(created.getHypervisorId().getReporterId()).isEqualTo("createReporterId");
    }

    @Test
    void hypervisorUpdateExecUpdate() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);
        Consumer hypervisor = new Consumer();
        hypervisor.ensureUUID();
        hypervisor.setName("hypervisor_name");
        hypervisor.setOwner(owner);
        String hypervisorId = "uuid_999";
        hypervisor.setHypervisorId(new HypervisorId().setHypervisorId(hypervisorId));

        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(hypervisor);

        JobConfig config = createJobConfig(null);
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);
        verify(consumerResource).checkForFactsUpdate(any(Consumer.class), any(ConsumerDTO.class));
        verify(consumerCurator, times(1)).update(any(Consumer.class));
    }

    @Test
    void reporterIdOnUpdateTest() throws Exception {
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        Consumer hypervisor = new Consumer();
        hypervisor.ensureUUID();
        hypervisor.setName("hypervisor_name");
        hypervisor.setOwner(owner);
        String hypervisorId = "uuid_999";
        hypervisor.setHypervisorId(new HypervisorId().setHypervisorId(hypervisorId));

        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(hypervisor);

        JobConfig config = createJobConfig("updateReporterId");
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);
        assertThat(hypervisor.getHypervisorId().getReporterId()).isEqualTo("updateReporterId");
    }

    @Test
    void hypervisorIdIsOverriddenDuringHypervisorReportTest() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);
        Consumer hypervisor = new Consumer();
        hypervisor.ensureUUID();
        hypervisor.setName("hyper-name");
        hypervisor.setOwner(owner);
        hypervisor.setFact(Consumer.Facts.DMI_SYSTEM_UUID, "myUuid");
        hypervisor.setId("the-id");
        String hypervisorId = "existing_hypervisor_id";
        hypervisor.setHypervisorId(new HypervisorId().setHypervisorId(hypervisorId));

        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(hypervisor);
        when(config.getBoolean(ConfigProperties.USE_SYSTEM_UUID_FOR_MATCHING)).thenReturn(true);

        hypervisorJson =
            "{\"hypervisors\":" +
                "[{" +
                "\"name\" : \"hypervisor_999\"," +
                "\"hypervisorId\" : {\"hypervisorId\":\"expected_hypervisor_id\"}," +
                "\"guestIds\" : [{\"guestId\" : \"guestId_1_999\"}]," +
                "\"facts\" : {\"dmi.system.uuid\" : \"myUuid\"}" +
                "}]}";

        JobConfig config = createJobConfig(null);
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);

        ArgumentCaptor<Consumer> updateCaptor = ArgumentCaptor.forClass(Consumer.class);
        verify(consumerCurator, times(1)).update(updateCaptor.capture());

        Consumer updated = updateCaptor.getValue();
        assertThat(updated.getHypervisorId().getHypervisorId()).isEqualTo("expected_hypervisor_id");
    }

    @Test
    void hypervisorMatchOnUuidTurnedOffTest() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);
        Consumer hypervisor = new Consumer();
        hypervisor.ensureUUID();
        hypervisor.setName("hyper-name");
        hypervisor.setOwner(owner);
        hypervisor.setFact(Consumer.Facts.DMI_SYSTEM_UUID, "myUuid");
        String hypervisorId = "existing_hypervisor_id";
        hypervisor.setHypervisorId(new HypervisorId().setHypervisorId(hypervisorId));

        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(null);
        when(config.getBoolean(ConfigProperties.USE_SYSTEM_UUID_FOR_MATCHING)).thenReturn(false);

        hypervisorJson =
            "{\"hypervisors\":" +
                "[{" +
                "\"name\" : \"hypervisor_999\"," +
                "\"hypervisorId\" : {\"hypervisorId\":\"expected_hypervisor_id\"}," +
                "\"guestIds\" : [{\"guestId\" : \"guestId_1_999\"}]," +
                "\"facts\" : {\"" + Consumer.Facts.DMI_SYSTEM_UUID + "\" : \"myUuid\"}" +
                "}]}";

        JobConfig config = createJobConfig(null);
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);

        ArgumentCaptor<Consumer> createCaptor = ArgumentCaptor.forClass(Consumer.class);
        verify(consumerCurator, times(1)).create(createCaptor.capture());

        Consumer created = createCaptor.getValue();
        assertThat(created.getHypervisorId().getHypervisorId()).isEqualTo("expected_hypervisor_id");
    }

    @Test
    void hypervisorUpdateExecCreateNoHypervisorId() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);

        hypervisorJson =
            "{\"hypervisors\":" +
                "[{" +
                "\"name\" : \"hypervisor_999\"," +
                "\"guestIds\" : [{\"guestId\" : \"guestId_1_999\"}]" +
                "}]}";

        JobConfig config = createJobConfig(null);
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);
        verify(consumerResource, never()).createConsumerFromDTO(any(ConsumerDTO.class),
            any(ConsumerType.class), any(Principal.class), anyString(), any(Owner.class), anyString(),
            eq(false));
    }

    @Test
    void hypervisorUpdateIgnoresEmptyGuestIds() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);

        hypervisorJson =
            "{\"hypervisors\":" +
                "[{" +
                "\"hypervisorId\" : {\"hypervisorId\" : \"hypervisor_999\"}," +
                "\"name\" : \"hypervisor_999\"," +
                "\"guestIds\" : [{\"guestId\" : \"guestId_1_999\"}, {\"guestId\" : \"\"}]" +
                "}]}";

        JobConfig config = createJobConfig(null);
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);
    }

    private JobConfig createJobConfig(final String reporterId) {
        return HypervisorUpdateJob.createJobConfig()
            .setOwner(owner)
            .setData(hypervisorJson)
            .setCreateMissing(true)
            .setPrincipal(principal)
            .setReporter(reporterId);
    }

    @Test
    void cloudProfileUpdatedOnHypervisorIdIsUpdated() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);
        Consumer hypervisor = new Consumer();
        hypervisor.ensureUUID();
        hypervisor.setName("hyper-name");
        hypervisor.setOwner(owner);
        hypervisor.setFact(Consumer.Facts.DMI_SYSTEM_UUID, "myUuid");
        hypervisor.setId("the-id");
        String hypervisorId = "existing_hypervisor_id";
        hypervisor.setHypervisorId(new HypervisorId().setHypervisorId(hypervisorId));

        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(hypervisor);
        when(config.getBoolean(ConfigProperties.USE_SYSTEM_UUID_FOR_MATCHING)).thenReturn(true);

        hypervisorJson =
            "{\"hypervisors\":" +
                "[{" +
                "\"name\" : \"hypervisor_999\"," +
                "\"hypervisorId\" : {\"hypervisorId\":\"expected_hypervisor_id\"}," +
                "\"facts\" : {\"dmi.system.uuid\" : \"myUuid\"}" +
                "}]}";

        JobConfig config = createJobConfig(null);
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);

        ArgumentCaptor<Consumer> updateCaptor = ArgumentCaptor.forClass(Consumer.class);
        verify(consumerCurator, times(1)).update(updateCaptor.capture());
        Consumer updated = updateCaptor.getValue();

        assertThat(updated.getRHCloudProfileModified()).isNotNull();
    }

    @Test
    void cloudProfileUpdatedOnGuestIdIsUpdated() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);

        hypervisorJson =
            "{\"hypervisors\":" +
                "[{" +
                "\"hypervisorId\" : {\"hypervisorId\" : \"hypervisor_999\"}," +
                "\"name\" : \"hypervisor_999\"," +
                "\"guestIds\" : [{\"guestId\" : \"guestId_1_999\"}, {\"guestId\" : \"\"}]" +
                "}]}";

        JobConfig config = createJobConfig(null);
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        when(consumerCurator.getConsumerBySystemUuid(any(String.class), any(String.class)))
            .thenReturn(new Consumer());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);

        ArgumentCaptor<Consumer> updateCaptor = ArgumentCaptor.forClass(Consumer.class);
        verify(consumerCurator, times(1)).create(updateCaptor.capture());
        Consumer updated = updateCaptor.getValue();

        assertThat(updated.getRHCloudProfileModified()).isNotNull();
    }

    @Test
    void cloudProfileNotUpdatedOnNonCloudFactChange() throws Exception {
        when(ownerCurator.getByKey("joe")).thenReturn(owner);
        when(ownerCurator.findOwnerById("joe")).thenReturn(owner);

        Date currentDate = new Date();

        Consumer hypervisor = new Consumer();
        hypervisor.ensureUUID();
        hypervisor.setName("hypervisor_name");
        hypervisor.setOwner(owner);
        String hypervisorId = "uuid_999";
        hypervisor.setHypervisorId(new HypervisorId().setHypervisorId(hypervisorId));
        hypervisor.setType(consumerTypeCurator.getByLabel(ConsumerTypeEnum.HYPERVISOR.getLabel(), true));

        // This must be the last operation in the sequence, or we could run into minor amounts of drift
        // that fails the test erroneously.
        hypervisor.setRHCloudProfileModified(currentDate);

        hypervisor = spy(hypervisor);

        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(hypervisor);

        hypervisorJson =
            "{\"hypervisors\":" +
                "[{" +
                "\"name\" : \"hypervisor_999\"," +
                "\"hypervisorId\" : {\"hypervisorId\":\"uuid_999\"}," +
                "\"facts\" : {\"fact\" : \"fact-value\"}" +
                "}]}";

        JobConfig config = createJobConfig(null);
        JobExecutionContext ctx = mock(JobExecutionContext.class);
        when(ctx.getJobArguments()).thenReturn(config.getJobArguments());

        HypervisorUpdateJob job = new HypervisorUpdateJob(ownerCurator,
            hypervisorUpdateAction, objectMapper);
        job.execute(ctx);

        ArgumentCaptor<Consumer> updateCaptor = ArgumentCaptor.forClass(Consumer.class);
        verify(consumerCurator, times(1)).update(updateCaptor.capture());
        Consumer updated = updateCaptor.getValue();

        assertThat(updated).isSameAs(hypervisor);
        verify(hypervisor, never()).setRHCloudProfileModified(any(Date.class));
        verify(hypervisor, never()).updateRHCloudProfileModified();

        assertThat(updated.getRHCloudProfileModified()).isEqualTo(currentDate);
    }

    @Test
    void getExistingConsumerByHypervisorId() {
        Consumer hypervisor = new Consumer();
        hypervisor.ensureUUID();

        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(hypervisor);

        Consumer result = hypervisorUpdateAction.getExistingConsumerByHypervisorIdOrUuid(
            owner.getId(), TestUtil.randomString("hypervisor-"), null);

        assertThat(result.getUuid()).isEqualTo(hypervisor.getUuid());
    }

    @Test
    void getExistingConsumerBySystemUuid() {
        Consumer system = new Consumer();
        system.ensureUUID();

        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(null);
        when(consumerCurator.getConsumerBySystemUuid(anyString(), anyString())).thenReturn(system);

        Consumer result = hypervisorUpdateAction.getExistingConsumerByHypervisorIdOrUuid(
            owner.getId(), TestUtil.randomString("hypervisor-"), TestUtil.randomString("uuid-"));

        assertThat(result.getUuid()).isEqualTo(system.getUuid());
    }

    @Test
    void getExistingConsumerByHypervisorIdOrUuidPriority() {
        Consumer system = new Consumer();
        system.ensureUUID();
        Consumer hypervisor = new Consumer();
        hypervisor.ensureUUID();

        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(hypervisor);
        when(consumerCurator.getConsumerBySystemUuid(anyString(), anyString())).thenReturn(system);

        Consumer result = hypervisorUpdateAction.getExistingConsumerByHypervisorIdOrUuid(
            owner.getId(), TestUtil.randomString("hypervisor-"), TestUtil.randomString("uuid-"));

        assertThat(result.getUuid()).isNotEqualTo(system.getUuid());
        assertThat(result.getUuid()).isEqualTo(hypervisor.getUuid());
    }

    @Test
    void getExistingConsumerByHypervisorIdOrUuidReturnNullHypervisor() {
        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(null);

        Consumer result = hypervisorUpdateAction.getExistingConsumerByHypervisorIdOrUuid(
            owner.getId(), TestUtil.randomString("hypervisor-"), null);

        assertThat(result).isNull();
    }

    @Test
    void getExistingConsumerByHypervisorIdOrUuidReturn() {
        when(consumerCurator.getHypervisor(anyString(), anyString())).thenReturn(null);
        when(consumerCurator.getConsumerBySystemUuid(anyString(), anyString())).thenReturn(null);

        Consumer result = hypervisorUpdateAction.getExistingConsumerByHypervisorIdOrUuid(
            owner.getId(), TestUtil.randomString("hypervisor-"), TestUtil.randomString("uuid-"));

        assertThat(result).isNull();
    }

}
