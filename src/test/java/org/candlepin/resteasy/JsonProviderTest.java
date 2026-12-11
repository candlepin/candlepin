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
package org.candlepin.resteasy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.candlepin.config.Configuration;
import org.candlepin.dto.api.server.v1.ActivationKeyDTO;
import org.candlepin.dto.api.server.v1.NestedOwnerDTO;
import org.candlepin.jackson.DynamicFilterData;
import org.candlepin.model.ProductCurator;
import org.candlepin.util.ObjectMapperFactory;

import org.jboss.resteasy.core.ResteasyContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Random;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import jakarta.ws.rs.core.MediaType;


@ExtendWith(MockitoExtension.class)
class JsonProviderTest {

    @Mock
    private Configuration config;
    @Mock
    private ProductCurator productCurator;
    private ObjectMapper ourMapper;

    @BeforeEach
    void setUp() throws Exception {
        JsonProvider provider = new JsonProvider(config);
        ourMapper = provider.locateMapper(Object.class, MediaType.APPLICATION_JSON_TYPE);

        ResteasyContext.clearContextData();
    }

    // This tests to see that the ObjectMapper serializes Date objects to the proper format
    @Test
    void serializedDateDoesNotIncludeMilliseconds() {
        Date now = new Date(); // will be initialized to when it was allocated with millisecond precision
        SimpleDateFormat iso8601WithoutMilliseconds = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ");
        iso8601WithoutMilliseconds.setTimeZone(TimeZone.getTimeZone("UTC"));
        String expectedDate = "\"" + iso8601WithoutMilliseconds.format(now) + "\"";
        String serializedDate = ourMapper.writeValueAsString(now);
        assertThat(expectedDate).isEqualTo(serializedDate);
    }

    /*
     * This tests to see that our DateSerializer does not fail with thread-safety issues caused by
     * SimpleDateFormat. As the https://docs.oracle.com/javase/8/docs/api/java/text/SimpleDateFormat.html doc
     * explains: "Date formats are not synchronized. It is recommended to create separate format instances
     * for each thread. If multiple threads access a format concurrently, it must be synchronized externally."
     *
     * For this reason, SimpleDateFormat has been replaced with DateTimeFormatter, which is thread-safe.
     */
    @Test
    void canSerializeDatesWithLargeTimestampsConcurrently() {
        final AtomicBoolean processingFailure = new AtomicBoolean(false);
        final AtomicBoolean comparisonFailure = new AtomicBoolean(false);
        ExecutorService ex = Executors.newFixedThreadPool(1000);
        for (int i = 0; i < 5000000; i++) {
            ex.execute(() -> {
                Date randomDate = new Date(getRandomTimestampWithMilliSeconds());

                SimpleDateFormat iso8601WithoutMilliseconds = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ");
                iso8601WithoutMilliseconds.setTimeZone(TimeZone.getTimeZone("UTC"));
                String expectedDate = "\"" + iso8601WithoutMilliseconds.format(randomDate) + "\"";

                try {
                    String receivedDate = ourMapper.writeValueAsString(randomDate);
                    try {
                        assertThat(receivedDate).as("The date was not serialized properly.").isEqualTo(expectedDate);
                    }
                    catch (AssertionError cf) {
                        cf.printStackTrace();
                        comparisonFailure.set(true);
                    }
                }
                catch (JacksonException e) {
                    e.printStackTrace();
                    processingFailure.set(true);
                }
            });
        }

        if (processingFailure.get()) {
            fail("A JacksonException was thrown during concurrent Date serialization.");
        }

        if (comparisonFailure.get()) {
            fail("A date was not serialized properly during concurrent Date serialization.");
        }
    }

    // Generate a random long whose length (13) corresponds to that of a unix timestamp with milliseconds.
    private static long getRandomTimestampWithMilliSeconds() {
        long x = 1000000000000L;
        long y = 9999999999999L;
        Random r = new Random();
        return x + ((long) (r.nextDouble() * (y - x)));
    }

    // NOTE: This helper method was used for Jackson 2.x API
    // Commented out as getSerializationConfig() no longer exists in Jackson 3.0
    // private boolean isEnabled(JsonProvider provider, SerializationFeature feature) {
    //     ObjectMapper mapper = provider.locateMapper(Object.class, MediaType.APPLICATION_JSON_TYPE);
    //     SerializationConfig sConfig = mapper.getSerializationConfig();
    //     return sConfig.isEnabled(feature);
    // }

