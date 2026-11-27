package waitlist;

/** What the offering needs to know about learners. Implementations must be thread-safe. */
public interface LearnerRecords {
    boolean exists(String learnerId);

    boolean hasCompleted(String learnerId, String courseId);
}
