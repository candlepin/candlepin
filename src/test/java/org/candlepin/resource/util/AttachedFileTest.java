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
package org.candlepin.resource.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.test.TestUtil;

import org.jboss.resteasy.core.providerfactory.ResteasyProviderFactoryImpl;
import org.jboss.resteasy.plugins.providers.FileProvider;
import org.jboss.resteasy.plugins.providers.InputStreamProvider;
import org.jboss.resteasy.plugins.providers.multipart.MultipartInput;
import org.jboss.resteasy.plugins.providers.multipart.MultipartInputImpl;
import org.jboss.resteasy.spi.ResteasyProviderFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.ext.Providers;


class AttachedFileTest {

    private Providers buildProviderFactory() {
        ResteasyProviderFactory factory = new ResteasyProviderFactoryImpl();

        // TODO: Add more providers here as necessary for testing. At the time of writing, we only
        // need the FileProvider and InputStreamProvider
        factory.registerProvider(FileProvider.class);
        factory.registerProvider(InputStreamProvider.class);

        return factory;
    }

    private MultipartInput assembleMultipartInput(String input, String boundary) throws IOException {
        ByteArrayInputStream bais = new ByteArrayInputStream(input.getBytes());

        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("boundary", boundary);

        MediaType contentType = new MediaType("multipart", "form-data", parameters);
        MultipartInputImpl multipart = new MultipartInputImpl(contentType, this.buildProviderFactory());
        multipart.parse(bais);

        return multipart;
    }

    private MultipartInput buildMultipartInput(String sourcePath, String... chunks) throws IOException {
        String boundary = TestUtil.randomString(30);
        String glue = "--" + boundary + "\r\n";

        String input = "URLSTR: " + sourcePath + "\r\n" +
            glue +
            String.join(glue, chunks) +
            glue;

        return this.assembleMultipartInput(input, boundary);
    }

    private String buildInputChunk(String name, String filename, String data) {
        StringBuilder builder = new StringBuilder()
            .append("Content-Disposition: form-data");

        if (name != null) {
            builder.append("; name=\"")
                .append(name)
                .append("\"");
        }

        if (filename != null) {
            builder.append("; filename=\"")
                .append(filename)
                .append("\"");
        }

        builder.append("\r\n")
            .append("Content-Type: text/plain; charset=US-ASCII\r\n")
            .append("Content-Transfer-Encoding: 8bit\r\n")
            .append("\r\n");

        if (data != null) {
            builder.append(data)
                .append("\r\n");
        }

        return builder.toString();
    }

    private String readInputStream(InputStream istream) throws IOException {
        // 32 character buffer; could be larger, but (probably) won't matter for our scope
        char[] buffer = new char[32];

        // The string builder that will assemble our output
        StringBuilder builder = new StringBuilder();

        try (InputStreamReader reader = new InputStreamReader(istream)) {
            while (true) {
                int read = reader.read(buffer);

                if (read == -1) {
                    break;
                }

                builder.append(buffer, 0, read);
            }
        }

        return builder.toString();
    }

    private String readFileData(File file) throws IOException {
        try (FileInputStream istream = new FileInputStream(file)) {
            return this.readInputStream(istream);
        }
    }

    private void verifyAttachedFile(AttachedFile attached, String filename, String expectedData)
        throws IOException {

        assertThat(attached).isNotNull();

        String defaultFilename = "default filename";
        if (filename != null) {
            assertThat(attached.getFilename()).isEqualTo(filename);
            assertThat(attached.getFilename(defaultFilename)).isEqualTo(filename);
        }
        else {
            assertThat(attached.getFilename()).isNull();
            assertThat(attached.getFilename(defaultFilename)).isEqualTo(defaultFilename);
        }

        File file = attached.getFile();
        assertThat(file).isNotNull();

        String filedata = this.readFileData(file);
        assertThat(filedata).isEqualTo(expectedData);

        InputStream istream = attached.getInputStream();
        assertThat(istream).isNotNull();

        String streamdata = this.readInputStream(istream);
        assertThat(streamdata).isEqualTo(expectedData);
        istream.close();
    }

