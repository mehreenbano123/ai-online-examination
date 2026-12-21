# AI-Based Online Examination System

Java 17 + Maven reference implementation for student registration, exam management, concurrent submissions, asynchronous evaluation and result generation.

## Build and tests

Requires JDK 17+ and Maven:
```bash
mvn --batch-mode clean verify
```

JUnit reports are written to `target/surefire-reports/`.

## Concurrency demonstration

Run the focused test that registers 50 students through a four-thread pool:
```bash
mvn --batch-mode -Dtest=OnlineExamTest#concurrentRegistrationHandlesManyStudents test
```

The test asserts all 50 unique registrations complete. `simultaneousDuplicateSubmissionsAcceptOnlyOne` verifies that racing submissions reserve a student's exam attempt exactly once.

## CI and assignment report

The GitHub Actions workflow is `.github/workflows/ci.yml`; it builds and tests pushes to `main`, `develop`, and `feature/**`, and pull requests to `main` or `develop`. Push this project to a GitHub repository to obtain the live Actions run and screenshot. See [docs/assignment-report.md](docs/assignment-report.md) for design, TDD evidence, code-quality notes and submission steps.

This is an educational in-memory reference implementation. A production deployment should use a persistent database with a unique constraint on `(exam_id, student_id)`, authenticated users, server-trusted timestamps, durable queueing, retry/dead-letter handling and transactional result persistence.
