package edu.institution.exam;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class StudentService implements AutoCloseable {
    private final StudentRepository repo;
    private final ExecutorService pool;

    public StudentService(StudentRepository repo, int threads) {
        if (threads < 1) {
            throw new IllegalArgumentException("Thread count must be positive");
        }
        this.repo = repo;
        this.pool = Executors.newFixedThreadPool(threads);
    }

    public CompletableFuture<Boolean> registerAsync(Student student) {
        return CompletableFuture.supplyAsync(() -> repo.register(student), pool);
    }

    public List<Boolean> registerAll(List<Student> students) {
        return students.stream()
                .map(this::registerAsync)
                .map(CompletableFuture::join)
                .toList();
    }

    @Override
    public void close() {
        pool.shutdown();
        try {
            if (!pool.awaitTermination(5, TimeUnit.SECONDS)) {
                pool.shutdownNow();
            }
        } catch (InterruptedException exception) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