    @Test
    void getAttachedFileWithNoIndexGetsFirstPartOfSinglePartInput() throws Exception {
        String chunk = this.buildInputChunk("part1", "part1.txt", "this is part 1");
        MultipartInput input = this.buildMultipartInput("/path/to/my/upload.txt", chunk);

        AttachedFile attached = AttachedFile.getAttachedFile(input);

        this.verifyAttachedFile(attached, "part1.txt", "this is part 1");
    }

    @Test
    void getAttachedFileWithNoIndexGetsFirstPartOfMultiPartInput() throws Exception {
        String chunk1 = this.buildInputChunk("part1", "part1.txt", "this is part 1");
        String chunk2 = this.buildInputChunk("part2", "part2.txt", "this is part 2");
        MultipartInput input = this.buildMultipartInput("/path/to/my/upload.txt", chunk1, chunk2);

        AttachedFile attached = AttachedFile.getAttachedFile(input);

        this.verifyAttachedFile(attached, "part1.txt", "this is part 1");
    }

    @Test
    void getAttachedFileWithIndexGetsRequestedPartOfMultiPartInput() throws Exception {
        String chunk1 = this.buildInputChunk("part1", "part1.txt", "this is part 1");
        String chunk2 = this.buildInputChunk("part2", "part2.txt", "this is part 2");
        String chunk3 = this.buildInputChunk("part3", "part3.txt", "this is part 3");
        MultipartInput input = this.buildMultipartInput("/path/to/my/upload.txt", chunk1, chunk2, chunk3);

        AttachedFile attached = AttachedFile.getAttachedFile(input, 1);

        this.verifyAttachedFile(attached, "part2.txt", "this is part 2");
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(ints = { -30, -1, 30 })
    void getAttachedFileWithInvalidIndexThrowsException(int index) throws Exception {
        String chunk1 = this.buildInputChunk("part1", "part1.txt", "this is part 1");
        String chunk2 = this.buildInputChunk("part2", "part2.txt", "this is part 2");
        String chunk3 = this.buildInputChunk("part3", "part3.txt", "this is part 3");
        MultipartInput input = this.buildMultipartInput("/path/to/my/upload.txt", chunk1, chunk2, chunk3);

        assertThatExceptionOfType(IndexOutOfBoundsException.class).isThrownBy(() -> AttachedFile.getAttachedFile(input, index));
    }

    @Test
    void getAttachedFilesWithSinglePartInput() throws Exception {
        String chunk = this.buildInputChunk("part1", "part1.txt", "this is part 1");
        MultipartInput input = this.buildMultipartInput("/path/to/my/upload.txt", chunk);

        List<AttachedFile> attachedList = AttachedFile.getAttachedFiles(input);
        assertThat(attachedList).isNotNull();
        assertThat(attachedList).hasSize(1);

        this.verifyAttachedFile(attachedList.get(0), "part1.txt", "this is part 1");
    }

    @Test
    void getAttachedFilesWithMultiPartInput() throws Exception {
        String chunk1 = this.buildInputChunk("part1", "part1.txt", "this is part 1");
        String chunk2 = this.buildInputChunk("part2", "part2.txt", "this is part 2");
        String chunk3 = this.buildInputChunk("part3", "part3.txt", "this is part 3");
        MultipartInput input = this.buildMultipartInput("/path/to/my/upload.txt", chunk1, chunk2, chunk3);

        List<AttachedFile> attachedList = AttachedFile.getAttachedFiles(input);
        assertThat(attachedList).isNotNull();
        assertThat(attachedList).hasSize(3);

        // These should be received in the order they're defined in the request
        this.verifyAttachedFile(attachedList.get(0), "part1.txt", "this is part 1");
        this.verifyAttachedFile(attachedList.get(1), "part2.txt", "this is part 2");
        this.verifyAttachedFile(attachedList.get(2), "part3.txt", "this is part 3");
    }

}
