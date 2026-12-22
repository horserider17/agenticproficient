# Course offering enrollment slice

## Boundary and API

`controller.EnrollmentController` provides `POST /api/course/enroll`, `POST /api/course/drop`, `GET /api/course`, and `GET /api/course/{courseId}`. Enrollment and drop requests carry `courseId`, so the service applies the operation to the matching course. Unknown IDs return 404. `service.EnrollmentService` owns the business rules and `repository.InMemoryEnrollmentRepository` owns the in-memory collections.

The repository owns the configured course list and stores a separate insertion-ordered enrollment map and FIFO waitlist for each course ID. `model.Course`, `model.Student`, and `model.Enrollment` represent the course and domain state. A learner can appear at most once in a course's enrollment and waitlist. Capacity invariant holds independently for each course: `0 <= enrolled_count <= capacity`; available seats are derived. Add or adjust course capacities in the repository's default course list.

## Eligibility and promotion

Enrollment accepts the caller's boolean prerequisite result; false is rejected and never queued. New learners join behind any existing waitlist, even if a seat is already open. A drop request includes an eligibility snapshot keyed by waiting learner. Missing entries are ineligible, and the latest snapshot is retained for each waiter. Promotion scans FIFO order and tries to enroll the earliest eligible learner before removing them from the queue; if placement fails, they remain in place. If a new learner arrives while there is both a queue and an open seat, the service appends them and scans using the latest known eligibility. Ineligible learners remain waiting in their relative order.

Duplicate enrollment requests and drops of absent learners do not mutate state. Validation occurs before changes. The API reports the outcome explicitly.

## Concurrency and persistence

The service uses one lock per course around each check-and-update operation. This keeps enrollment and drop-plus-promotion atomic within a course while allowing different courses to proceed concurrently. State is in memory and lost on restart; these locks do not coordinate multiple processes. A persistent version should put drop plus promotion in one database transaction, enforce unique `(course, learner)` membership, and define consistent prerequisite checks during that transaction.

## Tradeoffs

Eligibility is caller supplied rather than a configurable policy engine or integration. Missing waiter statuses fail closed. Configured course IDs and capacities form a small in-memory catalog; the sample has no identity integration, audit trail, or persistence layer.
