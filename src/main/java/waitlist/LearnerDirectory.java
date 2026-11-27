package waitlist;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory learner records: who exists and which courses they have completed. */
public final class LearnerDirectory implements LearnerRecords {
    private final Map<String, Set<String>> completed = new ConcurrentHashMap<>();

    public void add(String learnerId, String... completedCourses) {
        requireText(learnerId, "learner id");
        Set<String> courses = ConcurrentHashMap.newKeySet();
        for (String course : completedCourses) {
            courses.add(requireText(course, "course id"));
        }
        completed.put(learnerId, courses);
    }

    @Override
    public boolean exists(String learnerId) {
        return completed.containsKey(learnerId);
    }

    @Override
    public boolean hasCompleted(String learnerId, String courseId) {
        Set<String> courses = completed.get(learnerId);
        return courses != null && courses.contains(courseId);
    }

    public void grant(String learnerId, String courseId) {
        require(learnerId).add(requireText(courseId, "course id"));
    }

    public void revoke(String learnerId, String courseId) {
        require(learnerId).remove(requireText(courseId, "course id"));
    }

    static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private Set<String> require(String learnerId) {
        Set<String> courses = completed.get(learnerId);
        if (courses == null) {
            throw new IllegalArgumentException("Unknown learner: " + learnerId);
        }
        return courses;
    }
}
