# Limitations and follow-up risks

- **No persistence.** All state is lost when the process exits.
- **Single instance only.** `synchronized` does not coordinate multiple JVMs.
- **Eligibility is outside the lock.** The directory can change while an operation runs, so a learner could be promoted just as their prerequisite is revoked.
- **Already-enrolled learners are not re-checked.** Revoking a prerequisite does not remove anyone from the course.
- **No automatic promotion on eligibility change.** A seat can sit open until the next accepted enrollment, drop or `fillOpenSeats()`.
- **Rejected requests do not trigger promotion.** A waiting learner who re-sends an enrollment gets `ALREADY_WAITLISTED`, even if a seat is open and they are eligible again.
- **Ineligible learners are never expired** from the waitlist.
- **Drops depend on learner records.** If a waiting candidate cannot be checked, drops of enrolled learners are refused (`UNAVAILABLE`). No retry, timeout or circuit breaker.
- **Observability is logging only.** No metrics, traces or durable audit trail.
- **Scalability.** One lock per offering; drop and snapshot grow with queue length (single rough measurement with 99,999 ineligible learners queued: drop about 8 ms, snapshot about 1 ms); the waitlist is unbounded.
- **Trust.** There is no authentication; any caller can drop any learner. No notifications.
- **CLI.** Learner and course IDs cannot contain spaces. Re-adding a learner replaces their courses. Log lines are printed to the same terminal.
- **Concurrency test is probabilistic.** Passing runs do not prove the absence of races.
