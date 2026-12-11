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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.model.AsyncJobStatus.JobState;
import org.candlepin.model.AsyncJobStatusCurator.AsyncJobStatusQueryArguments;
import org.candlepin.model.exceptions.InvalidOrderKeyException;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;


public class AsyncJobStatusCuratorTest extends DatabaseTestFixture {

    private void createJobsInStates(String namePrefix, int perState, JobState... states) {
        int counter = 0;

        for (JobState state : states) {
            for (int i = 0; i < perState; ++i) {
                AsyncJobStatus job = new AsyncJobStatus();

                job.setName(namePrefix + ++counter);
                job.setState(state);

                this.asyncJobCurator.create(job);
            }
        }

        this.asyncJobCurator.flush();
    }

    /**
     * Updates the last updated time for the jobs with the specified IDs
     *
     * @param lastUpdated
     *  the last updated time to apply to the jobs
     *
     * @param jobIds
     *  a collection of the IDs of the jobs to be updated
     */
    private void setLastUpdatedTime(Date lastUpdated, Collection<String> jobIds) {
        String jpql = "UPDATE AsyncJobStatus SET updated = :date WHERE id IN :ids";

        // hsqldb doesn't have a limit on in clause size. Because we are only using
        // this method in testing there should be no need to break into blocks.
        this.getEntityManager()
            .createQuery(jpql)
            .setParameter("date", lastUpdated)
            .setParameter("ids", jobIds)
            .executeUpdate();
    }

    private AsyncJobStatus createJob(String name, String key, JobState state, Owner owner, String principal,
        String origin, String executor, String result, Date startTime, Date endTime) {

        AsyncJobStatus job = new AsyncJobStatus()
            .setName(name)
            .setJobKey(key)
            .setState(state)
            .setContextOwner(owner)
            .setPrincipalName(principal)
            .setOrigin(origin)
            .setExecutor(executor)
            .setJobResult(result)
            .setStartTime(startTime)
            .setEndTime(endTime);

        return this.asyncJobCurator.create(job, false);
    }

    @Test
    void getJobsInStateSingleState() {
        int perState = 3;

        this.createJobsInStates("test_job-", perState, JobState.values());
        List<AsyncJobStatus> result;

        int counter = 0;
        for (JobState state : JobState.values()) {
            result = this.asyncJobCurator.getJobsInState(state);

            assertThat(result).isNotNull();
            assertThat(result).hasSize(perState);

            for (AsyncJobStatus status : result) {
                assertThat(status.getName()).isEqualTo("test_job-" + ++counter);
            }
        }
    }

    @Test
    void getJobsInStateMultiState() {
        int perState = 3;
        int statesPerLoop = 2;

        this.createJobsInStates("test_job-", perState, JobState.values());
        List<AsyncJobStatus> result;

        int counter = 0;
        JobState[] states = JobState.values();

        int extra = states.length % statesPerLoop;
        int max = states.length - extra;

        for (int i = 0; i < max; i += statesPerLoop) {
            JobState[] group = Arrays.copyOfRange(states, i, i + statesPerLoop);
            result = this.asyncJobCurator.getJobsInState(group);

            assertThat(result).isNotNull();
            assertThat(result).hasSize(perState * statesPerLoop);

            for (AsyncJobStatus status : result) {
                assertThat(status.getName()).isEqualTo("test_job-" + ++counter);
            }
        }
    }

    @Test
    void getJobsInStateSingleStateAsCollection() {
        int perState = 3;

        this.createJobsInStates("test_job-", perState, JobState.values());
        List<AsyncJobStatus> result;

        int counter = 0;
        for (JobState state : JobState.values()) {
            result = this.asyncJobCurator.getJobsInState(Arrays.asList(state));

            assertThat(result).isNotNull();
            assertThat(result).hasSize(perState);

            for (AsyncJobStatus status : result) {
                assertThat(status.getName()).isEqualTo("test_job-" + ++counter);
            }
        }
    }

    @Test
    void getJobsInStateMultiStateAsCollection() {
        int perState = 3;
        int statesPerLoop = 2;

        this.createJobsInStates("test_job-", perState, JobState.values());
        List<AsyncJobStatus> result;

        int counter = 0;
        JobState[] states = JobState.values();

        int extra = states.length % statesPerLoop;
        int max = states.length - extra;

        for (int i = 0; i < max; i += statesPerLoop) {
            JobState[] group = Arrays.copyOfRange(states, i, i + statesPerLoop);
            result = this.asyncJobCurator.getJobsInState(Arrays.asList(group));

            assertThat(result).isNotNull();
            assertThat(result).hasSize(perState * statesPerLoop);

            for (AsyncJobStatus status : result) {
                assertThat(status.getName()).isEqualTo("test_job-" + ++counter);
            }
        }
    }

    @Test
    void getJobsInNonTerminalStates() {
        int perState = 3;

        this.createJobsInStates("test_job-", perState, JobState.values());

        List<JobState> nonTerminals = new LinkedList<>();

        for (JobState state : JobState.values()) {
            if (!state.isTerminal()) {
                nonTerminals.add(state);
            }
        }

        List<AsyncJobStatus> result = this.asyncJobCurator.getNonTerminalJobs();

        assertThat(result).isNotNull();
        assertThat(result).hasSize(perState * nonTerminals.size());

        for (AsyncJobStatus status : result) {
            assertThat(nonTerminals).contains(status.getState());
        }
    }

