package uk.gov.hmcts.reform.sscs.jobscheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.time.ZonedDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.impl.matchers.GroupMatcher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.hmcts.reform.idam.client.IdamApi;
import uk.gov.hmcts.reform.sscs.jobscheduler.model.Job;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.JobExecutor;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.JobPayloadDeserializer;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.JobPayloadSerializer;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.JobRemover;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.JobScheduler;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.JobService;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.quartz.JobClassMapper;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.quartz.JobClassMapping;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.quartz.JobMapper;
import uk.gov.hmcts.reform.sscs.jobscheduler.services.quartz.JobMapping;

@SpringBootTest(classes = SpringBootContextRoot.class)
@ActiveProfiles("integration")
class ApplicationTest {

    @Autowired
    @Qualifier("scheduler")
    private Scheduler quartzScheduler;

    @Autowired
    private JobService jobService;

    @Autowired
    private JobScheduler jobScheduler;

    @Autowired
    private JobRemover jobRemover;

    @MockitoBean
    private IdamApi idamApi;

    @MockitoBean
    private JobPayloadSerializer<TestPayload> jobPayloadSerializer;

    @MockitoBean
    private JobPayloadDeserializer<TestPayload> jobPayloadDeserializer;

    @MockitoBean
    private JobExecutor<TestPayload> jobExecutor;

    @MockitoBean
    private JobClassMapper jobClassMapper;

    @MockitoBean
    private JobMapper jobMapper;

    private final TestPayload testPayload = new TestPayload();

    @BeforeEach
    void setUp() {

        jobService.start();

        try {
            quartzScheduler.clear();
        } catch (SchedulerException e) {
            throw new RuntimeException(e);
        }

        given(jobPayloadSerializer.serialize(testPayload)).willReturn("serialized-payload");
        given(jobPayloadDeserializer.deserialize("serialized-payload")).willReturn(testPayload);

        given(jobClassMapper.getJobMapping(TestPayload.class)).willReturn(new JobClassMapping<>(TestPayload.class, jobPayloadSerializer));
        given(jobMapper.getJobMapping(any())).willReturn(new JobMapping<>(x -> true, jobPayloadDeserializer, jobExecutor));
    }

    @Test
    void jobIsScheduledAndExecutesInTheFuture() {

        assertThat(getScheduledJobCount()).as("Job scheduler is empty at start").isEqualTo(0);

        String jobGroup = "test-job-group";
        String jobName = "test-job-name";

        Job<TestPayload> job = new Job<>(
            jobGroup,
            jobName,
            testPayload,
            ZonedDateTime.now().plusSeconds(2)
        );

        String jobId = jobScheduler.schedule(job);

        assertThat(jobId).isNotNull();

        assertThat(getScheduledJobCount()).as("Job was scheduled into Quartz").isEqualTo(1);

        // job is executed
        verify(jobExecutor, timeout(10000)).execute(
            eq(jobId),
            eq(jobGroup),
            eq(jobName),
            eq(testPayload)
        );
    }

    @Test
    void jobIsScheduledAndThenRemovedByGroup() {

        assertThat(getScheduledJobCount()).as("Job scheduler is empty at start").isEqualTo(0);

        String jobGroup = "test-job-group";
        String jobName = "test-job-name";

        Job<TestPayload> job1 = new Job<>(
            jobGroup,
            jobName,
            testPayload,
            ZonedDateTime.now().plusSeconds(2)
        );

        String jobId1 = jobScheduler.schedule(job1);

        assertThat(jobId1).isNotNull();

        Job<TestPayload> job2 = new Job<>(
            jobGroup,
            jobName,
            testPayload,
            ZonedDateTime.now().plusSeconds(2)
        );

        String jobId2 = jobScheduler.schedule(job2);

        assertThat(jobId2).isNotNull();

        assertThat(getScheduledJobCount()).as("Jobs were scheduled into Quartz").isEqualTo(2);

        jobRemover.removeGroup(jobGroup);

        assertThat(getScheduledJobCount()).as("Jobs were removed from Quartz after execution").isEqualTo(0);

        // jobs are /never/ executed
        verify(jobExecutor, after(10000).never()).execute(
            eq(jobId1),
            eq(jobGroup),
            eq(jobName),
            eq(testPayload)
        );

        verify(jobExecutor, after(10000).never()).execute(
            eq(jobId2),
            eq(jobGroup),
            eq(jobName),
            eq(testPayload)
        );
    }

    @Test
    void jobIsScheduledAndThenRemovedById() {

        assertThat(getScheduledJobCount()).as("Job scheduler is empty at start").isEqualTo(0);

        String jobGroup = "test-job-group";
        String jobName = "test-job-name";

        Job<TestPayload> job = new Job<>(
            jobGroup,
            jobName,
            testPayload,
            ZonedDateTime.now().plusSeconds(2)
        );

        String jobId = jobScheduler.schedule(job);

        assertThat(jobId).isNotNull();

        assertThat(getScheduledJobCount()).as("Job was scheduled into Quartz").isEqualTo(1);

        jobRemover.remove(jobId, jobGroup);

        assertThat(getScheduledJobCount()).as("Job was removed from Quartz after execution").isEqualTo(0);

        // job is /never/ executed
        verify(jobExecutor, after(10000).never()).execute(
            eq(jobId),
            eq(jobGroup),
            eq(jobName),
            eq(testPayload)
        );
    }

    int getScheduledJobCount() {

        try {

            return quartzScheduler
                .getJobKeys(GroupMatcher.anyGroup())
                .size();

        } catch (SchedulerException e) {
            throw new RuntimeException(e);
        }
    }

    private static class TestPayload {

    }

}