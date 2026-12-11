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
package org.candlepin.dto.rules.v1;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.activationkeys.ActivationKey;
import org.candlepin.model.activationkeys.ActivationKeyPool;

import java.util.HashSet;
import java.util.Set;


/**
 * Test suite for the ActivationKeyTranslator class for Rules
 */
class ActivationKeyTranslatorTest extends
    AbstractTranslatorTest<ActivationKey, ActivationKeyDTO, ActivationKeyTranslator> {

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        modelTranslator.registerTranslator(this.translator, ActivationKey.class, ActivationKeyDTO.class);
    }

    @Override
    protected ActivationKeyTranslator initObjectTranslator() {
        this.translator = new ActivationKeyTranslator();
        return this.translator;
    }

    @Override
    protected ActivationKey initSourceObject() {
        ActivationKey source = new ActivationKey();
        source.setId("key-id");

        Set<ActivationKeyPool> akpools = new HashSet<>();
        for (int i = 0; i < 3; ++i) {
            Product mktProduct = new Product()
                .setId("mkt_product-" + i);

            Pool pool = new Pool()
                .setId("test_pool-" + i)
                .setProduct(mktProduct);

            for (int j = 0; j < 3; ++j) {
                pool.setAttribute("pool_attr-key" + j, "pool_attr-value" + j);
                mktProduct.setAttribute("prod_attr-key" + j, "prod_attr-value" + j);
            }

            akpools.add(new ActivationKeyPool()
                .setKey(source)
                .setPool(pool)
                .setQuantity(1L));
        }

        source.setPools(akpools);

        return source;
    }

    @Override
    protected ActivationKeyDTO initDestinationObject() {
        return new ActivationKeyDTO();
    }

    @Override
    protected void verifyOutput(ActivationKey source, ActivationKeyDTO dest, boolean childrenGenerated) {
        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());

            for (ActivationKeyPool akPool : source.getPools()) {
                boolean verified = false;
                for (ActivationKeyDTO.ActivationKeyPoolDTO akPoolDto : dest.getPools()) {
                    assertThat(akPool).isNotNull();
                    assertThat(akPoolDto).isNotNull();
                    assertThat(akPoolDto.getPool()).isNotNull();

                    if (akPoolDto.getPool().getId().equals(akPool.getPool().getId())) {
                        assertThat(akPoolDto.getQuantity()).isEqualTo(akPool.getQuantity());
                        assertThat(akPoolDto.getPool().getAttributes()).containsExactlyInAnyOrderEntriesOf(akPool.getPool().getAttributes());
                        assertThat(akPoolDto.getPool().getProductAttributes()).containsExactlyInAnyOrderEntriesOf(akPool.getPool().getProductAttributes());
                        verified = true;
                    }
                }
                assertThat(verified).isTrue();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }
}
