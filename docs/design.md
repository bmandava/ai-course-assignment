# Design specification: course waitlist

## Service boundary
One `CourseOffering` object owns the seats and waitlist of one offering. It reads learner data through the `LearnerRecords` interface; `LearnerDirectory` is the in-memory implementation, standing in for an external system. `Main` is a thin CLI with no business rules.

## API

| Operation | Outcomes |
|---|---|
| `enroll(learnerId)` | `ENROLLED`, `WAITLISTED`, `ALREADY_ENROLLED`, `ALREADY_WAITLISTED`, `INELIGIBLE`, `UNKNOWN_LEARNER`, `INVALID_REQUEST`, `UNAVAILABLE` |
| `drop(learnerId)` | `DROPPED`, `REMOVED_FROM_WAITLIST`, `NOT_REGISTERED`, `UNKNOWN_LEARNER`, `INVALID_REQUEST`, `UNAVAILABLE` |
| `fillOpenSeats()` | list of promoted learners |
| `snapshot()` | capacity, enrolled, waitlist (immutable) |

`enroll` and `drop` return a `Result`: the status plus any learners promoted during the call. Expected business outcomes are values, not exceptions.

## Data
- `enrolled`: insertion-ordered set of learner IDs
- `waitlist`: insertion-ordered set of learner IDs; its order is the FIFO order
- `capacity`: fixed, at least 1

Sets rule out duplicate records and allow removal from the middle of the queue.

## Invariants
1. `enrolled.size() <= capacity`.
2. A learner is in at most one of `enrolled` and `waitlist`, at most once.
3. A learner is eligible at the moment they are enrolled, waitlisted or promoted.
4. A rejected or failed request changes nothing.
5. A new request never takes a seat ahead of an eligible waiting learner.

## Rules and assumptions
- **Prerequisite:** one completed course (`CS101`). Eligibility is checked on enrollment and again on promotion.
- **Ineligible at request time:** rejected, not waitlisted.
- **Eligibility lost while waiting:** the learner is skipped and keeps their position. They are reconsidered at every later promotion.
- **Open seats:** a seat stays open if nobody waiting is eligible. An eligible new learner may then take it.
- **Eligibility regained:** nothing notifies the service. Promotion happens on the next drop of an enrolled learner, the next accepted enrollment, or `fillOpenSeats()`.
- **Drop while waitlisted:** leaves the queue; nobody is promoted.
- **Rejoining:** a learner who drops and enrolls again goes to the back.

## Concurrency and persistence
All reads and changes of offering state are `synchronized` on the offering, so check-then-act sequences and drop-plus-promotion are atomic. State is in memory and lost on exit. This holds within one JVM only.

With a database, the equivalent is one transaction per operation that locks the offering row (`SELECT ... FOR UPDATE`), unique constraint on (offering, learner), and a sequence column for queue order.

## Failure handling
Every learner record needed by a request is read before any state changes. If a read fails, `enroll` and `drop` return `UNAVAILABLE`, `fillOpenSeats()` throws, and nothing changes. There is no automatic retry.

The consequence: if records cannot be read for a waiting learner who has to be checked, drops of enrolled learners are refused until the read succeeds. Consistency is chosen over availability. A learner whose record always fails would block such drops; removing them from the waitlist (`drop`) clears it, provided their existence can still be confirmed.

## Input validation
- Learner IDs, course IDs and the prerequisite must not be blank. Registration and configuration errors throw `IllegalArgumentException`.
- IDs are matched exactly: no trimming or case folding.
- The CLI rejects wrong argument counts and invalid capacity.

## Observability
Each `enroll`, `drop` and `fillOpenSeats` writes one line through `System.Logger` with the operation, learner, status and promotions; read failures in `enroll` and `drop` are logged with the cause. Logging happens outside the lock, so line order may differ from execution order under concurrency. Logs contain learner IDs. There are no metrics, traces or audit store.

## Tradeoffs

| Choice | Alternative | Reason |
|---|---|---|
| Skip and keep position | Remove ineligible learners | Losing a place over a possibly temporary record problem is hard to undo. Cost: ineligible entries can stay indefinitely. |
| One lock per offering | Concurrent collections, finer locks | Invariants span both sets. Contention is negligible at this scale. |
| Promote inside the request | Background promotion job | Drop and promotion are atomic and results are immediate. |
| Linear scan of the waitlist | Separate eligible queue | O(n) is fine for one offering and cannot go stale. |
| Refuse the drop when records cannot be read | Apply the drop, promote later | No half-applied result and no queue jumping. Cost: drops depend on the records source. |

## Production readiness (not built)
The assignment excludes new databases and extra infrastructure, so these are design intent only.

| Concern | Approach |
|---|---|
| Multiple instances | Move state to a relational database. One transaction per operation, locking the offering row; unique constraint on (offering, learner); sequence column for queue order. |
| Scale across offerings | Lock and partition by offering, so offerings do not contend. |
| Long queues | Index waiting entries by sequence; record eligibility changes as events instead of checking each candidate during a drop; cap the waitlist if policy allows. |
| Slow or failing records service | Timeouts, bounded retries with backoff and a circuit breaker. Call it outside the database lock, then re-validate inside the transaction. |
| Duplicate delivery | Idempotency key per request, so a retried call returns the original result. |
| Eligibility changes | Consume change events and run promotion. |
| Notifications | Write promotions to an outbox in the same transaction. |
| Observability | Metrics for waitlist length, open seats with a non-empty queue, rejections by status, latency and read failures; trace IDs; durable audit trail; alerts. |
| Security | Authenticate callers; learners act only for themselves; restrict registrar operations. |