    /**
     * Creates a bunch of jobs for the given owners. Used primarily for the tests of the findJobs
     * method.
     */
    private List<AsyncJobStatus> createJobsForQueryTests(Collection<String> keys, Collection<JobState> states,
        Collection<Owner> owners, Collection<String> principals, Collection<String> origins,
        Collection<String> executors) {

        List<AsyncJobStatus> created = new LinkedList<>();
        Map<Date, List<String>> jobsToUpdate = new HashMap<>();
        int count = 0;

        Date d2da = Util.addDaysToDt(-2);
        Date d1da = Util.addDaysToDt(-1);
        Date d1dl = Util.addDaysToDt(1);
        Date d2dl = Util.addDaysToDt(2);

        if (keys == null) {
            keys = Arrays.asList("job_key");
        }

        if (states == null) {
            states = Arrays.asList(JobState.values());
        }

        if (owners == null) {
            owners = Arrays.asList((Owner) null);
        }

        if (principals == null) {
            principals = Arrays.asList((String) null);
        }

        if (origins == null) {
            origins = Arrays.asList((String) null);
        }

        if (executors == null) {
            executors = Arrays.asList((String) null);
        }

        BiConsumer<AsyncJobStatus, Date> storeResult = (job, lastUpdated) -> {
            created.add(job);
            jobsToUpdate.computeIfAbsent(lastUpdated, (key) -> new LinkedList<>())
                .add(job.getId());
        };

        for (String key : keys) {
            for (JobState state : states) {
                for (Owner owner : owners) {
                    for (String principal : principals) {
                        for (String origin : origins) {
                            for (String executor : executors) {
                                created.add(this.createJob("Job-" + ++count, key, state, owner,
                                    principal, origin, executor, null, null, null));

                                storeResult.accept(this.createJob("Job-" + ++count, key, state, owner,
                                    principal, origin, executor, null, d2da, null), d2da);

                                storeResult.accept(this.createJob("Job-" + ++count, key, state, owner,
                                    principal, origin, executor, null, d2da, d1da), d1da);

                                storeResult.accept(this.createJob("Job-" + ++count, key, state, owner,
                                    principal, origin, executor, null, d1dl, null), d1dl);

                                storeResult.accept(this.createJob("Job-" + ++count, key, state, owner,
                                    principal, origin, executor, null, d1dl, d2dl), d2dl);

                                storeResult.accept(this.createJob("Job-" + ++count, key, state, owner,
                                    principal, origin, executor, null, d1da, d1dl), d1dl);
                            }
                        }
                    }
                }
            }
        }

        jobsToUpdate.forEach(this::setLastUpdatedTime);

        this.asyncJobCurator.refresh(created);

        return created;
    }

