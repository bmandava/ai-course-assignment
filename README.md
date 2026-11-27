# Course waitlist

Enrollment, drop and FIFO waitlist promotion for one course offering. In-memory, Java, no framework. Operation logs are written to standard error.

## Requirements
- JDK 21 or later (developed on OpenJDK 25.0.2)
- `curl` and network access on the first test run, to download the JUnit 5 console jar into `lib/`

## Run
    ./test.sh        # compile and run the tests
    ./run.sh         # start the CLI with capacity 2
    ./run.sh 30      # start the CLI with capacity 30

## Example session
    add ana CS101
    add ben CS101
    add cal CS101
    enroll ana       -> ENROLLED
    enroll ben       -> ENROLLED
    enroll cal       -> WAITLISTED
    drop ana         -> DROPPED promoted [cal]
    drop ana         -> NOT_REGISTERED

## Documents
- [Design specification](docs/design.md)
- [Limitations and follow-up risks](docs/limitations.md)
- [AI use and verification record](docs/ai-use-record.md)
