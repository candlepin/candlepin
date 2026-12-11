/*
 * Copyright (c) 2009 - 2024 Red Hat, Inc.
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

package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CloudIdentifierFactsTest {

    @Test
    void getValue() {
        assertThat(CloudIdentifierFacts.AZURE_OFFER.getValue()).isEqualTo("azure_offer");
        assertThat(CloudIdentifierFacts.AWS_MARKETPLACE_PRODUCT_CODES.getValue()).isEqualTo("aws_marketplace_product_codes");
        assertThat(CloudIdentifierFacts.AWS_BILLING_PRODUCTS.getValue()).isEqualTo("aws_billing_products");
        assertThat(CloudIdentifierFacts.GCP_LICENSE_CODES.getValue()).isEqualTo("gcp_license_codes");
        assertThat(CloudIdentifierFacts.AWS_ACCOUNT_ID.getValue()).isEqualTo("aws_account_id");
        assertThat(CloudIdentifierFacts.AZURE_SUBSCRIPTION_ID.getValue()).isEqualTo("azure_subscription_id");
        assertThat(CloudIdentifierFacts.GCP_PROJECT_ID.getValue()).isEqualTo("gcp_project_id");
        assertThat(CloudIdentifierFacts.AWS_INSTANCE_ID.getValue()).isEqualTo("aws_instance_id");
        assertThat(CloudIdentifierFacts.AZURE_INSTANCE_ID.getValue()).isEqualTo("azure_instance_id");
        assertThat(CloudIdentifierFacts.GCP_INSTANCE_ID.getValue()).isEqualTo("gcp_instance_id");
    }
}
