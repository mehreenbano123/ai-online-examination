# Assignment report: AI-Based Online Examination System

## (a) System design and development

The Java 17 Maven project separates student management (`Student`, `StudentRepository`, `StudentService`), examination management (`Exam`, `ExamRepository`), submission processing (`Submission`, `SubmissionService`), answer evaluation (`AnswerEvaluator`) and result generation (`ExamResult`, `ResultRepository`). Services receive their dependencies through constructors, while records keep the core data models small and immutable.

## (b) Advanced concurrency and asynchronous programming

- `StudentService` uses a fixed `ExecutorService` and `CompletableFuture` for concurrent registrations.
- `SubmissionService.submit()` produces work for a bounded `ArrayBlockingQueue`; worker threads consume jobs and dispatch evaluation with `CompletableFuture.supplyAsync`.
- A `Semaphore` limits concurrent evaluations.
- `ConcurrentHashMap.putIfAbsent` atomically reserves each `(examId, studentId)` attempt. Concurrent duplicate requests cannot both enter the queue.
- Both the current server clock and the submitted timestamp must fall within the inclusive exam window; future-dated submissions are rejected.
- `SubmissionService.Configuration` validates queue and pool sizes.

The repositories are in-memory examples. A production system must make the uniqueness guarantee durable (for example, with a database unique constraint), use server-generated submission timestamps and persist results transactionally.

## (c) Developer testing, TDD and code quality

JUnit 5 tests cover valid asynchronous submission and result creation, sequential and simultaneous duplicate submissions, deadline enforcement, out-of-window timestamps, result percentage, concurrent registration and duplicate registration.

TDD evidence for the opening-time validation:
1. **Red:** `submissionTimestampBeforeExamOpensIsRejected` failed against the earlier deadline-only check: an early timestamp was queued.
2. **Green:** validate the supplied timestamp against the exam window and ensure it is not in the future.
3. **Refactor:** name the service configuration and split the validation/queue/evaluation flow into readable steps.

Validation completed locally: `mvn --batch-mode clean verify` passed all 8 tests with 0 failures/errors and packaged the JAR. The focused concurrent-registration command also passed (1 test, 0 failures/errors). JUnit XML and text reports are in `target/surefire-reports/`.

SonarQube for IDE analysis identified compressed/multiple declarations, an over-parameterized constructor, generic exceptions and interrupt handling issues in the service code. The services were reformatted, configuration was grouped into a validated record, submission failures now use `IllegalStateException`, and interruption restores the thread's interrupt flag. Re-run the IDE analysis after opening the project to confirm the current findings.

## (d) Build automation, CI/CD and version control

Maven `clean verify` compiles, tests and packages the application. `.github/workflows/ci.yml` runs the same command on pushes to `main`, `develop` and `feature/**`, and pull requests to `main` and `develop`. The workflow uploads Surefire reports as an Actions artifact.

No GitHub repository has been created or connected to this workspace yet, so a repository URL, remote Actions run, or pipeline screenshot cannot be supplied yet. To publish, create the public repository and run:

```bash
git init
git branch -M main
git add .
git commit -m "chore: initialize online examination Maven project"
git remote add origin https://github.com/YOUR-USERNAME/ai-online-examination.git
git push -u origin main
```

Use focused branches such as `feature/concurrent-registration` and meaningful commits. After pushing, open the repository's **Actions** tab, confirm the `Java Maven CI` run succeeds, and capture that page for the requested screenshot.

## Concurrent registration demonstration

Run:

```bash
mvn --batch-mode -Dtest=OnlineExamTest#concurrentRegistrationHandlesManyStudents test
```

This submits 50 unique student registrations to a four-thread pool and asserts that all 50 complete successfully. The Surefire report provides a text/XML record of the run.