    @Test
    void dynamicPropertyFilterExcludeSingleProperty() {
        DynamicFilterData filterData = new DynamicFilterData();
        filterData.excludeAttribute("name");
        ResteasyContext.pushContext(DynamicFilterData.class, filterData);

        ActivationKeyDTO keyDTO = new ActivationKeyDTO();
        String serializedKey = "";
        assertDoesNotThrow(() -> {
            serializedKey = ourMapper.writeValueAsString(keyDTO);
        }, "Serializing ActivationKeyDTO failed!");

        JsonNode akNode = null;
        assertDoesNotThrow(() -> {
            akNode = ObjectMapperFactory.getObjectMapper().readTree(serializedKey);
        }, "Parsing serialized ActivationKeyDTO failed!");

        assertThat(akNode.has("id")).as("The 'id' field should NOT have been excluded!").isTrue();
        assertThat(akNode.has("description")).as("The 'description' field should NOT have been excluded!").isTrue();
        assertThat(akNode.has("releaseVer")).as("The 'releaseVer' field should NOT have been excluded!").isTrue();
        assertThat(akNode.has("name")).as("The 'name' field should have been excluded!").isFalse();
    }

    @Test
    void dynamicPropertyFilterExcludeMultipleProperties() {
        DynamicFilterData filterData = new DynamicFilterData();
        filterData.excludeAttribute("name");
        filterData.excludeAttribute("addOns");
        filterData.excludeAttribute("serviceLevel");
        ResteasyContext.pushContext(DynamicFilterData.class, filterData);

        ActivationKeyDTO keyDTO = new ActivationKeyDTO();
        String serializedKey = "";
        assertDoesNotThrow(() -> {
            serializedKey = ourMapper.writeValueAsString(keyDTO);
        }, "Serializing ActivationKeyDTO failed!");

        JsonNode akNode = null;
        assertDoesNotThrow(() -> {
            akNode = ObjectMapperFactory.getObjectMapper().readTree(serializedKey);
        }, "Parsing serialized ActivationKeyDTO failed!");

        assertThat(akNode.has("id")).as("The 'id' field should NOT have been excluded!").isTrue();
        assertThat(akNode.has("description")).as("The 'description' field should NOT have been excluded!").isTrue();
        assertThat(akNode.has("releaseVer")).as("The 'releaseVer' field should NOT have been excluded!").isTrue();
        assertThat(akNode.has("name")).as("The 'name' field should have been excluded!").isFalse();
        assertThat(akNode.has("addOns")).as("The 'addOns' field should have been excluded!").isFalse();
        assertThat(akNode.has("serviceLevel")).as("The 'serviceLevel' field should have been excluded!").isFalse();
    }

    @Test
    void dynamicPropertyFilterIncludeSingleProperty() {
        DynamicFilterData filterData = new DynamicFilterData();
        filterData.includeAttribute("name");
        filterData.setAllowlistMode(true); // When only includes are set, we should be in allowlist mode
        ResteasyContext.pushContext(DynamicFilterData.class, filterData);

        ActivationKeyDTO keyDTO = new ActivationKeyDTO();
        String serializedKey = "";
        assertDoesNotThrow(() -> {
            serializedKey = ourMapper.writeValueAsString(keyDTO);
        }, "Serializing ActivationKeyDTO failed!");

        JsonNode akNode = null;
        assertDoesNotThrow(() -> {
            akNode = ObjectMapperFactory.getObjectMapper().readTree(serializedKey);
        }, "Parsing serialized ActivationKeyDTO failed!");
        assertThat(akNode.size()).isOne();
        assertThat(akNode.has("name")).as("The 'name' field should have been included!").isTrue();
    }

