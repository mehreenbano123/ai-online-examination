package edu.institution.exam;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OnlineExamTest {
    private StudentRepository students;
    private ExamRepository exams;
    private ResultRepository results;
    private Clock clock;
    private Exam exam;

    @BeforeEach
    void setUp() {
        students = new StudentRepository();
        students.register(new Student("S1", "Ali", "ali@uni.edu"));
        students.register(new Student("S2", "Sara", "sara@uni.edu"));
        exam = new Exam(
                "E1",
                "Java",
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-31T23:59:59Z"),
                100);
        exams = new ExamRepository();
        exams.add(exam);
        results = new ResultRepository();
        clock = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC);
    }

    @Test
    void validSubmissionIsEvaluatedAsynchronouslyAndCreatesResult() throws Exception {
        AtomicReference<Thread> evaluatorThread = new AtomicReference<>();
        try (SubmissionService service = submissionService((answers, selectedExam) -> {
            evaluatorThread.set(Thread.currentThread());
            return 85;
        })) {
            ExamResult result = service.submit(submission("P1", "S1"))
                    .get(3, TimeUnit.SECONDS);

            assertEquals(85, result.marks());
            assertEquals(85.0, result.percentage());
            assertTrue(results.find("P1").isPresent());
            assertNotSame(Thread.currentThread(), evaluatorThread.get());
        }
    }

    @Test
    void duplicateSubmissionIsRejected() {
        try (SubmissionService service = submissionService((answers, selectedExam) -> 50)) {
            service.submit(submission("P2", "S1"));

            assertThrows(
                    IllegalStateException.class,
                    () -> service.submit(submission("P3", "S1")));
        }
    }

    @Test
    void simultaneousDuplicateSubmissionsAcceptOnlyOne() throws Exception {
        int participants = 8;
        ExecutorService submitters = Executors.newFixedThreadPool(participants);
        CountDownLatch ready = new CountDownLatch(participants);
        CountDownLatch start = new CountDownLatch(1);

        try (SubmissionService service = submissionService((answers, selectedExam) -> 50)) {
            List<Future<Boolean>> outcomes = java.util.stream.IntStream.range(0, participants)
                    .mapToObj(index -> submitters.submit(() -> {
                        ready.countDown();
                        start.await();
                        try {
                            service.submit(submission("RACE-" + index, "S1"));
                            return true;
                        } catch (IllegalStateException exception) {
                            return false;
                        }
                    }))
                    .toList();

            assertTrue(ready.await(3, TimeUnit.SECONDS));
            start.countDown();
            long accepted = outcomes.stream()
                    .filter(outcome -> {
                        try {
                            return outcome.get(3, TimeUnit.SECONDS);
                        } catch (Exception exception) {
                            throw new AssertionError(exception);
                        }
                    })
                    .count();

            assertEquals(1, accepted);
        } finally {
            submitters.shutdownNow();
        }
    }

    @Test
    void deadlineIsEnforced() {
        Clock late = Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);
        SubmissionService.Configuration configuration = configuration();
        try (SubmissionService service = new SubmissionService(
                exams, students, (answers, selectedExam) -> 50, results, late, configuration)) {
            Submission lateSubmission = new Submission(
                    "P4", "E1", "S1", Map.of("Q", "A"), late.instant());

            assertThrows(
                    IllegalStateException.class,
                    () -> service.submit(lateSubmission));
        }
    }

    @Test
    void submissionTimestampBeforeExamOpensIsRejected() {
        Submission earlySubmission = new Submission(
                "P-EARLY",
                "E1",
                "S1",
                Map.of("Q", "A"),
                Instant.parse("2026-11-30T23:59:59Z"));

        try (SubmissionService service = submissionService((answers, selectedExam) -> 50)) {
            assertThrows(
                    IllegalStateException.class,
                    () -> service.submit(earlySubmission));
        }
    }

    @Test
    void resultPercentageIsCalculatedCorrectly() {
        ExamResult result = new ExamResult("P5", "E1", "S1", 75, 100, clock.instant());

        assertEquals(75.0, result.percentage());
    }

    @Test
    void concurrentRegistrationHandlesManyStudents() {
        try (StudentService service = new StudentService(students, 4)) {
            List<Student> batch = java.util.stream.IntStream.range(0, 50)
                    .mapToObj(index -> new Student(
                            "BATCH-" + index,
                            "Student " + index,
                            "batch" + index + "@uni.edu"))
                    .toList();

            assertEquals(50, service.registerAll(batch).stream()
                    .filter(Boolean::booleanValue)
                    .count());
        }
    }

    @Test
    void duplicateRegistrationIsRejected() {
        try (StudentService service = new StudentService(students, 2)) {
            assertFalse(service.registerAsync(
                    new Student("S1", "Ali", "ali@uni.edu")).join());
        }
    }

    private SubmissionService submissionService(AnswerEvaluator evaluator) {
        return new SubmissionService(
                exams, students, evaluator, results, clock, configuration());
    }

    private SubmissionService.Configuration configuration() {
        return new SubmissionService.Configuration(10, 2, 2);
    }

    private Submission submission(String id, String studentId) {
        return new Submission(id, "E1", studentId, Map.of("Q1", "answer"), clock.instant());
    }
}
