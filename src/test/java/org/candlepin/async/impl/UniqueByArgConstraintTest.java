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
package org.candlepin.async.impl;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.async.JobConfig;
import org.candlepin.async.JobConstraint;
import org.candlepin.model.AsyncJobStatus;
import org.candlepin.test.DatabaseTestFixture;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;


/**
 * Test suite for the UniqueByArgConstraint class
 */
class UniqueByArgConstraintTest extends DatabaseTestFixture {

    private Map<String, Object> map(String... pairs) {
        Map<String, Object> map = new HashMap<>();

        if (pairs != null) {
            for (int i = 0; i < pairs.length; i += 2) {
                map.put(pairs[i], pairs[i + 1]);
            }
        }

        return map;
    }

    private AsyncJobStatus buildJobStatus(String name, String jobKey, Map<String, Object> params) {
        AsyncJobStatus status = new AsyncJobStatus()
            .setName(name)
            .setJobKey(jobKey);

        if (params != null) {
            JobConfig config = JobConfig.forJob("dummy_job");

            for (Map.Entry<String, Object> entry : params.entrySet()) {
                config.setJobArgument(entry.getKey(), entry.getValue());
            }

            status.setJobArguments(config.getJobArguments());
        }

        return status;
    }

    private AsyncJobStatus persistJobStatus(String name, String jobKey, Map<String, Object> params) {
        AsyncJobStatus status = this.buildJobStatus(name, jobKey, params);
        return this.asyncJobCurator.merge(status);
    }

    @Test
    void standardMatching() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map("param1", "val1"));
        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map("param1", "val1"));

        JobConstraint constraint = new UniqueByArgConstraint("param1");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing.getId());
    }

    @Test
    void standardMatchingFromCollection() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map("param1", "val1"));
        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map("param1", "val1"));

        JobConstraint constraint = new UniqueByArgConstraint(Collections.singletonList("param1"));
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing.getId());
    }

    @Test
    void matchingOnJobsWithMultipleParams() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "paramA", "valA",
            "param2", "val2",
            "paramC", "valC"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint("param2");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing.getId());
    }

    @Test
    void matchingOnJobsWithMultipleParamsFromCollection() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "paramA", "valA",
            "param2", "val2",
            "paramC", "valC"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint(Collections.singletonList("param2"));
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing.getId());
    }

    @Test
    void multiMatchingOnJobsWithMultipleParams() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint("param1", "param2", "param3");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing.getId());
    }

    @Test
    void multiMatchingOnJobsWithMultipleParamsFromCollection() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint(Arrays.asList("param1", "param2", "param3"));
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing.getId());
    }

    @Test
    void multiMatchingOnJobsWithMultipleParamsOutOfOrder() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint("param2", "param1", "param3");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing.getId());
    }

    @Test
    void multiMatchingOnJobsWithMultipleParamsOutOfOrderFromCollection() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint(Arrays.asList("param2", "param1", "param3"));
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing.getId());
    }

    @Test
    void multiMatchingOnJobsWithMultipleParamsAndExtraParams() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "paramA", "valA",
            "param1", "val1",
            "paramB", "valB",
            "param2", "val2",
            "paramC", "valC",
            "param3", "val3",
            "paramD", "valD"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "paramR", "valR",
            "param1", "val1",
            "paramS", "valS",
            "param2", "val2",
            "paramT", "valT",
            "param3", "val3",
            "paramU", "valU"));

        JobConstraint constraint = new UniqueByArgConstraint("param2", "param1", "param3");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing.getId());
    }

    @Test
    void noMatchOnKeyMismatch() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map("param1", "val1"));
        AsyncJobStatus existing = this.persistJobStatus("existing", "alt_key", this.map("param1", "val1"));

        JobConstraint constraint = new UniqueByArgConstraint("param1");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void noMatchOnKeyMismatchWithMultiParam() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "alt_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint("param1", "param2", "param3");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void noMatchOnParamMismatch() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map("param1", "val1"));
        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map("paramX", "val1"));

        JobConstraint constraint = new UniqueByArgConstraint("param1");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void multiParamsNoMatchOnParamMismatch() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "paramX", "val2",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint("param1", "param2", "param3");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void noMatchOnArgMismatch() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map("param1", "val1"));
        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map("param1", "valX"));

        JobConstraint constraint = new UniqueByArgConstraint("param1");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void multiParamsNoMatchOnArgMismatch() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "param2", "valX",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint("param1", "param2", "param3");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void noMatchWhenInboundJobLacksParam() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map("param2", "val2"));
        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map("param1", null));

        JobConstraint constraint = new UniqueByArgConstraint("param1");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void multiParamNoMatchWhenInboundJobLacksParam() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "param1", "val1",
            "param2", "val2"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint("param1", "param2", "param3");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void noMatchWhenExistingJobsLackParam() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map("param1", null));
        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map("param2", "val2"));

        JobConstraint constraint = new UniqueByArgConstraint("param1");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void multiParamNoMatchWhenExistingJobsLackParam() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map(
            "param1", "val1",
            "param2", "val2",
            "param3", "val3"));

        AsyncJobStatus existing = this.persistJobStatus("existing", "test_key", this.map(
            "param1", "val1",
            "param3", "val3"));

        JobConstraint constraint = new UniqueByArgConstraint("param1", "param2", "param3");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result == null || result.isEmpty()).isTrue();
    }

    @Test
    void multipleExistingJobsMatchesCorrectJob() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map("param1", "val1"));

        AsyncJobStatus existing1 = this.persistJobStatus("existing1", "test_key", this.map("param1", "val3"));
        AsyncJobStatus existing2 = this.persistJobStatus("existing2", "test_key", this.map("param1", "val1"));
        AsyncJobStatus existing3 = this.persistJobStatus("existing3", "test_key", this.map("param1", "val2"));

        JobConstraint constraint = new UniqueByArgConstraint("param1");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(1)
                .contains(existing2.getId());
    }

    @Test
    void multipleExistingJobsMatchesMultipleCorrectJobs() {
        AsyncJobStatus inbound = this.buildJobStatus("inbound", "test_key", this.map("param1", "val1"));

        AsyncJobStatus existing1 = this.persistJobStatus("existing1", "test_key", this.map("param1", "val1"));
        AsyncJobStatus existing2 = this.persistJobStatus("existing2", "test_key", this.map("param1", "val2"));
        AsyncJobStatus existing3 = this.persistJobStatus("existing3", "test_key", this.map("param1", "val1"));

        JobConstraint constraint = new UniqueByArgConstraint("param1");
        Collection<String> result = constraint.test(this.asyncJobCurator, inbound);

        assertThat(result)
                .hasSize(2)
                .contains(existing1.getId())
                .contains(existing3.getId());
    }

}
