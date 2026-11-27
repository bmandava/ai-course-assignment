package waitlist;

import java.util.List;

/** The request outcome, plus any learners promoted from the waitlist while handling it. */
public record Result(Status status, List<String> promoted) {
    public Result {
        promoted = List.copyOf(promoted);
    }
}
