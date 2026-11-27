package waitlist;

/** Outcome of a request. Every request returns exactly one of these. */
public enum Status {
    ENROLLED,
    WAITLISTED,
    DROPPED,
    REMOVED_FROM_WAITLIST,
    ALREADY_ENROLLED,
    ALREADY_WAITLISTED,
    INELIGIBLE,
    NOT_REGISTERED,
    UNKNOWN_LEARNER,
    INVALID_REQUEST,
    /** Learner records could not be read. Nothing changed; the request can be retried. */
    UNAVAILABLE
}
