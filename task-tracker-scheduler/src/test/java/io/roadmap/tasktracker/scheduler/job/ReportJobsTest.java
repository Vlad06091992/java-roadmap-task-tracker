package io.roadmap.tasktracker.scheduler.job;

import io.roadmap.tasktracker.scheduler.client.BackendTaskClient;
import io.roadmap.tasktracker.scheduler.report.ReportGenerationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReportJobs pagination state machine (async, Awaitility-based)")
class ReportJobsTest {

    private static final int PAGE_SIZE = 20;

    @Mock
    private BackendTaskClient backendTaskClient;

    @Mock
    private ReportGenerationService reportGenerationService;

    private ReportJobs reportJobs;

    @BeforeEach
    void setUp() {
        reportJobs = new ReportJobs(backendTaskClient, reportGenerationService);
        // pageSize задаётся через @Value; в ручном создании нужно установить вручную
        org.springframework.test.util.ReflectionTestUtils.setField(reportJobs, "pageSize", PAGE_SIZE);
    }

    // --- planReportBatches: subscribe() на Mono.just/Mono.error выполняется синхронно,
    //     поэтому здесь Awaitility не нужен ---

    @Test
    @DisplayName("planReportBatches: positive user count enables generation")
    void planReportBatches_positiveCount_enablesGeneration() {
        when(backendTaskClient.getCount(anyString())).thenReturn(Mono.just(5L));

        reportJobs.planReportBatches();

        assertThat(reportJobs.preparationFailed).isFalse();
        assertThat(reportJobs.shouldGenerateReports).isTrue();
        verify(backendTaskClient).getCount(anyString());
    }

    @Test
    @DisplayName("planReportBatches: getCount error marks preparation as failed")
    void planReportBatches_countError_marksPreparationFailed() {
        when(backendTaskClient.getCount(anyString()))
                .thenReturn(Mono.error(new RuntimeException("backend down")));

        reportJobs.planReportBatches();

        assertThat(reportJobs.preparationFailed).isTrue();
        assertThat(reportJobs.shouldGenerateReports).isFalse();
    }

    @Test
    @DisplayName("planReportBatches: zero users disables generation")
    void planReportBatches_zeroCount_disablesGeneration() {
        when(backendTaskClient.getCount(anyString())).thenReturn(Mono.just(0L));

        reportJobs.planReportBatches();

        assertThat(reportJobs.preparationFailed).isFalse();
        assertThat(reportJobs.shouldGenerateReports).isFalse();
    }

    // --- generateNextReportBatch: Flux.interval асинхронен, ждём через Awaitility ---

    @Test
    @DisplayName("generateNextReportBatch: totalPages=1 generates exactly page 1 (first tick fires immediately)")
    void generateNextReportBatch_singlePage_generatesPageOne() {
        when(backendTaskClient.getCount(anyString())).thenReturn(Mono.just(5L));
        when(reportGenerationService.generateReportsForPage(anyString(), anyInt(), anyInt()))
                .thenReturn(Mono.empty());

        reportJobs.planReportBatches();
        reportJobs.generateNextReportBatch();

        ArgumentCaptor<String> dateCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Integer> pageCaptor = ArgumentCaptor.forClass(Integer.class);
        ArgumentCaptor<Integer> pageSizeCaptor = ArgumentCaptor.forClass(Integer.class);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(reportGenerationService, times(1))
                        .generateReportsForPage(dateCaptor.capture(), pageCaptor.capture(), pageSizeCaptor.capture())
        );

        assertThat(pageCaptor.getValue()).isEqualTo(1);
        assertThat(pageSizeCaptor.getValue()).isEqualTo(PAGE_SIZE);
    }

    @Test
    @DisplayName("generateNextReportBatch: totalPages=2 generates page 1 then page 2 (second tick after 3 min — slow, marked @Disabled)")
    @org.junit.jupiter.api.Disabled("Flux.interval uses hardcoded Duration.ofMinutes(3); second tick takes 3 real minutes")
    void generateNextReportBatch_twoPages_generatesPagesOneAndTwo() {
        when(backendTaskClient.getCount(anyString())).thenReturn(Mono.just(40L));
        when(reportGenerationService.generateReportsForPage(anyString(), anyInt(), anyInt()))
                .thenReturn(Mono.empty());

        reportJobs.planReportBatches();
        reportJobs.generateNextReportBatch();

        ArgumentCaptor<Integer> pageCaptor = ArgumentCaptor.forClass(Integer.class);
        await().atMost(Duration.ofMinutes(5)).untilAsserted(() ->
                verify(reportGenerationService, times(2))
                        .generateReportsForPage(anyString(), pageCaptor.capture(), anyInt())
        );
        assertThat(pageCaptor.getAllValues()).containsExactly(1, 2);
    }

    @Test
    @DisplayName("generateNextReportBatch: before preparation totalPages=0 -> take(0) -> no generation calls")
    void generateNextReportBatch_beforePreparation_noCalls() {
        reportJobs.generateNextReportBatch();

        // take(totalPages=0) completes immediately without emitting -> no calls.
        verify(reportGenerationService, never())
                .generateReportsForPage(anyString(), anyInt(), anyInt());
        verify(backendTaskClient, never()).getCount(anyString());
    }
}