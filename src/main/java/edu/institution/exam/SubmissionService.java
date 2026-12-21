package edu.institution.exam;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Producer-consumer pipeline with an atomic reservation per exam and student. */
public class SubmissionService implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(SubmissionService.class);

    private final ExamRepository exams;
    private final StudentRepository students;
    private final AnswerEvaluator evaluator;
    private final ResultRepository results;
    private final Clock clock;
    private final BlockingQueue<Job> queue;
    private final ConcurrentHashMap<String, CompletableFuture<ExamResult>> reservations =
            new ConcurrentHashMap<>();
    private final ExecutorService consumers;
    private final ExecutorService evaluators;
    private final Semaphore permits;
    private final AtomicBoolean running = new AtomicBoolean(true);

    public SubmissionService(
            ExamRepository exams,
            StudentRepository students,
            AnswerEvaluator evaluator,
            ResultRepository results,
            Clock clock,
            Configuration configuration) {
        this.exams = exams;
        this.students = students;
        this.evaluator = evaluator;
        this.results = results;
        this.clock = clock;
        this.queue = new ArrayBlockingQueue<>(configuration.queueCapacity());
        this.consumers = Executors.newFixedThreadPool(configuration.consumerCount());
        this.evaluators = Executors.newFixedThreadPool(configuration.maxEvaluations());
        this.permits = new Semaphore(configuration.maxEvaluations());

        for (int i = 0; i < configuration.consumerCount(); i++) {
            consumers.submit(this::consume);
        }
    }

    public synchronized CompletableFuture<ExamResult> submit(Submission submission) {
        if (!running.get()) {
            throw new IllegalStateException("Submission service is closed");
        }

        Exam exam = exams.find(submission.examId())
                .orElseThrow(() -> new IllegalStateException("Exam not found"));
        if (!students.exists(submission.studentId())) {
            throw new IllegalStateException("Student is not registered");
        }

        Instant now = clock.instant();
        if (!exam.accepts(now)
                || !exam.accepts(submission.submittedAt())
                || submission.submittedAt().isAfter(now)) {
            throw new IllegalStateException("Exam is not open or the deadline has passed");
        }

        String key = submission.examId() + ":" + submission.studentId();
        CompletableFuture<ExamResult> future = new CompletableFuture<>();
        if (reservations.putIfAbsent(key, future) != null) {
            throw new IllegalStateException("Duplicate submission");
        }
        if (!queue.offer(new Job(submission, exam, future))) {
            reservations.remove(key, future);
            throw new IllegalStateException("Submission queue is full");
        }

        LOG.info("Submission queued {}", submission.id());
        return future;
    }

    private void consume() {
        while (running.get() || !queue.isEmpty()) {
            try {
                Job job = queue.poll(200, TimeUnit.MILLISECONDS);
                if (job != null) {
                    CompletableFuture.supplyAsync(() -> evaluate(job), evaluators)
                            .whenComplete((result, failure) -> {
                                if (failure != null) {
                                    job.future().completeExceptionally(failure);
                                } else {
                                    job.future().complete(result);
                                }
                            });
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private ExamResult evaluate(Job job) {
        boolean acquired = false;
        try {
            permits.acquire();
            acquired = true;
            int marks = evaluator.evaluate(job.submission().answers(), job.exam());
            if (marks < 0 || marks > job.exam().maxMarks()) {
                throw new IllegalArgumentException("Evaluator marks are out of range");
            }

            ExamResult result = new ExamResult(
                    job.submission().id(),
                    job.exam().id(),
                    job.submission().studentId(),
                    marks,
                    job.exam().maxMarks(),
                    clock.instant());
            results.save(result);
            return result;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new CompletionException(exception);
        } catch (Exception exception) {
            throw new CompletionException(exception);
        } finally {
            if (acquired) {
                permits.release();
            }
        }
    }

    @Override
    public synchronized void close() {
        running.set(false);
        consumers.shutdown();
        try {
            if (!consumers.awaitTermination(5, TimeUnit.SECONDS)) {
                consumers.shutdownNow();
            }
            evaluators.shutdown();
            if (!evaluators.awaitTermination(10, TimeUnit.SECONDS)) {
                evaluators.shutdownNow();
            }
        } catch (InterruptedException exception) {
            consumers.shutdownNow();
            evaluators.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public record Configuration(int queueCapacity, int consumerCount, int maxEvaluations) {
        public Configuration {
            if (queueCapacity < 1 || consumerCount < 1 || maxEvaluations < 1) {
                throw new IllegalArgumentException("Pool sizes must be positive");
            }
        }
    }

    private record Job(
            Submission submission,
            Exam exam,
            CompletableFuture<ExamResult> future) {
    }
}
