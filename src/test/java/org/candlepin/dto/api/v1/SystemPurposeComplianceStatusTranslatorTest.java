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
package org.candlepin.dto.api.v1;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.api.server.v1.EntitlementDTO;
import org.candlepin.dto.api.server.v1.PoolDTO;
import org.candlepin.dto.api.server.v1.SystemPurposeComplianceStatusDTO;
import org.candlepin.model.Entitlement;
import org.candlepin.model.Pool;
import org.candlepin.policy.SystemPurposeComplianceStatus;
import org.candlepin.util.Util;

import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


class SystemPurposeComplianceStatusTranslatorTest extends
    AbstractTranslatorTest<SystemPurposeComplianceStatus, SystemPurposeComplianceStatusDTO,
    SystemPurposeComplianceStatusTranslator> {

    protected SystemPurposeComplianceStatusTranslator translator;
    protected EntitlementTranslator entitlementTranslator;
    protected PoolTranslator poolTranslator;
    private I18n i18n;

    @Override
    protected SystemPurposeComplianceStatusTranslator initObjectTranslator() {
        this.i18n = I18nFactory.getI18n(this.getClass(), Locale.US, I18nFactory.FALLBACK);

        this.entitlementTranslator = new EntitlementTranslator();
        this.poolTranslator = new PoolTranslator();

        this.translator = new SystemPurposeComplianceStatusTranslator();
        return this.translator;
    }

    @Override
    protected void initModelTranslator(ModelTranslator translator) {
        translator.registerTranslator(entitlementTranslator, Entitlement.class, EntitlementDTO.class);
        translator.registerTranslator(poolTranslator, Pool.class, PoolDTO.class);
        translator.registerTranslator(this.translator, SystemPurposeComplianceStatus.class,
            SystemPurposeComplianceStatusDTO.class);
    }

    @Override
    protected SystemPurposeComplianceStatus initSourceObject() {
        SystemPurposeComplianceStatus source = new SystemPurposeComplianceStatus(i18n);

        for (int i = 0; i < 3; ++i) {
            source.addNonCompliantAddOn("test-add-on-" + i);
        }

        for (int i = 0; i < 3; ++i) {
            source.addCompliantRole("r" + i, this.generateEntitlement("role", i));
            source.addCompliantAddOn("a" + i, this.generateEntitlement("addOn", i));
            source.addCompliantUsage("u" + i, this.generateEntitlement("usage", i));
            source.addCompliantSLA("a" + i, this.generateEntitlement("SLA", i));
        }

        source.setDate(new Date());
        source.setNonCompliantRole("nonCompliantRole");
        source.setNonCompliantSLA("nonCompliantSLA");
        source.setNonCompliantUsage("nonCompliantUsage");

        return source;
    }

    private Entitlement generateEntitlement(String message, int count) {
        Entitlement ent = new Entitlement();
        Pool pool = new Pool();
        ent.setId(message + count);
        pool.setId("pool-" + message + count);
        ent.setPool(pool);
        return ent;
    }

    @Override
    protected SystemPurposeComplianceStatusDTO initDestinationObject() {
        return new SystemPurposeComplianceStatusDTO();
    }

    @Override
    protected void verifyOutput(SystemPurposeComplianceStatus source, SystemPurposeComplianceStatusDTO dest,
        boolean childrenGenerated) {

        if (source != null) {
            assertThat(dest.getStatus()).isEqualTo(source.getStatus());
            assertThat(Util.toDate(dest.getDate())).isEqualTo(source.getDate());
            assertThat(dest.getNonCompliantRole()).isEqualTo(source.getNonCompliantRole());
            assertThat(dest.getNonCompliantUsage()).isEqualTo(source.getNonCompliantUsage());
            assertThat(dest.getNonCompliantSLA()).isEqualTo(source.getNonCompliantSLA());
            assertThat(dest.getNonCompliantAddOns()).hasSameElementsAs(source.getNonCompliantAddOns());
            assertThat(dest.getReasons()).hasSameElementsAs(source.getReasons());

            if (childrenGenerated) {
                this.compareEntitlementMaps(source.getCompliantRole(), dest.getCompliantRole());
                this.compareEntitlementMaps(source.getCompliantAddOns(), dest.getCompliantAddOns());
                this.compareEntitlementMaps(source.getCompliantUsage(), dest.getCompliantUsage());
                this.compareEntitlementMaps(source.getCompliantSLA(), dest.getCompliantSLA());
            }
            else {
                assertThat(dest.getCompliantRole()).isNull();
                assertThat(dest.getCompliantAddOns()).isNull();
                assertThat(dest.getCompliantUsage()).isNull();
                assertThat(dest.getCompliantSLA()).isNull();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }

    private void compareEntitlementMaps(Map<String, Set<Entitlement>> src,
        Map<String, Set<EntitlementDTO>> dest) {

        if (src != null) {
            assertThat(dest).isNotNull();

            for (Map.Entry<String, Set<Entitlement>> entry : src.entrySet()) {
                assertThat(dest).containsKey(entry.getKey());

                Set<Entitlement> srcEnts = entry.getValue();
                Set<EntitlementDTO> destEnts = dest.get(entry.getKey());

                if (srcEnts != null) {
                    assertThat(destEnts).isNotNull();
                    assertThat(destEnts).hasSize(srcEnts.size());

                    for (Entitlement entitlement : srcEnts) {
                        if (entitlement != null) {
                            EntitlementDTO expected = this.entitlementTranslator.translate(modelTranslator,
                                entitlement);

                            // Since we don't have something to handle nested objects, we need to set the
                            // collections to empty collections manually
                            expected.setCertificates(Collections.emptySet());

                            assertThat(destEnts).as(expected + " is not contained in collection: " + destEnts).contains(expected);
                        }
                        else {
                            assertThat(destEnts).contains(null);
                        }
                    }
                }
                else {
                    assertThat(destEnts).isNull();
                }
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }
}
