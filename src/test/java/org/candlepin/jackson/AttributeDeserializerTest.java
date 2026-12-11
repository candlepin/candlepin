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
package org.candlepin.jackson;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.dto.api.server.v1.AttributeDTO;
import org.candlepin.exceptions.CandlepinJsonProcessingException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.util.List;


class AttributeDeserializerTest {

    private static final String ARCH_KEY = "arch";
    private static final String ARCH_VALUE = "i386, x86_64";
    private static final String SOCKETS_KEY = "sockets";
    private static final String SOCKETS_VALUE = "4";
    private static final String RAM_KEY = "ram";
    private static final String RAM_VALUE = "16";

    private ObjectMapper mapper;
    private AttributeDeserializer deserializer;

    @BeforeEach
    void setup() {
        this.deserializer = new AttributeDeserializer();

        // Create a mapper with the deserializer registered
        SimpleModule module = new SimpleModule();
        module.addDeserializer(List.class, deserializer);

        this.mapper = JsonMapper.builder()
            .addModule(module)
            .build();
    }

    @Test
    void shouldDeserializeMapAttributes() throws Exception {
        String json = mapAttributes();
        List<AttributeDTO> attributes = deserialize(json);

        assertThat(attributes).isNotNull();
        assertThat(containsName(attributes, ARCH_KEY)).isTrue();
        assertThat(containsName(attributes, SOCKETS_KEY)).isTrue();
        assertThat(containsName(attributes, RAM_KEY)).isTrue();
        assertThat(findByName(attributes, ARCH_KEY).getValue()).isEqualTo(ARCH_VALUE);
        assertThat(findByName(attributes, SOCKETS_KEY).getValue()).isEqualTo(SOCKETS_VALUE);
        assertThat(findByName(attributes, RAM_KEY).getValue()).isEqualTo(RAM_VALUE);
    }

    @Test
    void shouldDeserializeListOfMapsAttributes() throws Exception {
        String json = listOfMapsAttributes();
        List<AttributeDTO> attributes = deserialize(json);

        assertThat(attributes).isNotNull();
        assertThat(containsName(attributes, ARCH_KEY)).isTrue();
        assertThat(containsName(attributes, SOCKETS_KEY)).isTrue();
        assertThat(containsName(attributes, RAM_KEY)).isTrue();
        assertThat(findByName(attributes, ARCH_KEY).getValue()).isEqualTo(ARCH_VALUE);
        assertThat(findByName(attributes, SOCKETS_KEY).getValue()).isEqualTo(SOCKETS_VALUE);
        assertThat(findByName(attributes, RAM_KEY).getValue()).isEqualTo(RAM_VALUE);
    }

    @Test
    void shouldDeserializeListOfNameValueAttributes() throws Exception {
        String json = listOfNameValueAttributes();
        List<AttributeDTO> attributes = deserialize(json);

        assertThat(attributes).isNotNull();
        assertThat(containsName(attributes, ARCH_KEY)).isTrue();
        assertThat(containsName(attributes, SOCKETS_KEY)).isTrue();
        assertThat(containsName(attributes, RAM_KEY)).isTrue();
        assertThat(findByName(attributes, ARCH_KEY).getValue()).isEqualTo(ARCH_VALUE);
        assertThat(findByName(attributes, SOCKETS_KEY).getValue()).isEqualTo(SOCKETS_VALUE);
        assertThat(findByName(attributes, RAM_KEY).getValue()).isEqualTo(RAM_VALUE);
    }

    @Test
    void shouldDeserializeListOfAttributesWithoutValue() throws Exception {
        String json = listOfAttributesWithoutValue();
        List<AttributeDTO> attributes = deserialize(json);

        assertThat(attributes).isNotNull();
        assertThat(containsName(attributes, ARCH_KEY)).isTrue();
        assertThat(containsName(attributes, SOCKETS_KEY)).isTrue();
        assertThat(containsName(attributes, RAM_KEY)).isTrue();
        assertThat(findByName(attributes, ARCH_KEY).getValue()).isNull();
        assertThat(findByName(attributes, SOCKETS_KEY).getValue()).isNull();
        assertThat(findByName(attributes, RAM_KEY).getValue()).isNull();
    }

    @Test
    void shouldThrowExceptionWithInvalidJson() {
        String json = invalidJson();
        CandlepinJsonProcessingException exception = assertThatExceptionOfType(CandlepinJsonProcessingException.class).isThrownBy(() -> deserialize(json)).actual();
        assertThat(exception.getMessage()).startsWith("Unexpected error while parsing the root node:");
    }

