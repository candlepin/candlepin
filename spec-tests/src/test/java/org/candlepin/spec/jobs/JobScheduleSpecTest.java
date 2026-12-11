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
package org.candlepin.spec.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.candlepin.spec.bootstrap.assertions.StatusCodeAssertions.assertForbidden;
import static org.candlepin.spec.bootstrap.assertions.StatusCodeAssertions.assertNotFound;

import org.candlepin.dto.api.client.v1.AsyncJobStatusDTO;
import org.candlepin.dto.api.client.v1.OwnerDTO;
import org.candlepin.dto.api.client.v1.PoolDTO;
import org.candlepin.dto.api.client.v1.ProductDTO;
import org.candlepin.resource.client.v1.OwnerApi;
import org.candlepin.resource.client.v1.PoolsApi;
import org.candlepin.spec.bootstrap.client.ApiClient;
import org.candlepin.spec.bootstrap.client.ApiClients;
import org.candlepin.spec.bootstrap.client.SpecTest;
import org.candlepin.spec.bootstrap.client.api.JobsClient;
import org.candlepin.spec.bootstrap.data.builder.Owners;
import org.candlepin.spec.bootstrap.data.builder.Pools;
import org.candlepin.spec.bootstrap.data.builder.Products;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

@SpecTest
class JobScheduleSpecTest {

    private static ApiClient client;
    private static JobsClient jobsClient;

    @BeforeAll
    static void beforeAll() {
        client = ApiClients.admin();
        jobsClient = client.jobs();
    }

    @Test
    void shouldNotScheduleArbitraryTasks() throws Exception {
        assertForbidden(() -> jobsClient.scheduleJob("totally-made-up"));
    }

    @Test
    void shouldNotScheduleNonCronTasks() throws Exception {
        assertForbidden(() -> jobsClient.scheduleJob("UndoImportsJob"));
    }

    @Test
    void shouldScheduleCronTasksCaseIndependant() throws Exception {
        AsyncJobStatusDTO jobStatus = client.jobs().scheduleJob("ExpiredPoolsCleanupJob");
        assertThat(jobStatus.getState()).isEqualTo("CREATED");

        jobStatus = jobsClient.waitForJob(jobStatus);
        assertThat(jobStatus.getState()).isEqualTo("FINISHED");
    }

    @Test
    void shouldPurgeExpiredPools() throws Exception {
        OwnerApi ownerApi = client.owners();
        PoolsApi poolsApi = client.pools();
        OwnerDTO owner = ownerApi.createOwner(Owners.random());
        ProductDTO product = Products.random();
        product = client.ownerProducts().createProduct(owner.getKey(), product);

        PoolDTO pool = Pools.random()
            .quantity(6L)
            .startDate(Instant.now().atOffset(ZoneOffset.UTC).minus(20, ChronoUnit.DAYS))
            .endDate(Instant.now().atOffset(ZoneOffset.UTC).minus(10, ChronoUnit.DAYS))
            .productId(product.getId());
        pool = ownerApi.createPool(owner.getKey(), pool);

        // verify pool exists before
        assertThat(poolsApi.getPool(pool.getId(), null, null)).isNotNull();

        AsyncJobStatusDTO jobStatus = client.jobs().scheduleJob("ExpiredPoolsCleanupJob");
        jobStatus = jobsClient.waitForJob(jobStatus.getId());
        assertThat(jobStatus.getState()).isEqualTo("FINISHED");

        final String poolId = pool.getId();
        assertNotFound(() -> poolsApi.getPool(poolId, null, null));
    }

}
