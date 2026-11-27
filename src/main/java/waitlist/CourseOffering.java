package waitlist;

import static waitlist.Status.*;

import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Enrollment, drop and FIFO waitlist promotion for one course offering.
 *
 * <p>State is read and changed only under this object's lock, so each check-then-act sequence is
 * atomic. All learner records are read before anything changes, so a rejected or failed request
 * leaves the state untouched. Outcomes are logged after the lock is released.
 */
public final class CourseOffering {
    private static final System.Logger LOG = System.getLogger(CourseOffering.class.getName());

    private final int capacity;
    private final String prerequisiteCourseId;
    private final LearnerRecords records;

    // Insertion order is meaningful: the waitlist's iteration order is the FIFO order.
    private final Set<String> enrolled = new LinkedHashSet<>();
    private final Set<String> waitlist = new LinkedHashSet<>();

    public CourseOffering(int capacity, String prerequisiteCourseId, LearnerRecords records) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1");
        }
        this.capacity = capacity;
        this.prerequisiteCourseId = LearnerDirectory.requireText(prerequisiteCourseId, "prerequisite");
        this.records = Objects.requireNonNull(records);
    }

    public Result enroll(String learnerId) {
        Result result;
        try {
            result = doEnroll(learnerId);
        } catch (RuntimeException e) {
            result = unavailable("enroll", learnerId, e);
        }
        log("enroll", learnerId, result);
        return result;
    }

    /** Drops an enrolled learner, or removes a waitlisted learner from the queue. */
    public Result drop(String learnerId) {
        Result result;
        try {
            result = doDrop(learnerId);
        } catch (RuntimeException e) {
            result = unavailable("drop", learnerId, e);
        }
        log("drop", learnerId, result);
        return result;
    }

    /**
     * Fills open seats from the waitlist. Call this after eligibility changes.
     * Returns the promoted learners, possibly none. If learner records cannot be read, the
     * exception propagates and nothing changes.
     */
    public List<String> fillOpenSeats() {
        List<String> promoted = doFill();
        LOG.log(Level.INFO, "op=fill promoted={0}", clean(promoted.toString()));
        return promoted;
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(capacity, List.copyOf(enrolled), List.copyOf(waitlist));
    }

    private synchronized Result doEnroll(String learnerId) {
        Status rejection = validate(learnerId);
        if (rejection != null) {
            return rejected(rejection);
        }
        if (enrolled.contains(learnerId)) {
            return rejected(ALREADY_ENROLLED);
        }
        if (waitlist.contains(learnerId)) {
            return rejected(ALREADY_WAITLISTED);
        }
        if (!isEligible(learnerId)) {
            return rejected(INELIGIBLE);
        }
        // Learners already waiting get any open seat before this new request does.
        List<String> promoted = nextPromotions(capacity - enrolled.size());
        apply(promoted);
        if (enrolled.size() < capacity) {
            enrolled.add(learnerId);
            return new Result(ENROLLED, promoted);
        }
        waitlist.add(learnerId);
        return new Result(WAITLISTED, promoted);
    }

    private synchronized Result doDrop(String learnerId) {
        Status rejection = validate(learnerId);
        if (rejection != null) {
            return rejected(rejection);
        }
        if (enrolled.contains(learnerId)) {
            // Decide who moves up before removing anyone; this is the step that can fail.
            List<String> promoted = nextPromotions(capacity - enrolled.size() + 1);
            enrolled.remove(learnerId);
            apply(promoted);
            return new Result(DROPPED, promoted);
        }
        if (waitlist.remove(learnerId)) {
            return new Result(REMOVED_FROM_WAITLIST, List.of());
        }
        return rejected(NOT_REGISTERED);
    }

    private synchronized List<String> doFill() {
        List<String> promoted = nextPromotions(capacity - enrolled.size());
        apply(promoted);
        return List.copyOf(promoted);
    }

    /** Earliest eligible learners for the open seats. Changes nothing; ineligible learners stay put. */
    private List<String> nextPromotions(int openSeats) {
        List<String> chosen = new ArrayList<>();
        for (String candidate : waitlist) {
            if (chosen.size() >= openSeats) {
                break;
            }
            if (isEligible(candidate)) {
                chosen.add(candidate);
            }
        }
        return chosen;
    }

    private void apply(List<String> promoted) {
        for (String learnerId : promoted) {
            waitlist.remove(learnerId);
            enrolled.add(learnerId);
        }
    }

    private Status validate(String learnerId) {
        if (learnerId == null || learnerId.isBlank()) {
            return INVALID_REQUEST;
        }
        return records.exists(learnerId) ? null : UNKNOWN_LEARNER;
    }

    private boolean isEligible(String learnerId) {
        return records.hasCompleted(learnerId, prerequisiteCourseId);
    }

    private static Result rejected(Status status) {
        return new Result(status, List.of());
    }

    private static Result unavailable(String operation, String learnerId, RuntimeException cause) {
        LOG.log(Level.ERROR, "op=" + operation + " learner=" + clean(learnerId) + " failed", cause);
        return rejected(UNAVAILABLE);
    }

    private static void log(String operation, String learnerId, Result result) {
        LOG.log(Level.INFO, "op={0} learner={1} status={2} promoted={3}",
                operation, clean(learnerId), result.status(), clean(result.promoted().toString()));
    }

    /** Stops caller-supplied text from forging extra log lines. */
    private static String clean(String value) {
        return value == null ? "null" : value.replaceAll("\\p{Cntrl}", "_");
    }
}