    @Test
    void dynamicPropertyFilterIncludeMultipleProperties() {
        DynamicFilterData filterData = new DynamicFilterData();
        filterData.includeAttribute("name");
        filterData.includeAttribute("releaseVer");
        filterData.includeAttribute("addOns");
        filterData.setAllowlistMode(true); // When only includes are set, we should be in allowlist mode
        ResteasyContext.pushContext(DynamicFilterData.class, filterData);

        ActivationKeyDTO keyDTO = new ActivationKeyDTO();
        String serializedKey = "";
        assertDoesNotThrow(() -> {
            serializedKey = ourMapper.writeValueAsString(keyDTO);
        }, "Serializing ActivationKeyDTO failed!");

        JsonNode akNode = null;
        assertDoesNotThrow(() -> {
            akNode = ObjectMapperFactory.getObjectMapper().readTree(serializedKey);
        }, "Parsing serialized ActivationKeyDTO failed!");
        assertThat(akNode.size()).isEqualTo(3);
        assertThat(akNode.has("name")).as("The 'name' field should have been included!").isTrue();
        assertThat(akNode.has("releaseVer")).as("The 'releaseVer' field should have been included!").isTrue();
        assertThat(akNode.has("addOns")).as("The 'addOns' field should have been included!").isTrue();
    }

    @Test
    void dynamicPropertyFilterIncludeNestedProperty() {
        DynamicFilterData filterData = new DynamicFilterData();
        filterData.includeAttribute("owner.id");
        filterData.setAllowlistMode(true); // When only includes are set, we should be in allowlist mode
        ResteasyContext.pushContext(DynamicFilterData.class, filterData);

        ActivationKeyDTO keyDTO = new ActivationKeyDTO();
        NestedOwnerDTO ownerDTO = new NestedOwnerDTO()
            .key("owner_key")
            .id("owner_id");
        keyDTO.setOwner(ownerDTO);

        String serializedKey = "";
        assertDoesNotThrow(() -> {
            serializedKey = ourMapper.writeValueAsString(keyDTO);
        }, "Serializing ActivationKeyDTO failed!");

        JsonNode akNode = null;
        assertDoesNotThrow(() -> {
            akNode = ObjectMapperFactory.getObjectMapper().readTree(serializedKey);
        }, "Parsing serialized ActivationKeyDTO failed!");
        assertThat(akNode.size()).isOne();
        assertThat(akNode.has("owner")).as("The 'owner' field should have been included!").isTrue();
        assertThat(akNode.get("owner").size()).isOne();
        assertThat(akNode.get("owner").has("id")).as("The 'owner.id' field should have been included!").isTrue();
    }

    @Test
    void dynamicPropertyFilterIncludeNestedPropertiesOnListElements() {
        DynamicFilterData filterData = new DynamicFilterData();
        filterData.includeAttribute("owner.id");
        filterData.setAllowlistMode(true); // When only includes are set, we should be in allowlist mode
        ResteasyContext.pushContext(DynamicFilterData.class, filterData);

        NestedOwnerDTO ownerDTO = new NestedOwnerDTO()
            .key("owner_key")
            .id("owner_id");
        ActivationKeyDTO keyDTO1 = new ActivationKeyDTO();
        keyDTO1.setOwner(ownerDTO);
        ActivationKeyDTO keyDTO2 = new ActivationKeyDTO();
        keyDTO2.setOwner(ownerDTO);
        List<ActivationKeyDTO> activationKeys = new ArrayList<>();
        activationKeys.add(keyDTO1);
        activationKeys.add(keyDTO2);

        String serializedKeys = "";
        assertDoesNotThrow(() -> {
            serializedKeys = ourMapper.writeValueAsString(activationKeys);
            System.out.println(serializedKeys);
        }, "Serializing a list ActivationKeyDTOs failed!");

        JsonNode akNode = null;
        assertDoesNotThrow(() -> {
            akNode = ObjectMapperFactory.getObjectMapper().readTree(serializedKeys);
        }, "Parsing serialized ActivationKeyDTO list failed!");
        assertThat(akNode.size()).isEqualTo(2);
        assertThat(akNode.get(0).has("owner")).as("The 'owner' field should have been included!").isTrue();
        assertThat(akNode.get(0).get("owner").size()).isOne();
        assertThat(akNode.get(0).get("owner").has("id")).as("The 'owner.id' field should have been included!").isTrue();
        assertThat(akNode.get(1).has("owner")).as("The 'owner' field should have been included!").isTrue();
        assertThat(akNode.get(1).get("owner").size()).isOne();
        assertThat(akNode.get(1).get("owner").has("id")).as("The 'owner.id' field should have been included!").isTrue();
    }
}
