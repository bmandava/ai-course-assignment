package waitlist;

import java.util.List;

/** Immutable, consistent view of the offering. Waitlist is ordered earliest first. */
public record Snapshot(int capacity, List<String> enrolled, List<String> waitlist) {
    public Snapshot {
        enrolled = List.copyOf(enrolled);
        waitlist = List.copyOf(waitlist);
    }
}
