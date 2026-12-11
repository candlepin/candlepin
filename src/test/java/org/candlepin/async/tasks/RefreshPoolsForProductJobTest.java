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
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyBoolean;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.candlepin.async.AsyncJob;
import org.candlepin.async.JobConfig;
import org.candlepin.async.JobConfigValidationException;
import org.candlepin.async.JobExecutionContext;
import org.candlepin.controller.Refresher;
import org.candlepin.controller.RefresherFactory;
import org.candlepin.model.Product;
import org.candlepin.model.ProductCurator;
import org.candlepin.service.SubscriptionServiceAdapter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;


class RefreshPoolsForProductJobTest {

    private static final String VALID_ID = "valid_id";
    private static final String VALID_NAME = "valid_name";
    private static final String INVALID_ID = "";
    private ProductCurator productCurator;
    private SubscriptionServiceAdapter subAdapter;
    private RefresherFactory refresherFactory;

    @BeforeEach
    void setUp() {
        productCurator = mock(ProductCurator.class);
        subAdapter = mock(SubscriptionServiceAdapter.class);
        refresherFactory = mock(RefresherFactory.class);
    }

    @Test
    void shouldSucceed() throws Exception {
        final String expected = "Pools refreshed for product: " + VALID_ID + "\n";
        final AsyncJob job = new RefreshPoolsForProductJob(productCurator, subAdapter, refresherFactory);
        final Product product = new Product(INVALID_ID, VALID_NAME);
        product.setUuid(VALID_ID);
        final JobConfig jobConfig = RefreshPoolsForProductJob.createJobConfig()
            .setProduct(product)
            .setLazy(false);
        final JobExecutionContext context = mock(JobExecutionContext.class);
        doReturn(jobConfig.getJobArguments()).when(context).getJobArguments();
        doReturn(product).when(productCurator).get(eq(VALID_ID));

        Refresher mockRefresher = mock(Refresher.class);
        doReturn(mockRefresher).when(this.refresherFactory).getRefresher(any());
        doReturn(mockRefresher).when(mockRefresher).add(any(Product.class));
        doReturn(mockRefresher).when(mockRefresher).setLazyCertificateRegeneration(anyBoolean());

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        job.execute(context);

        verify(context, times(1)).setJobResult(captor.capture());
        Object result = captor.getValue();

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void productAndLazyFlagMustBePresent() {
        final Product product = new Product(INVALID_ID, VALID_NAME);
        product.setUuid(VALID_ID);

        final JobConfig jobConfig = RefreshPoolsForProductJob.createJobConfig()
            .setProduct(product)
            .setLazy(false);

        assertDoesNotThrow(() -> {
            jobConfig.validate();
        }, "Validation should pass!");
    }

    @Test
    void shouldFailWhenProductNotFound() throws Exception {
        final AsyncJob job = new RefreshPoolsForProductJob(productCurator, subAdapter, refresherFactory);
        final Product product = new Product(INVALID_ID, VALID_NAME);
        final JobConfig jobConfig = RefreshPoolsForProductJob.createJobConfig()
            .setProduct(product)
            .setLazy(false);
        final JobExecutionContext context = mock(JobExecutionContext.class);
        doReturn(jobConfig.getJobArguments()).when(context).getJobArguments();

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        job.execute(context);

        verify(context, times(1)).setJobResult(captor.capture());
        Object result = captor.getValue();

        assertThat(result).isEqualTo("Unable to refresh pools for product \"null\": Could not find a product with the specified UUID");
    }

    @Test
    void productMustBePresent() {
        final JobConfig jobConfig = RefreshPoolsForProductJob.createJobConfig()
            .setLazy(false);

        assertThatExceptionOfType(JobConfigValidationException.class).isThrownBy(jobConfig::validate);
    }

    @Test
    void productUuidMustBePresent() {
        final Product product = new Product(INVALID_ID, VALID_NAME);

        final JobConfig jobConfig = RefreshPoolsForProductJob.createJobConfig()
            .setProduct(product)
            .setLazy(false);

        assertThatExceptionOfType(JobConfigValidationException.class).isThrownBy(jobConfig::validate);
    }

    @Test
    void lazyFlagMustBePresent() {
        final Product product = new Product(VALID_ID, VALID_NAME);
        product.setUuid(VALID_ID);

        final JobConfig jobConfig = RefreshPoolsForProductJob.createJobConfig()
            .setProduct(product);

        assertThatExceptionOfType(JobConfigValidationException.class).isThrownBy(jobConfig::validate);
    }

}
