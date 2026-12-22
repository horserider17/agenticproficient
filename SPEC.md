# Course Enrollment and Waitlist Specification

## Goal and scope

Implement one course-registration slice: enroll a learner in a configured course, drop an enrolled learner, and promote waitlisted learners when a seat becomes available. Each course has independent capacity, enrollment, and waitlist state. This is an in-memory Spring Boot service; it does not include a catalog UI, identity service, database, payments, or term management.

## Requirements

- Enroll only learners whose prerequisite check is true.
- Never enroll the same learner twice in one course or add them to that course's waitlist more than once.
- Enroll immediately when a seat is available and queue eligible learners when the course is full.
- Preserve FIFO order, while allowing an ineligible learner to remain queued and be skipped for promotion.
- On drop, free the learner's seat and promote the earliest eligible learner(s) until capacity is full or no eligible learner remains.
- Reject malformed, unknown-course, ineligible, duplicate, and repeated-drop requests with clear outcomes and without unintended state changes.
- Keep operations for one course consistent under concurrent requests; independent courses should not need to share a lock.

## Assumptions and policy

- Prerequisite status is supplied by the caller; there is no prerequisite catalog or external eligibility integration.
- `prerequisitesMet=false` on an enrollment request is rejected and never queued.
- A waitlisted learner's current eligibility is refreshed by the `eligibility` map on a successful drop request. A missing learner entry means ineligible (`false`). A request for a learner who is not enrolled does not refresh eligibility because the drop has no effect.
- An ineligible learner stays in their queue position. Promotion scans from the front, skips ineligible entries, and selects the earliest eligible learner. Thus FIFO applies among eligible waitlisted learners; the queue itself is not reordered.
- If a queue exists, a new eligible learner joins its tail even when a seat is open; the service scans the queue so earlier eligible learners retain priority.
- Course IDs and capacities are configured in `InMemoryEnrollmentRepository`; the sample configuration contains `CS101` and `CS102`.

## Service and API design

The active HTTP path is `EnrollmentController` -> `EnrollmentService` -> `InMemoryEnrollmentRepository`. `CourseEnrollmentService` is a separate service implementation added for a common enroll/drop transition experiment; the controller does not currently use it.

| Operation | Endpoint | Request fields | Result |
| --- | --- | --- | --- |
| Enroll | `POST /api/course/enroll` | `courseId`, `learnerId`, `prerequisitesMet` | Enrolled, waitlisted, duplicate, invalid, ineligible, or unknown-course result |
| Drop | `POST /api/course/drop` | `courseId`, `learnerId`, `eligibility` (learner ID to boolean) | Dropped, dropped-and-promoted, not-enrolled, invalid, or unknown-course result |
| List course state | `GET /api/course` | - | Summaries for configured courses |
| Read course state | `GET /api/course/{courseId}` | - | One course summary or 404 |

Request records use Jakarta validation annotations. Enrollment/drop outcomes map to HTTP status codes in the controller: validation errors 400, unknown course 404, failed prerequisites 422, duplicate enrollment/waitlist membership or dropping a non-enrolled learner 409, and successful state changes 200.

The repository uses insertion-ordered maps keyed by course ID for enrollments and lists for each FIFO waitlist. `Student` contains the prerequisite status used during promotion. The summary reports course ID, capacity, remaining seats, enrolled learner IDs, and waitlisted learner IDs.

## Invariants and concurrency

- For every course, `0 <= enrolledCount <= capacity`.
- A learner ID occurs at most once across that course's enrolled and waitlisted state.
- Promotion adds a learner to enrollment before removing their waitlist entry; a failed placement leaves the entry queued.
- Enrollment check-and-update and drop-plus-promotion execute while holding the lock for that course. Summary reads use the same course lock. Other course IDs use different locks.
- The repository is in memory. State is lost on restart, and Java locks coordinate only threads in this application process. A database-backed version would need a transaction spanning drop/promotion and a uniqueness constraint for course/learner membership.

## Implementation phases

1. **Inspect the starter and define the slice.** Reviewed the Spring Boot structure, current request/response models, repository, controller, and test conventions. Kept the work to course enrollment, drop, and waitlist promotion.
2. **Model course-specific state.** Configured multiple sample courses and keyed enrolled records and FIFO waitlists by `courseId`, so capacity and queue state are independent per course.
3. **Implement business transitions.** Added prerequisite validation, duplicate checks, course-specific capacity checks, queue insertion, drop handling, and promotion of the earliest eligible waiters. Per-course synchronization protects each state transition.
4. **Expose the HTTP API.** Added/used request validation and explicit result statuses for enrollment, drop, and course summaries.
5. **Verify edge cases and document decisions.** Added focused service tests for capacity, duplicates, FIFO/eligibility behavior, course isolation, drops, and concurrent enrollment. Reviewed the implementation and captured AI use separately in [AI-USE.md](AI-USE.md).

## Verification and run commands

From the project root:

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

Install JDK 17 or newer. Maven Wrapper downloads Maven 3.10.3 from Maven Central the first time it runs, so Maven does not need to be installed separately. The test suite includes `EnrollmentServiceTest` and `CourseEnrollmentServiceTest`. Tests exercise the service logic; the controller endpoints can be checked while the application is running at `http://localhost:8080/api/course`.

## Limitations and follow-up risks

- The caller supplies prerequisite results and the drop-time eligibility map; this prototype does not authenticate the caller or validate those facts independently.
- Two service beans contain similar transition logic. Only `EnrollmentService` is wired into the controller. Consolidating or removing the unused `CourseEnrollmentService` would reduce duplication before extending the feature.
- In-memory state is not durable and is not shared across application instances.
- There is no queue cancellation operation or audit history.
