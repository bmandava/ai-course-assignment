# Prompt playbook (drafted by AI, not yet run)

These prompts were not used to build this submission. Run them in a fresh session to challenge the work, then record the real results in `ai-use-record.md`.

## 1. Requirements challenge
> Read the assignment PDF in docs. Without reading the code, list ambiguities and edge cases that affect capacity or queue correctness. For each, give options, tradeoffs and a recommendation. Stay within the scope boundaries. Do not write code.

## 2. Adversarial code review
> Act as a skeptical reviewer of src/main. Look for any sequence of calls or thread interleaving that breaks an invariant in docs/design.md. For each finding, give a failing test that reproduces it. Report nothing you cannot reproduce. Do not change production code.

## 3. Traceability audit
> Map every acceptance criterion in the assignment PDF to the tests that verify it. Mark each as covered, partial or missing, quoting the assertion. Do not assume coverage from a test's name.

## 4. Design challenge
> Argue against keeping an ineligible learner's place in the queue. Compare with removing them, from the view of the learner, the registrar and operations. Say what evidence would change the recommendation.

## 5. Production readiness
> This service must now run on several instances with a relational database. Propose the smallest change that preserves the invariants: schema, constraints, transaction boundaries, locking and retry behaviour. Do not implement it.

## Why they are written this way
Each sets a role or goal, names the source of truth, limits scope, defines the output and says what not to do. Prompts 2 and 3 demand evidence, so claims can be checked.