    public static Stream<Arguments> jobQueryGenericStringInputProvider() {
        List<String> create = Arrays.asList("value-1", "value-2", "value-3");

        return Stream.of(
            Arguments.of(create, Arrays.asList("value-1")),
            Arguments.of(create, Arrays.asList("value-1", "value-2")),
            Arguments.of(create, Arrays.asList("value-1", "value-2", "value-4", "value-6")),
            Arguments.of(create, Arrays.asList("value-4", "value-6")),
            Arguments.of(create, Arrays.asList((String) null)),
            Arguments.of(create, Arrays.asList("")));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "1", "3" })
    void findJobsByJobIds(int inputSize) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Set<String> jobIds = new Random().ints(Math.min(inputSize, created.size()), 0, created.size())
            .mapToObj(i -> created.get(i).getId())
            .collect(Collectors.toSet());

        long expected = jobIds.size();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobIds(jobIds);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(jobIds).contains(job.getId());
        }
    }

    @Test
    void findJobsByJobIdsWithExtraneous() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Set<String> expectedJobIds = new Random().ints(Math.min(3, created.size()), 0, created.size())
            .mapToObj(i -> created.get(i).getId())
            .collect(Collectors.toSet());

        long expected = expectedJobIds.size();
        assertThat(expected).isPositive();

        List<String> extraneousJobIds = Arrays.asList("extra_id-1", "extra_id-2", "extra_id-3");

        List<String> jobIds = new LinkedList<>();
        jobIds.addAll(expectedJobIds);
        jobIds.addAll(extraneousJobIds);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobIds(jobIds);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(expectedJobIds).contains(job.getId());
            assertThat(extraneousJobIds).doesNotContain(job.getId());
        }
    }

    @Test
    void findJobsBySingleKey() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> jobKeys = Arrays.asList("job_key-1");

        long expected = created.stream()
            .filter(job -> jobKeys.contains(job.getJobKey()))
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(jobKeys).contains(job.getJobKey());
        }
    }

    @Test
    void findJobsByMultipleKeys() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> jobKeys = Arrays.asList("job_key-1", "job_key-3");

        long expected = created.stream()
            .filter(job -> jobKeys.contains(job.getJobKey()))
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(jobKeys).contains(job.getJobKey());
        }
    }

    @Test
    void findJobsByMultipleKeysWithExtraneousKeys() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> expectedKeys = Arrays.asList("job_key-1", "job_key-3");
        List<String> extraneousKeys = Arrays.asList("job_key-4", "job_key-6");

        long expected = created.stream()
            .filter(job -> expectedKeys.contains(job.getJobKey()))
            .count();

        assertThat(expected).isPositive();

        List<String> jobKeys = new LinkedList<>();
        jobKeys.addAll(expectedKeys);
        jobKeys.addAll(extraneousKeys);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(jobKeys).contains(job.getJobKey());
            assertThat(extraneousKeys).doesNotContain(job.getJobKey());
        }
    }

    @Test
    void findJobsBySingleJobState() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<JobState> jobStates = Arrays.asList(JobState.RUNNING);

        long expected = created.stream()
            .filter(job -> jobStates.contains(job.getState()))
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobStates(jobStates);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(jobStates).contains(job.getState());
        }
    }

    @Test
    void findJobsByMultipleJobStates() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<JobState> jobStates = Arrays.asList(JobState.QUEUED, JobState.FINISHED);

        long expected = created.stream()
            .filter(job -> jobStates.contains(job.getState()))
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobStates(jobStates);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(jobStates).contains(job.getState());
        }
    }

    @Test
    void findJobsByMultipleJobStatesWithExtraneousStates() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING, JobState.FINISHED);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<JobState> expectedStates = Arrays.asList(JobState.QUEUED, JobState.FINISHED);
        List<JobState> extraneousStates = Arrays.asList(JobState.FAILED, JobState.ABORTED);

        long expected = created.stream()
            .filter(job -> expectedStates.contains(job.getState()))
            .count();

        assertThat(expected).isPositive();

        List<JobState> jobStates = new LinkedList<>();
        jobStates.addAll(expectedStates);
        jobStates.addAll(extraneousStates);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobStates(jobStates);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(expectedStates).contains(job.getState());
            assertThat(extraneousStates).doesNotContain(job.getState());
        }
    }

    @Test
    void findJobsBySingleOwnerId() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> ownerIds = Arrays.asList(owner1.getId());

        long expected = created.stream()
            .filter(j -> j.getContextOwner() != null && ownerIds.contains(j.getContextOwner().getId()))
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(job.getContextOwner()).isNotNull();
            assertThat(ownerIds).contains(job.getContextOwner().getId());
        }
    }

    @Test
    void findJobsByMultipleOwnerIds() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> ownerIds = Arrays.asList(owner1.getId(), owner3.getId());

        long expected = created.stream()
            .filter(j -> j.getContextOwner() != null && ownerIds.contains(j.getContextOwner().getId()))
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(job.getContextOwner()).isNotNull();
            assertThat(ownerIds).contains(job.getContextOwner().getId());
        }
    }

    @Test
    void findJobsByMultipleOwnerIdsWithExtraneousKeys() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> expectedKeys = Arrays.asList(owner1.getId(), owner3.getId());
        List<String> extraneousKeys = Arrays.asList("extra_key-1", "extra_key-2");

        long expected = created.stream()
            .filter(j -> j.getContextOwner() != null && expectedKeys.contains(j.getContextOwner().getId()))
            .count();

        assertThat(expected).isPositive();

        List<String> ownerIds = new LinkedList<>();
        ownerIds.addAll(expectedKeys);
        ownerIds.addAll(extraneousKeys);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(job.getContextOwner()).isNotNull();

            assertThat(expectedKeys).contains(job.getContextOwner().getId());
            assertThat(extraneousKeys).doesNotContain(job.getContextOwner().getId());
        }
    }

    @Test
    void findJobsByNullOwnerId() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> ownerIds = new LinkedList<>();
        ownerIds.add(null);

        long expected = created.stream()
            .filter(job -> job.getContextOwner() == null)
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(job.getContextOwner()).isNull();
        }
    }

    @Test
    void findJobsByMixedOwnerIds() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> ownerIds = new LinkedList<>();
        ownerIds.add(null);
        ownerIds.add(owner2.getId());

        long expected = created.stream()
            .filter(j -> j.getContextOwner() == null || ownerIds.contains(j.getContextOwner().getId()))
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(job.getContextOwner() == null || ownerIds.contains(job.getContextOwner().getId())).isTrue();
        }
    }

    @Test
    void findJobsByLastUpdateTimeBeforeDate() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Date now = new Date();

        long expected = created.stream()
            .filter(job -> now.compareTo(job.getUpdated()) >= 0)
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setEndDate(now);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(now.compareTo(job.getUpdated())).isNotNegative();
        }
    }

    @Test
    void findJobsByLastUpdateTimeAfterDate() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Date now = new Date();

        long expected = created.stream()
            .filter(job -> now.compareTo(job.getUpdated()) <= 0)
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setStartDate(now);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(now.compareTo(job.getUpdated())).isNotPositive();
        }
    }

    @Test
    void findJobsByLastUpdateTimeInRange() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Date start = Util.addDaysToDt(-1);
        Date end = Util.addDaysToDt(1);

        long expected = created.stream()
            .filter(job -> start.compareTo(job.getUpdated()) <= 0 && end.compareTo(job.getUpdated()) >= 0)
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setStartDate(start)
            .setEndDate(end);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(start.compareTo(job.getUpdated())).isNotPositive();
            assertThat(end.compareTo(job.getUpdated())).isNotNegative();
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("jobQueryGenericStringInputProvider")
    void findJobsByPrincipal(Collection<String> create, Collection<String> query) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING, JobState.FINISHED);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, create, null, null);

        List<String> expected = new LinkedList<>(query);
        expected.retainAll(create);

        long expectedCount = created.stream()
            .filter(job -> expected.contains(job.getPrincipalName()))
            .count();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setPrincipalNames(query);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expectedCount);

        for (AsyncJobStatus job : fetched) {
            assertThat(expected).contains(job.getPrincipalName());
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("jobQueryGenericStringInputProvider")
    void findJobsByOrigin(Collection<String> create, Collection<String> query) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING, JobState.FINISHED);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, create, null);

        List<String> expected = new LinkedList<>(query);
        expected.retainAll(create);

        long expectedCount = created.stream()
            .filter(job -> expected.contains(job.getOrigin()))
            .count();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOrigins(query);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expectedCount);

        for (AsyncJobStatus job : fetched) {
            assertThat(expected).contains(job.getOrigin());
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("jobQueryGenericStringInputProvider")
    void findJobsByExecutor(Collection<String> create, Collection<String> query) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING, JobState.FINISHED);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, create);

        List<String> expected = new LinkedList<>(query);
        expected.retainAll(create);

        long expectedCount = created.stream()
            .filter(job -> expected.contains(job.getExecutor()))
            .count();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setExecutors(query);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expectedCount);

        for (AsyncJobStatus job : fetched) {
            assertThat(expected).contains(job.getExecutor());
        }
    }

    @Test
    void findJobsWithOffset() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        int offset = created.size() / 2;
        long expected = created.size() - offset;

        assertThat(offset).isPositive();
        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOffset(offset);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);
        List<AsyncJobStatus> allJobs = this.asyncJobCurator.findJobs(null);

        assertThat(fetched).isNotNull();
        assertThat(allJobs).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);
        assertThat(allJobs).hasSize(created.size());

        // Impl note: we can't reasonably verify the returned jobs here, since we don't have a
        // defined order. However, since we can check that both queries return the expected number,
        // we can make a reasonable assumption that it properly offset the query.
    }

    @Test
    void findJobsWithLimit() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        int limit = created.size() / 2;
        long expected = limit;

        assertThat(limit).isPositive();
        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setLimit(limit);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);
        List<AsyncJobStatus> allJobs = this.asyncJobCurator.findJobs(null);

        assertThat(fetched).isNotNull();
        assertThat(allJobs).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);
        assertThat(allJobs).hasSize(created.size());

        // Impl note: we can't reasonably verify the returned jobs here, since we don't have a
        // defined order. However, since we can check that both queries return the expected number,
        // we can make a reasonable assumption that it properly limited the query.
    }

    @Test
    void findJobsWithSingleAscendingOrder() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOrder(Arrays.asList(new AsyncJobStatusQueryArguments.Order("id", false)));

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();

        // Verify that each entry's ID is greater than or equal to the previous'
        String lastId = null;
        for (AsyncJobStatus status : fetched) {
            if (lastId != null) {
                assertThat(status.getId()).isGreaterThanOrEqualTo(lastId);
            }

            lastId = status.getId();
        }
    }

    @Test
    void findJobsWithSingleDescendingOrder() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOrder(Arrays.asList(new AsyncJobStatusQueryArguments.Order("id", true)));

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();

        // Verify that each entry's ID is less than or equal to the previous'
        String lastId = null;
        for (AsyncJobStatus status : fetched) {
            if (lastId != null) {
                assertThat(status.getId()).isLessThanOrEqualTo(lastId);
            }

            lastId = status.getId();
        }
    }

    @Test
    void findJobsWithMultipleMixedOrders() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<AsyncJobStatusQueryArguments.Order> order = Arrays.asList(
            new AsyncJobStatusQueryArguments.Order("jobKey", false),
            new AsyncJobStatusQueryArguments.Order("id", true));

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOrder(order);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();

        // Verify that each entry's values are appropriately ordered
        String lastKey = null;
        String lastId = null;

        for (AsyncJobStatus status : fetched) {
            if (lastKey != null) {
                assertThat(status.getJobKey()).isGreaterThanOrEqualTo(lastKey);

                if (lastKey.equals(status.getJobKey())) {
                    assertThat(status.getId()).isLessThanOrEqualTo(lastId);
                }
            }

            lastId = status.getId();
            lastKey = status.getJobKey();
        }
    }

    @Test
    void findJobsWithInvalidOrderKey() {
        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOrder(Arrays.asList(new AsyncJobStatusQueryArguments.Order("bad_key", true)));

        assertThatExceptionOfType(InvalidOrderKeyException.class).isThrownBy(() -> this.asyncJobCurator.findJobs(queryArgs));
    }

    @Test
    void findJobsByMultipleParameters() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<Owner> owners = Arrays.asList(null, owner1, owner2);
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING,
            JobState.FAILED, JobState.FINISHED);
        List<String> principals = Arrays.asList("principal-1", "principal-2", "principal-3");
        List<String> origins = Arrays.asList("origin-1", "origin-2", "origin-3");
        List<String> executors = Arrays.asList("executor-1", "executor-2", "executor-3");

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners,
            principals, origins, executors);

        List<String> jobKeys = Arrays.asList("job_key-1");
        List<JobState> jobStates = Arrays.asList(JobState.QUEUED, JobState.RUNNING);
        List<String> ownerIds = Arrays.asList(owner2.getId());
        List<String> jobPrincipals = Arrays.asList("principal-2");
        List<String> jobOrigins = Arrays.asList("origin-3");
        List<String> jobExecutors = Arrays.asList("executor-1");
        Date start = Util.addDaysToDt(-1);
        Date end = Util.addDaysToDt(1);

        long expected = created.stream()
            .filter(job -> jobKeys.contains(job.getJobKey()))
            .filter(job -> jobStates.contains(job.getState()))
            .filter(j   -> j.getContextOwner() != null && ownerIds.contains(j.getContextOwner().getId()))
            .filter(job -> start.compareTo(job.getUpdated()) <= 0 && end.compareTo(job.getUpdated()) >= 0)
            .filter(job -> jobPrincipals.contains(job.getPrincipalName()))
            .filter(job -> jobOrigins.contains(job.getOrigin()))
            .filter(job -> jobExecutors.contains(job.getExecutor()))
            .count();

        assertThat(expected).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys)
            .setJobStates(jobStates)
            .setOwnerIds(ownerIds)
            .setPrincipalNames(jobPrincipals)
            .setOrigins(jobOrigins)
            .setExecutors(jobExecutors)
            .setStartDate(start)
            .setEndDate(end);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).size().isEqualTo(expected);

        for (AsyncJobStatus job : fetched) {
            assertThat(jobKeys).contains(job.getJobKey());
            assertThat(jobStates).contains(job.getState());
            assertThat(job.getContextOwner()).isNotNull();
            assertThat(ownerIds).contains(job.getContextOwner().getId());
            assertThat(start.compareTo(job.getUpdated())).isNotPositive();
            assertThat(end.compareTo(job.getUpdated())).isNotNegative();
            assertThat(jobPrincipals).contains(job.getPrincipalName());
            assertThat(jobOrigins).contains(job.getOrigin());
            assertThat(jobExecutors).contains(job.getExecutor());
        }
    }

    @Test
    void findJobsWithoutParameters() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments();
        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(queryArgs);

        assertThat(fetched).isNotNull();
        assertThat(fetched).hasSize(created.size());

        for (AsyncJobStatus job : fetched) {
            assertThat(created).contains(job);
        }
    }

    @Test
    void findJobsWithNullBuilder() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<AsyncJobStatus> fetched = this.asyncJobCurator.findJobs(null);

        assertThat(fetched).isNotNull();
        assertThat(fetched).hasSize(created.size());

        for (AsyncJobStatus job : fetched) {
            assertThat(created).contains(job);
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "1", "3" })
    void deleteJobsByJobIds(int count) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Set<AsyncJobStatus> expected = new Random().ints(Math.min(count, created.size()), 0, created.size())
            .mapToObj(i -> created.get(i))
            .collect(Collectors.toSet());

        List<String> jobIds = expected.stream()
            .map(job -> job.getId())
            .collect(Collectors.toList());

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobIds(jobIds);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(deleted).isEqualTo(expected.size());

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByIdsWithExtraneous() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Set<AsyncJobStatus> expected = new Random().ints(Math.min(3, created.size()), 0, created.size())
            .mapToObj(i -> created.get(i))
            .collect(Collectors.toSet());

        List<String> expectedJobIds = expected.stream()
            .map(job -> job.getId())
            .collect(Collectors.toList());

        List<String> extraneousJobIds = Arrays.asList("extra_id-1", "extra_id-2", "extra_id-3");

        List<String> jobIds = new LinkedList<>();
        jobIds.addAll(expectedJobIds);
        jobIds.addAll(extraneousJobIds);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobIds(jobIds);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(deleted).isEqualTo(expected.size());

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsBySingleKey() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> jobKeys = Arrays.asList("job_key-1");

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> jobKeys.contains(job.getJobKey()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByMultipleKeys() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> jobKeys = Arrays.asList("job_key-1", "job_key-3");

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> jobKeys.contains(job.getJobKey()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByMultipleKeysWithExtraneousKeys() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> expectedKeys = Arrays.asList("job_key-1", "job_key-3");
        List<String> extraneousKeys = Arrays.asList("job_key-4", "job_key-6");

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> expectedKeys.contains(job.getJobKey()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        List<String> jobKeys = new LinkedList<>();
        jobKeys.addAll(expectedKeys);
        jobKeys.addAll(extraneousKeys);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsBySingleJobState() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<JobState> jobStates = Arrays.asList(JobState.RUNNING);

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> jobStates.contains(job.getState()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobStates(jobStates);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByMultipleJobStates() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<JobState> jobStates = Arrays.asList(JobState.QUEUED, JobState.FINISHED);

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> jobStates.contains(job.getState()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobStates(jobStates);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByMultipleJobStatesWithExtraneousStates() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING, JobState.FINISHED);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<JobState> expectedStates = Arrays.asList(JobState.QUEUED, JobState.FINISHED);
        List<JobState> extraneousStates = Arrays.asList(JobState.FAILED, JobState.ABORTED);

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> expectedStates.contains(job.getState()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        List<JobState> jobStates = new LinkedList<>();
        jobStates.addAll(expectedStates);
        jobStates.addAll(extraneousStates);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobStates(jobStates);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsBySingleOwnerId() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> ownerIds = Arrays.asList(owner1.getId());

        List<AsyncJobStatus> expected = created.stream()
            .filter(j -> j.getContextOwner() != null && ownerIds.contains(j.getContextOwner().getId()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByMultipleOwnerIds() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> ownerIds = Arrays.asList(owner1.getId(), owner3.getId());

        List<AsyncJobStatus> expected = created.stream()
            .filter(j -> j.getContextOwner() != null && ownerIds.contains(j.getContextOwner().getId()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByMultipleOwnerIdsWithExtraneousKeys() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> expectedKeys = Arrays.asList(owner1.getId(), owner3.getId());
        List<String> extraneousKeys = Arrays.asList("extra_key-1", "extra_key-2");

        List<AsyncJobStatus> expected = created.stream()
            .filter(j -> j.getContextOwner() != null && expectedKeys.contains(j.getContextOwner().getId()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        List<String> ownerIds = new LinkedList<>();
        ownerIds.addAll(expectedKeys);
        ownerIds.addAll(extraneousKeys);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByNullOwnerId() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> ownerIds = new LinkedList<>();
        ownerIds.add(null);

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> job.getContextOwner() == null)
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByMixedOwnerIds() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();
        Owner owner3 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, owner1, owner2, owner3);

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        List<String> ownerIds = new LinkedList<>();
        ownerIds.add(null);
        ownerIds.add(owner2.getId());

        List<AsyncJobStatus> expected = created.stream()
            .filter(j -> j.getContextOwner() == null || ownerIds.contains(j.getContextOwner().getId()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(ownerIds);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByLastUpdateTimeBeforeDate() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Date now = new Date();

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> now.compareTo(job.getUpdated()) >= 0)
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setEndDate(now);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByLastUpdateTimeAfterDate() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Date now = new Date();

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> now.compareTo(job.getUpdated()) <= 0)
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setStartDate(now);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByLastUpdateTimeInRange() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        Date start = Util.addDaysToDt(-1);
        Date end = Util.addDaysToDt(1);

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> start.compareTo(job.getUpdated()) <= 0 && end.compareTo(job.getUpdated()) >= 0)
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setStartDate(start)
            .setEndDate(end);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("jobQueryGenericStringInputProvider")
    void deleteJobsByPrincipal(Collection<String> create, Collection<String> query) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING, JobState.FINISHED);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, create, null, null);

        List<String> expected = new LinkedList<>(query);
        expected.retainAll(create);

        List<AsyncJobStatus> toDelete = created.stream()
            .filter(job -> expected.contains(job.getPrincipalName()))
            .collect(Collectors.toList());

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setPrincipalNames(query);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(deleted).isEqualTo(toDelete.size());

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - toDelete.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(toDelete).doesNotContain(job);
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("jobQueryGenericStringInputProvider")
    void deleteJobsByOrigin(Collection<String> create, Collection<String> query) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING, JobState.FINISHED);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, create, null);

        List<String> expected = new LinkedList<>(query);
        expected.retainAll(create);

        List<AsyncJobStatus> toDelete = created.stream()
            .filter(job -> expected.contains(job.getOrigin()))
            .collect(Collectors.toList());

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOrigins(query);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(deleted).isEqualTo(toDelete.size());

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - toDelete.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(toDelete).doesNotContain(job);
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("jobQueryGenericStringInputProvider")
    void deleteJobsByExecutor(Collection<String> create, Collection<String> query) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING, JobState.FINISHED);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, create);

        List<String> expected = new LinkedList<>(query);
        expected.retainAll(create);

        List<AsyncJobStatus> toDelete = created.stream()
            .filter(job -> expected.contains(job.getExecutor()))
            .collect(Collectors.toList());

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setExecutors(query);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(deleted).isEqualTo(toDelete.size());

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - toDelete.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(toDelete).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsByMultipleParameters() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<Owner> owners = Arrays.asList(null, owner1, owner2);
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING,
            JobState.FAILED, JobState.FINISHED);
        List<String> principals = Arrays.asList("principal-1", "principal-2", "principal-3");
        List<String> origins = Arrays.asList("origin-1", "origin-2", "origin-3");
        List<String> executors = Arrays.asList("executor-1", "executor-2", "executor-3");

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners,
            principals, origins, executors);

        List<String> jobKeys = Arrays.asList("job_key-1");
        List<JobState> jobStates = Arrays.asList(JobState.QUEUED, JobState.RUNNING);
        List<String> ownerIds = Arrays.asList(owner2.getId());
        List<String> jobPrincipals = Arrays.asList("principal-2");
        List<String> jobOrigins = Arrays.asList("origin-3");
        List<String> jobExecutors = Arrays.asList("executor-1");
        Date start = Util.addDaysToDt(-1);
        Date end = Util.addDaysToDt(1);

        List<AsyncJobStatus> expected = created.stream()
            .filter(job -> jobKeys.contains(job.getJobKey()))
            .filter(job -> jobStates.contains(job.getState()))
            .filter(job -> job.getContextOwner() != null && ownerIds.contains(job.getContextOwner().getId()))
            .filter(job -> start.compareTo(job.getUpdated()) <= 0 && end.compareTo(job.getUpdated()) >= 0)
            .filter(job -> jobPrincipals.contains(job.getPrincipalName()))
            .filter(job -> jobOrigins.contains(job.getOrigin()))
            .filter(job -> jobExecutors.contains(job.getExecutor()))
            .collect(Collectors.toList());

        assertThat(expected.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys)
            .setJobStates(jobStates)
            .setOwnerIds(ownerIds)
            .setPrincipalNames(jobPrincipals)
            .setOrigins(jobOrigins)
            .setExecutors(jobExecutors)
            .setStartDate(start)
            .setEndDate(end);

        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);
        assertThat(expected).hasSize(deleted);

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size() - expected.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
            assertThat(expected).doesNotContain(job);
        }
    }

    @Test
    void deleteJobsWithoutParameters() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments();
        int deleted = this.asyncJobCurator.deleteJobs(queryArgs);

        // The sanity check should cause this to delete nothing.
        assertThat(deleted).isZero();

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
        }
    }

    @Test
    void deleteJobsWithNullBuilder() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);

        int deleted = this.asyncJobCurator.deleteJobs(null);

        // The sanity check should cause this to delete nothing.
        assertThat(deleted).isZero();

        List<AsyncJobStatus> remaining = this.asyncJobCurator.listAll();
        assertThat(remaining).hasSize(created.size());

        for (AsyncJobStatus job : remaining) {
            assertThat(created).contains(job);
        }
    }

    /**
     * Validates the job states by checking that the jobs in the provided map have been updated to the
     * specified job state if the job's ID is in the provided collection of expected job IDs. If the
     * job ID is not in the expected job IDs collection, it is expected to be unchanged.
     *
     * @param jobMap
     *  a mapping of jobs to validate
     *
     * @param expectedJobIds
     *  a collection of IDs representing jobs which should have been updated to the specified job state
     *
     * @param updatedState
     *  the job state updated jobs are expected to be using
     */
    private void validateJobStates(Map<String, AsyncJobStatus> jobMap, Collection<String> expectedJobIds,
        JobState updatedState) {

        this.asyncJobCurator.flush();
        this.asyncJobCurator.clear();

        for (AsyncJobStatus existing : jobMap.values()) {
            AsyncJobStatus refreshed = this.asyncJobCurator.get(existing.getId());
            assertThat(refreshed).isNotNull();

            if (expectedJobIds.contains(existing.getId())) {
                assertThat(refreshed.getPreviousState()).isEqualTo(existing.getState());
                assertThat(refreshed.getState()).isEqualTo(updatedState);
            }
            else {
                assertThat(refreshed.getPreviousState()).isEqualTo(existing.getPreviousState());
                assertThat(refreshed.getState()).isEqualTo(existing.getState());
            }
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "1", "3" })
    void updateJobStateByJobIds(int count) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        Set<String> expectedJobIds = new Random().ints(Math.min(count, created.size()), 0, created.size())
            .mapToObj(i -> created.get(i))
            .map(job -> job.getId())
            .collect(Collectors.toSet());

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobIds(expectedJobIds);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByIdsWithExtraneous() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        Set<String> expectedJobIds = new Random().ints(Math.min(3, created.size()), 0, created.size())
            .mapToObj(i -> created.get(i))
            .map(job -> job.getId())
            .collect(Collectors.toSet());

        List<String> extraneousJobIds = Arrays.asList("extra_id-1", "extra_id-2", "extra_id-3");

        List<String> jobIds = new LinkedList<>();
        jobIds.addAll(expectedJobIds);
        jobIds.addAll(extraneousJobIds);

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobIds(jobIds);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateBySingleJobKey() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = Arrays.asList("job_key-1");
        List<String> extraneous = Arrays.asList();
        List<String> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getJobKey()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByMultipleJobKeys() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = Arrays.asList("job_key-1", "job_key-2");
        List<String> extraneous = Arrays.asList();
        List<String> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getJobKey()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByMultipleJobKeysWithExtraneousKeys() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = Arrays.asList("job_key-1", "job_key-3");
        List<String> extraneous = Arrays.asList("job_key-4", "job_key-6");
        List<String> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getJobKey()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateBySingleJobState() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<JobState> expected = Arrays.asList(JobState.CREATED);
        List<JobState> extraneous = Arrays.asList();
        List<JobState> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getState()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobStates(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByMultipleJobStates() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<JobState> expected = Arrays.asList(JobState.CREATED, JobState.RUNNING);
        List<JobState> extraneous = Arrays.asList();
        List<JobState> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getState()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobStates(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByMultipleJobStatesWithExtraneousStates() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<JobState> expected = Arrays.asList(JobState.CREATED, JobState.QUEUED);
        List<JobState> extraneous = Arrays.asList(JobState.SCHEDULED);
        List<JobState> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getState()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobStates(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByOwnerIds() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = Arrays.asList(owners.get(1).getId());
        List<String> extraneous = Arrays.asList();
        List<String> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getContextOwnerId()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByMultipleOwnerIds() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = Arrays.asList(owners.get(1).getId(), owners.get(3).getId());
        List<String> extraneous = Arrays.asList();
        List<String> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getContextOwnerId()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByMultipleOwnerIdsWithExtraneousOwners() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = Arrays.asList(owners.get(1).getId(), owners.get(3).getId());
        List<String> extraneous = Arrays.asList("ex_owner_id-1", "ex_owner_id-2");
        List<String> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getContextOwnerId()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByNullOwnerId() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = Arrays.asList((String) null);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getContextOwnerId()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(expected);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByMixedOwnerIds() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = Arrays.asList(null, owners.get(2).getId());
        List<String> extraneous = Arrays.asList();
        List<String> combined = new LinkedList<>();
        combined.addAll(expected);
        combined.addAll(extraneous);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getContextOwnerId()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOwnerIds(combined);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByLastUpdateTimeBeforeDate() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        Date now = new Date();

        List<String> expectedJobIds = created.stream()
            .filter(job -> now.compareTo(job.getUpdated()) >= 0)
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setEndDate(now);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByLastUpdateTimeAfterDate() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        Date now = new Date();

        List<String> expectedJobIds = created.stream()
            .filter(job -> now.compareTo(job.getUpdated()) <= 0)
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setStartDate(now);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByLastUpdateTimeInRange() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        Date start = Util.addDaysToDt(-1);
        Date end = Util.addDaysToDt(1);

        List<String> expectedJobIds = created.stream()
            .filter(job -> start.compareTo(job.getUpdated()) <= 0 && end.compareTo(job.getUpdated()) >= 0)
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setStartDate(start)
            .setEndDate(end);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("jobQueryGenericStringInputProvider")
    void updateJobStateByPrincipal(Collection<String> create, Collection<String> query) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, create, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = new LinkedList<>(query);
        expected.retainAll(create);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getPrincipalName()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setPrincipalNames(query);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("jobQueryGenericStringInputProvider")
    void updateJobStateByOrigin(Collection<String> create, Collection<String> query) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, create, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = new LinkedList<>(query);
        expected.retainAll(create);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getOrigin()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setOrigins(query);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("jobQueryGenericStringInputProvider")
    void updateJobStateByExecutor(Collection<String> create, Collection<String> query) {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<JobState> states = Arrays.asList(JobState.CREATED, JobState.QUEUED, JobState.RUNNING);
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, create);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> expected = new LinkedList<>(query);
        expected.retainAll(create);

        List<String> expectedJobIds = created.stream()
            .filter(job -> expected.contains(job.getExecutor()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setExecutors(query);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateByMultipleParameters() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();

        List<String> keys = Arrays.asList("job_key-1", "job_key-2", "job_key-3");
        List<Owner> owners = Arrays.asList(null, owner1, owner2);
        List<JobState> states = Arrays.asList(JobState.QUEUED, JobState.RUNNING,
            JobState.FAILED, JobState.FINISHED);
        List<String> principals = Arrays.asList("principal-1", "principal-2", "principal-3");
        List<String> origins = Arrays.asList("origin-1", "origin-2", "origin-3");
        List<String> executors = Arrays.asList("executor-1", "executor-2", "executor-3");

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners,
            principals, origins, executors);

        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        List<String> jobKeys = Arrays.asList("job_key-1");
        List<JobState> jobStates = Arrays.asList(JobState.QUEUED, JobState.RUNNING);
        List<String> ownerIds = Arrays.asList(owner2.getId());
        List<String> jobPrincipals = Arrays.asList("principal-2");
        List<String> jobOrigins = Arrays.asList("origin-3");
        List<String> jobExecutors = Arrays.asList("executor-1");
        Date start = Util.addDaysToDt(-1);
        Date end = Util.addDaysToDt(1);


        List<String> expectedJobIds = created.stream()
            .filter(job -> jobKeys.contains(job.getJobKey()))
            .filter(job -> jobStates.contains(job.getState()))
            .filter(job -> job.getContextOwner() != null && ownerIds.contains(job.getContextOwner().getId()))
            .filter(job -> start.compareTo(job.getUpdated()) <= 0 && end.compareTo(job.getUpdated()) >= 0)
            .filter(job -> jobPrincipals.contains(job.getPrincipalName()))
            .filter(job -> jobOrigins.contains(job.getOrigin()))
            .filter(job -> jobExecutors.contains(job.getExecutor()))
            .map(job -> job.getId())
            .collect(Collectors.toList());

        assertThat(expectedJobIds.size()).isPositive();

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments()
            .setJobKeys(jobKeys)
            .setJobStates(jobStates)
            .setOwnerIds(ownerIds)
            .setPrincipalNames(jobPrincipals)
            .setOrigins(jobOrigins)
            .setExecutors(jobExecutors)
            .setStartDate(start)
            .setEndDate(end);

        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isEqualTo(expectedJobIds.size());

        this.validateJobStates(jobMap, expectedJobIds, JobState.ABORTED);
    }

    @Test
    void updateJobStateWithoutParameters() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        AsyncJobStatusQueryArguments queryArgs = new AsyncJobStatusQueryArguments();

        // The sanity check should cause this to update nothing.
        int updated = this.asyncJobCurator.updateJobState(queryArgs, JobState.ABORTED);
        assertThat(updated).isZero();

        this.validateJobStates(jobMap, Arrays.asList(), JobState.ABORTED);
    }

    @Test
    void updateJobStateWithNullBuilder() {
        List<String> keys = Arrays.asList("job_key-1", "job_key-2");
        List<JobState> states = Arrays.asList(JobState.values());
        List<Owner> owners = Arrays.asList(null, this.createOwner(), this.createOwner());

        List<AsyncJobStatus> created = this.createJobsForQueryTests(keys, states, owners, null, null, null);
        Map<String, AsyncJobStatus> jobMap = new HashMap<>();
        for (AsyncJobStatus job : created) {
            jobMap.put(job.getId(), job);
        }

        // The sanity check should cause this to update nothing.
        int updated = this.asyncJobCurator.updateJobState(null, JobState.ABORTED);
        assertThat(updated).isZero();

        this.validateJobStates(jobMap, Arrays.asList(), JobState.ABORTED);
    }


}
