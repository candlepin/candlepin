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

package org.candlepin.pki;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;

class OIDTest {

    @Test
    void productCertificateOIDs() {
        String productId = "12345";
        assertThat(OID.ProductCertificate.NAME.value(productId)).isEqualTo("1.3.6.1.4.1.2312.9.1.12345.1");
        assertThat(OID.ProductCertificate.VERSION.value(productId)).isEqualTo("1.3.6.1.4.1.2312.9.1.12345.2");
        assertThat(OID.ProductCertificate.ARCH.value(productId)).isEqualTo("1.3.6.1.4.1.2312.9.1.12345.3");
        assertThat(OID.ProductCertificate.PROVIDES.value(productId)).isEqualTo("1.3.6.1.4.1.2312.9.1.12345.4");
        assertThat(OID.ProductCertificate.BRAND_TYPE.value(productId)).isEqualTo("1.3.6.1.4.1.2312.9.1.12345.5");
    }

    @Test
    void productCertificateOIDsNeedProductId() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> OID.ProductCertificate.NAME.value(null));
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> OID.ProductCertificate.NAME.value(" "));
    }

    @Test
    void productCertificateOIDsNeedNumericProductId() {
        assertThat(OID.ProductCertificate.NAME.value("123")).isEqualTo("1.3.6.1.4.1.2312.9.1.123.1");
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> OID.ProductCertificate.NAME.value("invalid"));
    }

    @Test
    void channelFamilyOIDsWithYumRepo() {
        RepoType type = RepoType.YUM;
        String id = "1234";
        assertThat(OID.ChannelFamily.namespace(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1");
        assertThat(OID.ChannelFamily.NAME.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.1");
        assertThat(OID.ChannelFamily.LABEL.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.2");
        assertThat(OID.ChannelFamily.PHYS_QUANTITY.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.3");
        assertThat(OID.ChannelFamily.FLEX_QUANTITY.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.4");
        assertThat(OID.ChannelFamily.VENDOR_ID.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.5");
        assertThat(OID.ChannelFamily.DOWNLOAD_URL.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.6");
        assertThat(OID.ChannelFamily.GPG_URL.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.7");
        assertThat(OID.ChannelFamily.ENABLED.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.8");
        assertThat(OID.ChannelFamily.METADATA_EXPIRE.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.9");
        assertThat(OID.ChannelFamily.REQUIRED_TAGS.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.1.10");
    }

    @Test
    void channelFamilyOIDsWithFileRepo() {
        RepoType type = RepoType.FILE;
        String id = "1234";
        assertThat(OID.ChannelFamily.namespace(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2");
        assertThat(OID.ChannelFamily.NAME.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.1");
        assertThat(OID.ChannelFamily.LABEL.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.2");
        assertThat(OID.ChannelFamily.PHYS_QUANTITY.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.3");
        assertThat(OID.ChannelFamily.FLEX_QUANTITY.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.4");
        assertThat(OID.ChannelFamily.VENDOR_ID.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.5");
        assertThat(OID.ChannelFamily.DOWNLOAD_URL.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.6");
        assertThat(OID.ChannelFamily.GPG_URL.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.7");
        assertThat(OID.ChannelFamily.ENABLED.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.8");
        assertThat(OID.ChannelFamily.METADATA_EXPIRE.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.9");
        assertThat(OID.ChannelFamily.REQUIRED_TAGS.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.2.10");
    }

    @Test
    void channelFamilyOIDsWithKickstartRepo() {
        RepoType type = RepoType.KICKSTART;
        String id = "1234";
        assertThat(OID.ChannelFamily.namespace(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3");
        assertThat(OID.ChannelFamily.NAME.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.1");
        assertThat(OID.ChannelFamily.LABEL.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.2");
        assertThat(OID.ChannelFamily.PHYS_QUANTITY.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.3");
        assertThat(OID.ChannelFamily.FLEX_QUANTITY.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.4");
        assertThat(OID.ChannelFamily.VENDOR_ID.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.5");
        assertThat(OID.ChannelFamily.DOWNLOAD_URL.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.6");
        assertThat(OID.ChannelFamily.GPG_URL.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.7");
        assertThat(OID.ChannelFamily.ENABLED.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.8");
        assertThat(OID.ChannelFamily.METADATA_EXPIRE.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.9");
        assertThat(OID.ChannelFamily.REQUIRED_TAGS.value(type, id)).isEqualTo("1.3.6.1.4.1.2312.9.2.1234.3.10");
    }

    @Test
    void channelFamilyOIDsNeedContentId() {
        RepoType type = RepoType.YUM;
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> OID.ChannelFamily.namespace(type, null));
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> OID.ChannelFamily.namespace(type, " "));
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> OID.ChannelFamily.NAME.value(type, null));
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> OID.ChannelFamily.NAME.value(type, " "));
    }

    @Test
    void channelFamilyOIDsNeedsNumericContentId() {
        RepoType type = RepoType.YUM;
        assertThat(OID.ChannelFamily.namespace(type, "123")).isEqualTo("1.3.6.1.4.1.2312.9.2.123.1");
        assertThat(OID.ChannelFamily.NAME.value(type, "123")).isEqualTo("1.3.6.1.4.1.2312.9.2.123.1.1");
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> OID.ChannelFamily.namespace(type, "invalid"));
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> OID.ChannelFamily.NAME.value(type, "invalid"));
    }

    @Test
    void roleEntitlementOIDs() {
        assertThat(OID.RoleEntitlement.NAME.value()).isEqualTo("1.3.6.1.4.1.2312.9.3.1");
        assertThat(OID.RoleEntitlement.LABEL.value()).isEqualTo("1.3.6.1.4.1.2312.9.3.2");
        assertThat(OID.RoleEntitlement.QUANTITY.value()).isEqualTo("1.3.6.1.4.1.2312.9.3.3");
    }

    @Test
    void orderOIDs() {
        assertThat(OID.Order.NAME.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.1");
        assertThat(OID.Order.NUMBER.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.2");
        assertThat(OID.Order.SKU.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.3");
        assertThat(OID.Order.SUBSCRIPTION_NUMBER.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.4");
        assertThat(OID.Order.QUANTITY.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.5");
        assertThat(OID.Order.START_DATE.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.6");
        assertThat(OID.Order.END_DATE.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.7");
        assertThat(OID.Order.VIRT_LIMIT.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.8");
        assertThat(OID.Order.SOCKET_LIMIT.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.9");
        assertThat(OID.Order.CONTRACT_NUMBER.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.10");
        assertThat(OID.Order.QUANTITY_USED.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.11");
        assertThat(OID.Order.WARNING_PERIOD.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.12");
        assertThat(OID.Order.ACCOUNT_NUMBER.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.13");
        assertThat(OID.Order.PROVIDES_MANAGEMENT.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.14");
        assertThat(OID.Order.SUPPORT_LEVEL.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.15");
        assertThat(OID.Order.SUPPORT_TYPE.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.16");
        assertThat(OID.Order.STACKING_ID.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.17");
        assertThat(OID.Order.VIRT_ONLY.value()).isEqualTo("1.3.6.1.4.1.2312.9.4.18");
    }

    @Test
    void systemOIDs() {
        assertThat(OID.System.namespace()).isEqualTo("1.3.6.1.4.1.2312.9.5");
        assertThat(OID.System.UUID.value()).isEqualTo("1.3.6.1.4.1.2312.9.5.1");
        assertThat(OID.System.HOST_UUID.value()).isEqualTo("1.3.6.1.4.1.2312.9.5.2");
    }

    @Test
    void entitlementVersionOIDs() {
        assertThat(OID.EntitlementVersion.namespace()).isEqualTo("1.3.6.1.4.1.2312.9.6");
    }

    @Test
    void entitlementDataOIDs() {
        assertThat(OID.EntitlementData.namespace()).isEqualTo("1.3.6.1.4.1.2312.9.7");
    }

    @Test
    void entitlementTypeOIDs() {
        assertThat(OID.EntitlementType.namespace()).isEqualTo("1.3.6.1.4.1.2312.9.8");
    }

    @Test
    void entitlementNamespaceOIDs() {
        assertThat(OID.EntitlementNamespace.namespace()).isEqualTo("1.3.6.1.4.1.2312.9.9");
    }

}