    @Test
    void shouldThrowExceptionWhenListContainsMapWithItemValueThatContainsAnotherList() {
        String json = listValueWithinMapWithinList();
        CandlepinJsonProcessingException exception = assertThatExceptionOfType(CandlepinJsonProcessingException.class).isThrownBy(() -> deserialize(json)).actual();
        assertThat(exception.getMessage()).startsWith("Unexpected value type for attribute value:");
    }

    @Test
    void shouldThrowExceptionWhenJsonIsJustAPrimitiveType() {
        String json = "\"just a string\"";
        CandlepinJsonProcessingException exception = assertThatExceptionOfType(CandlepinJsonProcessingException.class).isThrownBy(() -> deserialize(json)).actual();
        assertThat(exception.getMessage()).startsWith("Unexpected attribute value type:");
    }

    @Test
    void shouldThrowExceptionWhenJsonIsAnArrayThatContainsPrimitiveValues() {
        String json = "[\"abc\", \"def\", \"123\"]";
        CandlepinJsonProcessingException exception = assertThatExceptionOfType(CandlepinJsonProcessingException.class).isThrownBy(() -> deserialize(json)).actual();
        assertThat(exception.getMessage()).startsWith("Unexpected value type in array:");
    }

    @Test
    void shouldThrowExceptionWhenArrayContainsAfieldWithKeyNamedNameAndValueIsNotPrimitive() {
        String json = "[{\"name\": {\"nested\": \"object\"}, \"value\": \"somevalue\"}]";
        CandlepinJsonProcessingException exception = assertThatExceptionOfType(CandlepinJsonProcessingException.class).isThrownBy(() -> deserialize(json)).actual();
        assertThat(exception.getMessage()).startsWith("Unexpected value type for attribute name:");
    }

    private List<AttributeDTO> deserialize(String json) {
        return mapper.readValue(json, new TypeReference<List<AttributeDTO>>() {});
    }

    private String mapAttributes() {
        return String.format("{\"%s\":\"%s\",\"%s\":\"%s\",\"%s\":\"%s\"}",
            ARCH_KEY, ARCH_VALUE,
            SOCKETS_KEY, SOCKETS_VALUE,
            RAM_KEY, RAM_VALUE);
    }

    private String listOfMapsAttributes() {
        return String.format("[{\"%s\":\"%s\"},{\"%s\":\"%s\"},{\"%s\":\"%s\"}]",
            ARCH_KEY, ARCH_VALUE,
            SOCKETS_KEY, SOCKETS_VALUE,
            RAM_KEY, RAM_VALUE);
    }

    private String invalidJson() {
        return String.format("[{\"%s\":[\"%s\":\"%s\"]},{\"%s\":\"%s\"},{\"%s\":\"%s\"}]",
            ARCH_KEY, "arch_val_1", "arch_val_2",
            SOCKETS_KEY, SOCKETS_VALUE,
            RAM_KEY, RAM_VALUE);
    }

    private String listValueWithinMapWithinList() {
        return String.format("[{\"%s\":[\"%s\",\"%s\"]},{\"%s\":\"%s\"},{\"%s\":\"%s\"}]",
            ARCH_KEY, "arch_val_1", "arch_val_2",
            SOCKETS_KEY, SOCKETS_VALUE,
            RAM_KEY, RAM_VALUE);
    }

    private String listOfNameValueAttributes() {
        return String.format("[" +
            "{\"name\":\"%s\",\"value\":\"%s\"}," +
            "{\"name\":\"%s\",\"value\":\"%s\"}," +
            "{\"name\":\"%s\",\"value\":\"%s\"}]",
            ARCH_KEY, ARCH_VALUE,
            SOCKETS_KEY, SOCKETS_VALUE,
            RAM_KEY, RAM_VALUE);
    }

    private String listOfAttributesWithoutValue() {
        return String.format("[{\"name\":\"%s\"},{\"name\":\"%s\"},{\"name\":\"%s\"}]",
            ARCH_KEY, SOCKETS_KEY, RAM_KEY);
    }

    private boolean containsName(List<AttributeDTO> attributes, String name) {
        return attributes.stream()
            .anyMatch(attribute -> attribute.getName().equals(name));
    }

    private AttributeDTO findByName(List<AttributeDTO> attributes, String name) {
        return attributes.stream()
            .filter(attribute -> attribute.getName().equals(name))
            .findFirst()
            .orElse(null);
    }

}
