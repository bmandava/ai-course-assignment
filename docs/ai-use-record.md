# AI use and verification record

**Tool:** Claude Code (model Claude Sonnet 5.5).

**Extent of AI use:** after the third prompt, the AI wrote the code, tests, scripts and documents and chose the design policies. Candidate review of that work is listed at the end and is recorded only when done.

## Prompts used (verbatim)

| # | Prompt | Response summary |
|---|---|---|
| 1 | "Read assignment document in docs folder and give me your understanding s" | Summarised behaviour, deliverables and scope. Flagged the missing starter project and rubric, and that waitlisted learners can only become ineligible if eligibility changes later. Suggested policies. |
| 2 | "I got this as an assignment in an interview process for a new job as architect who should have good prompting engineering techniques and AI usage. I was asked to do this to evaluate my AI prompting skills. The rubric score file cant be shared. I have to do it." | Proposed a phased workflow with the candidate making the decisions, and an example requirements prompt. |
| 3 | "Forget about timelines for now, as an helping agent for me, you complete all the work for me including good prompts." | Produced the implementation, tests and documents. |
| 4 | "Reanalyse if it covering all scenarios including negatives, scalability, observability, resilence, tolerance." | Probed the code. Found unvalidated learner registration (null, blank), CLI argument handling gaps, no logging, no handling of eligibility-check failure, and a concurrency test that never mixes enrolls with drops. Proposed fixes; no code changed. |
| 5 | "ok" (approving the four fixes and the production readiness section proposed in response 4) | Implemented them with tests and updated the documents. |
| 6 | "ok" (reply to: accept refusing drops when eligibility cannot be checked, or accept the drop and promote later, and why) | Recorded as acceptance of refusing the drop. |

## Suggestions and decisions

| AI suggestion | Disposition | Informed | Verified by |
|---|---|---|---|
| Single completed course as prerequisite | Applied by AI | `CourseOffering`, design | prerequisite tests |
| Skip ineligible learner, keep position | Applied by AI | `nextPromotions()`, design | skip and open-seat tests |
| Waiting eligible learners go before new requests | Applied by AI | `enroll()` | overtaking test |
| Drop while waitlisted leaves the queue | Applied by AI | `drop()` | waitlist-drop test |
| One lock per offering | Applied by AI | `CourseOffering` | concurrency test |
| Java, no build tool (Maven not installed) | Applied by AI | `test.sh`, `run.sh` | test and CLI runs |
| `fillOpenSeats()` returning `Result` with a fixed `ENROLLED` status | Rejected in AI self-review: status was misleading. Now returns the promoted list | `CourseOffering`, `Main` | fill test |
| `Set.of` for completed courses | Edited in AI self-review: threw on repeated course IDs. Now `List.of` | `LearnerDirectory` | `repeatedCompletedCourseIsAccepted` |
| Validate registration, configuration and CLI arguments | Accepted by candidate ("ok") | `LearnerDirectory`, `Main` | validation test, CLI run |
| Concurrency test mixing enrolls and drops | Accepted by candidate ("ok") | tests | repeated runs |
| Eligibility interface; read before changing state | Accepted by candidate ("ok") | `LearnerRecords`, `CourseOffering` | three failure tests |
| Log each outcome | Accepted by candidate ("ok") | `CourseOffering` | CLI run (not asserted by tests) |
| Document production readiness, do not build it | Accepted by candidate ("ok") | design | document only |
| Refuse a drop when a waiting learner cannot be checked | Accepted by candidate ("ok"; no reason given) | `CourseOffering`, design | `failedCheckDuringPromotionLeavesTheDropUnapplied` |

## Verification run by the AI
1. Tests written against a stub first: 15 of 15 failed.
2. After implementation: 15 of 15 passed.
3. Deliberately broke the code, then restored it:

| Injected defect | Failing tests |
|---|---|
| Removed `synchronized` | 1 (concurrency) |
| Promoted without checking eligibility | 4 |
| New request did not promote waiting learners first | 1 |
| Removed ineligible learners from the queue | 4 |

4. CLI smoke test of enroll, waitlist, duplicate, ineligible, missing argument, drop with promotion and repeated drop.
5. Added a test for repeated course IDs and made the two self-review fixes. Final suite: 16 of 16 passed, in 10 consecutive repeat runs.

### After the second round of changes
- New tests did not compile before the implementation existed (missing `LearnerRecords`).
- 21 of 21 passed, in 20 consecutive repeat runs. The earlier defect table refers to the first version.

| Injected defect | Result |
|---|---|
| Removed `synchronized` | 2 tests failed |
| Removed the learner before checking promotions | 1 test failed |
| Promoted without checking eligibility | 6 tests failed |
| Enrolled candidates while still checking others | 1 test failed |

## Candidate review
The approvals above were given in chat. The items below are not yet done.

| Item | Accepted / edited / rejected | Notes |
|---|---|---|
| Ineligible-learner policy | | |
| Concurrency approach | | |
| Code walkthrough | | |
| Independent test run | | |
