# Course registration service

One Spring Boot service for enrollment, dropping, and waitlist promotion across courses. State is in memory. The default courses and capacities (`CS101` with 2 seats, `CS102` with 3) are initialized in `InMemoryEnrollmentRepository`; add or change course definitions there.

## Requirements and run

Install JDK 17 or newer. Maven Wrapper downloads the configured Maven distribution on its first run, so a separate Maven installation is not required. From this directory in PowerShell:

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

The focused service tests include capacity, duplicates, prerequisite failure, FIFO promotion and queue priority, invalid and repeated drops, course isolation, and concurrent enrollment.

## API

`POST /api/course/enroll` with `{"courseId":"CS101","learnerId":"learner-1","prerequisitesMet":true}`.

`POST /api/course/drop` with `{"courseId":"CS101","learnerId":"learner-1","eligibility":{"learner-2":true}}`.

`GET /api/course` lists course summaries. `GET /api/course/CS101` returns one course's capacity, available seats, enrolled learners, and waitlist. Invalid input returns HTTP 400, unknown courses 404, prerequisite failure 422, duplicate or absent learners 409, and successful state changes 200. See [DESIGN.md](DESIGN.md) and [AI-USE.md](AI-USE.md).

## Limitations

The service is process-local and non-durable. Prerequisite checks and current waitlist eligibility are caller-provided; omitted eligibility values fail closed. A multi-instance deployment would need transactional persistence and durable uniqueness enforcement.
