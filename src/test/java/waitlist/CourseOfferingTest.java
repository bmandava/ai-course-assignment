package waitlist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static waitlist.Status.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CourseOfferingTest {
    private static final String PREREQ = "CS101";

    private LearnerDirectory directory;
    private CourseOffering offering;

    @BeforeEach
    void setUp() {
        directory = new LearnerDirectory();
        for (String id : List.of("ana", "ben", "cal", "dee", "eve")) {
            directory.add(id, PREREQ);
        }
        directory.add("zed"); // lacks the prerequisite
        offering = new CourseOffering(2, PREREQ, directory);
    }

    private void enrollAll(String... ids) {
        for (String id : ids) {
            offering.enroll(id);
        }
    }

    private void assertState(List<String> enrolled, List<String> waitlist) {
        assertEquals(new Snapshot(2, enrolled, waitlist), offering.snapshot());
    }

    @Test
    void enrollsWhileCapacityRemains() {
        assertEquals(ENROLLED, offering.enroll("ana").status());
        assertEquals(ENROLLED, offering.enroll("ben").status());
        assertState(List.of("ana", "ben"), List.of());
    }

    @Test
    void waitlistsWhenFull() {
        enrollAll("ana", "ben");
        assertEquals(WAITLISTED, offering.enroll("cal").status());
        assertState(List.of("ana", "ben"), List.of("cal"));
    }

    @Test
    void duplicateRequestsCreateNoDuplicateRecords() {
        enrollAll("ana", "ben", "cal", "dee");
        assertEquals(ALREADY_ENROLLED, offering.enroll("ana").status());
        assertEquals(ALREADY_WAITLISTED, offering.enroll("cal").status());
        assertState(List.of("ana", "ben"), List.of("cal", "dee"));
    }

    @Test
    void dropPromotesInFifoOrder() {
        enrollAll("ana", "ben", "cal", "dee");

        Result first = offering.drop("ana");
        assertEquals(DROPPED, first.status());
        assertEquals(List.of("cal"), first.promoted());

        assertEquals(List.of("dee"), offering.drop("ben").promoted());
        assertState(List.of("cal", "dee"), List.of());
    }

    @Test
    void ineligibleLearnerIsNeitherEnrolledNorWaitlisted() {
        assertEquals(INELIGIBLE, offering.enroll("zed").status());
        assertState(List.of(), List.of());

        enrollAll("ana", "ben");
        assertEquals(INELIGIBLE, offering.enroll("zed").status());
        assertState(List.of("ana", "ben"), List.of());
    }

    @Test
    void promotionSkipsIneligibleLearnerWhoKeepsTheirPlace() {
        enrollAll("ana", "ben", "cal", "dee", "eve");
        directory.revoke("cal", PREREQ);

        assertEquals(List.of("dee"), offering.drop("ana").promoted());
        assertState(List.of("ben", "dee"), List.of("cal", "eve"));

        directory.grant("cal", PREREQ);
        assertEquals(List.of("cal"), offering.drop("ben").promoted());
        assertState(List.of("dee", "cal"), List.of("eve"));
    }

    @Test
    void seatStaysOpenWhenNobodyWaitingIsEligible() {
        enrollAll("ana", "ben", "cal");
        directory.revoke("cal", PREREQ);

        assertEquals(List.of(), offering.drop("ana").promoted());
        assertState(List.of("ben"), List.of("cal"));

        assertEquals(ENROLLED, offering.enroll("dee").status());
        assertState(List.of("ben", "dee"), List.of("cal"));
    }

    @Test
    void newRequestCannotOvertakeAWaitingLearnerWhoRegainedEligibility() {
        enrollAll("ana", "ben", "cal");
        directory.revoke("cal", PREREQ);
        offering.drop("ana");
        directory.grant("cal", PREREQ);

        Result result = offering.enroll("dee");

        assertEquals(WAITLISTED, result.status());
        assertEquals(List.of("cal"), result.promoted());
        assertState(List.of("ben", "cal"), List.of("dee"));
    }

    @Test
    void fillOpenSeatsPromotesAfterEligibilityIsRestored() {
        enrollAll("ana", "ben", "cal");
        directory.revoke("cal", PREREQ);
        offering.drop("ana");
        directory.grant("cal", PREREQ);

        assertEquals(List.of("cal"), offering.fillOpenSeats());
        assertEquals(List.of(), offering.fillOpenSeats());
        assertState(List.of("ben", "cal"), List.of());
    }

    @Test
    void repeatedDropChangesNothing() {
        enrollAll("ana", "ben", "cal", "dee");
        offering.drop("ana");
        Snapshot before = offering.snapshot();

        Result repeat = offering.drop("ana");

        assertEquals(NOT_REGISTERED, repeat.status());
        assertEquals(List.of(), repeat.promoted());
        assertEquals(before, offering.snapshot());
    }

    @Test
    void droppingFromWaitlistPromotesNobody() {
        enrollAll("ana", "ben", "cal", "dee");

        Result result = offering.drop("cal");

        assertEquals(REMOVED_FROM_WAITLIST, result.status());
        assertEquals(List.of(), result.promoted());
        assertState(List.of("ana", "ben"), List.of("dee"));
    }

    @Test
    void rejoiningAfterADropGoesToTheBack() {
        enrollAll("ana", "ben", "cal", "dee");
        offering.drop("cal");
        assertEquals(WAITLISTED, offering.enroll("cal").status());
        assertState(List.of("ana", "ben"), List.of("dee", "cal"));
    }

    @Test
    void invalidRequestsChangeNothing() {
        enrollAll("ana", "ben", "cal");
        Snapshot before = offering.snapshot();

        for (String bad : new String[] {null, "", "   "}) {
            assertEquals(INVALID_REQUEST, offering.enroll(bad).status());
            assertEquals(INVALID_REQUEST, offering.drop(bad).status());
        }
        assertEquals(UNKNOWN_LEARNER, offering.enroll("nobody").status());
        assertEquals(UNKNOWN_LEARNER, offering.drop("nobody").status());
        assertEquals(NOT_REGISTERED, offering.drop("eve").status());

        assertEquals(before, offering.snapshot());
    }

    @Test
    void repeatedCompletedCourseIsAccepted() {
        directory.add("fay", PREREQ, PREREQ);
        assertEquals(ENROLLED, offering.enroll("fay").status());
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new CourseOffering(0, PREREQ, directory));
    }

    @Test
    void concurrentEnrollmentsAndDropsPreserveInvariants() throws Exception {
        int capacity = 10;
        int learners = 200;
        for (int round = 0; round < 20; round++) {
            LearnerDirectory dir = new LearnerDirectory();
            for (int i = 0; i < learners; i++) {
                dir.add("L" + i, PREREQ);
            }
            CourseOffering course = new CourseOffering(capacity, PREREQ, dir);

            // every learner is requested twice, from competing threads
            runTogether(learners * 2, i -> course.enroll("L" + (i % learners)));
            assertInvariants(course.snapshot(), capacity, learners);

            List<String> enrolled = course.snapshot().enrolled();
            runTogether(capacity * 2, i -> course.drop(enrolled.get(i % capacity)));
            assertInvariants(course.snapshot(), capacity, learners - capacity);
        }
    }

    @Test
    void invalidRegistrationAndConfigurationAreRejected() {
        for (String bad : new String[] {null, "", "  "}) {
            assertThrows(IllegalArgumentException.class, () -> directory.add(bad, PREREQ));
            assertThrows(IllegalArgumentException.class, () -> directory.add("fay", bad));
            assertThrows(IllegalArgumentException.class, () -> directory.grant("ana", bad));
            assertThrows(IllegalArgumentException.class, () -> new CourseOffering(2, bad, directory));
        }
        assertEquals(false, directory.exists("fay"));
    }

    /** Records whose eligibility check fails for chosen learners. */
    private static class FlakyRecords implements LearnerRecords {
        boolean blocked;

        final Set<String> failing = new HashSet<>();

        @Override
        public boolean exists(String learnerId) {
            return true;
        }

        @Override
        public boolean hasCompleted(String learnerId, String courseId) {
            if (failing.contains(learnerId)) {
                throw new IllegalStateException("records unavailable");
            }
            return true;
        }
    }

    @Test
    void failedCheckOnEnrollChangesNothing() {
        FlakyRecords records = new FlakyRecords();
        records.failing.add("ana");
        offering = new CourseOffering(2, PREREQ, records);

        assertEquals(UNAVAILABLE, offering.enroll("ana").status());
        assertState(List.of(), List.of());

        records.failing.clear();
        assertEquals(ENROLLED, offering.enroll("ana").status());
    }

    @Test
    void failedCheckDuringPromotionLeavesTheDropUnapplied() {
        FlakyRecords records = new FlakyRecords();
        offering = new CourseOffering(2, PREREQ, records);
        enrollAll("ana", "ben", "cal");
        records.failing.add("cal");

        Result result = offering.drop("ana");

        assertEquals(UNAVAILABLE, result.status());
        assertEquals(List.of(), result.promoted());
        assertState(List.of("ana", "ben"), List.of("cal"));

        records.failing.clear();
        assertEquals(List.of("cal"), offering.drop("ana").promoted());
    }

    @Test
    void failureOnASecondCandidatePromotesNobody() {
        FlakyRecords records = new FlakyRecords() {
            @Override
            public boolean hasCompleted(String learnerId, String courseId) {
                // cal and dee are ineligible while "blocked", so two seats can be opened
                if (blocked && (learnerId.equals("cal") || learnerId.equals("dee"))) {
                    return false;
                }
                return super.hasCompleted(learnerId, courseId);
            }
        };
        offering = new CourseOffering(2, PREREQ, records);
        enrollAll("ana", "ben", "cal", "dee");
        records.blocked = true;
        offering.drop("ana");
        offering.drop("ben");
        records.blocked = false;
        records.failing.add("dee");

        assertThrows(IllegalStateException.class, offering::fillOpenSeats);
        assertState(List.of(), List.of("cal", "dee"));
    }

    @Test
    void interleavedEnrollsAndDropsPreserveInvariants() throws Exception {
        int capacity = 10;
        int newcomers = 200;
        for (int round = 0; round < 20; round++) {
            LearnerDirectory dir = new LearnerDirectory();
            CourseOffering course = new CourseOffering(capacity, PREREQ, dir);
            for (int i = 0; i < capacity; i++) {
                dir.add("S" + i, PREREQ);
                course.enroll("S" + i);
            }
            for (int i = 0; i < newcomers; i++) {
                dir.add("L" + i, PREREQ);
            }

            // even tasks enroll a newcomer; the first odd tasks drop a seated learner
            runTogether(newcomers * 2, i -> {
                if (i % 2 == 0) {
                    course.enroll("L" + i / 2);
                } else if (i / 2 < capacity) {
                    course.drop("S" + i / 2);
                }
            });

            assertInvariants(course.snapshot(), capacity, newcomers);
        }
    }

    private static void assertInvariants(Snapshot state, int capacity, int registered) {
        List<String> all = new ArrayList<>(state.enrolled());
        all.addAll(state.waitlist());
        assertEquals(capacity, state.enrolled().size());
        assertEquals(registered, all.size());
        assertEquals(registered, all.stream().distinct().count());
    }

    private static void runTogether(int tasks, java.util.function.IntConsumer task) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(16)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < tasks; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    task.accept(n);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        }
    }
}
