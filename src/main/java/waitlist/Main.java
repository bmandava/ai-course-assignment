package waitlist;

import java.util.Arrays;
import java.util.Scanner;

/** Line-based CLI over one offering. State lives only for the life of the process. */
public final class Main {
    private static final String PREREQUISITE = "CS101";
    private static final String HELP = """
            Commands:
              add <learner> [course...]   register a learner and their completed courses
              grant <learner> <course>    record a completed course
              revoke <learner> <course>   remove a completed course
              enroll <learner>
              drop <learner>
              fill                        promote into open seats after eligibility changes
              status
              help
              quit""";

    public static void main(String[] args) {
        int capacity = args.length == 0 ? 2 : parseCapacity(args[0]);
        if (args.length > 1 || capacity < 1) {
            System.err.println("Usage: run.sh [capacity], where capacity is a whole number of at least 1");
            System.exit(2);
        }
        LearnerDirectory directory = new LearnerDirectory();
        CourseOffering offering = new CourseOffering(capacity, PREREQUISITE, directory);

        System.out.println("CS201 offering, capacity " + capacity + ", prerequisite " + PREREQUISITE);
        System.out.println(HELP);
        Scanner in = new Scanner(System.in);
        while (in.hasNextLine()) {
            String[] words = in.nextLine().trim().split("\\s+");
            if (!hasValidArguments(words)) {
                System.out.println("Wrong number of arguments. Type help.");
                continue;
            }
            try {
                switch (words[0]) {
                    case "" -> { }
                    case "add" -> {
                        directory.add(words[1], Arrays.copyOfRange(words, 2, words.length));
                        System.out.println("OK");
                    }
                    case "grant" -> {
                        directory.grant(words[1], words[2]);
                        System.out.println("OK");
                    }
                    case "revoke" -> {
                        directory.revoke(words[1], words[2]);
                        System.out.println("OK");
                    }
                    case "enroll" -> print(offering.enroll(words[1]));
                    case "drop" -> print(offering.drop(words[1]));
                    case "fill" -> System.out.println("promoted " + offering.fillOpenSeats());
                    case "status" -> System.out.println(offering.snapshot());
                    case "help" -> System.out.println(HELP);
                    case "quit" -> {
                        return;
                    }
                    default -> System.out.println("Unknown command. Type help.");
                }
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    private static int parseCapacity(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static boolean hasValidArguments(String[] words) {
        int count = words.length - 1;
        return switch (words[0]) {
            case "add" -> count >= 1;
            case "grant", "revoke" -> count == 2;
            case "enroll", "drop" -> count == 1;
            case "fill", "status", "help", "quit" -> count == 0;
            default -> true;
        };
    }

    private static void print(Result result) {
        String promoted = result.promoted().isEmpty() ? "" : " promoted " + result.promoted();
        System.out.println(result.status() + promoted);
    }
}
