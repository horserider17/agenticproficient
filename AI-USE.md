# AI assistance record

## Prompt and response summary

Prompt used: “Implement enrollment, dropping, and FIFO waitlist promotion for one course offering. State prerequisite and waitlist assumptions, add focused tests, and document design, run instructions, AI use, and risks.” The user then steered the implementation to Java Spring Boot and later requested independent enrollment and waitlists for multiple course IDs.

AI response summary: use explicit result statuses, validate before mutation, serialize state transitions, retain ineligible waiters while scanning for the earliest eligible learner, and test capacity, duplicates, prerequisites, promotion, invalid drops, and concurrency. For multiple courses, key repository collections by course ID and pass the course ID through requests and lookups.

## Review and disposition

- Accepted the bounded service boundary and explicit result statuses, implemented in `EnrollmentService` and `EnrollmentController`.
- Accepted retaining ineligible waiters while scanning; documented in `DESIGN.md` and tested in `EnrollmentServiceTest`.
- Used caller-provided drop eligibility snapshots; missing entries fail closed.
- Refactored into `controller`, `service`, `model`, `repository`, and `config` packages, using collection-based in-memory storage.
- At the user's direction, configured multiple courses by ID and separated each course's enrollments and FIFO waitlist in the repository.
- Removed Spring configuration files at the user's direction; course definitions and capacities now live in the in-memory repository setup.
- Replaced the service-wide monitor with per-course locks at the user's direction, preserving atomic capacity checks and promotion while allowing unrelated courses to proceed concurrently.
- Reverted lock placement at the user's direction: enrollment, drop/promotion, and summary methods each now wrap their own operation in a per-course synchronized block. The actual collection insertion helper is named `tryAddToEnrolled`.
- Added a separate `CourseEnrollmentService` at the user's direction with a common `updateEnrollment` method for enroll/drop transitions. The existing `EnrollmentService` and controller flow remain intact.
- Added queue priority for new enrollment requests and retained the latest eligibility status per waiter, so an open seat is offered through the existing queue before a new learner can take it directly.
- Reviewed the code against per-course capacity and uniqueness invariants; verified with unit tests and live HTTP requests to two configured courses.

## Verification evidence

`mvn clean test` passes 11 tests covering available and full capacity, duplicates, FIFO promotion around ineligible learners, prerequisite failure, open-seat behavior, new-learner queue priority, invalid/repeated drops, course isolation, unknown course IDs, and concurrent enrollment. `mvn spring-boot:run` started successfully; HTTP requests enrolled the same learner ID independently in `CS101` and `CS102`, and each course summary showed its own enrollment.
