import java.io.IOException;
import java.nio.file.Paths;
import java.util.List;
import java.util.Scanner;

/**
 * Command-line menu for the Taekwondo Lesson Tracker.
 *
 * Run from the project folder:
 *   javac src/*.java -d out
 *   java -cp out Main            (data saved in ./data)
 *   java -cp out Main myFolder   (data saved in ./myFolder)
 *
 * Data is saved automatically after every change.
 */
public class Main {

    private static final String DEFAULT_DATA_DIR = "data";

    private final Scanner in = new Scanner(System.in);
    private final CsvStorage storage;
    private final LessonTracker tracker;

    public Main(CsvStorage storage, LessonTracker tracker) {
        this.storage = storage;
        this.tracker = tracker;
    }

    public static void main(String[] args) {
        String dataDir = args.length > 0 ? args[0] : DEFAULT_DATA_DIR;
        CsvStorage storage = new CsvStorage(Paths.get(dataDir));

        LessonTracker tracker;
        try {
            tracker = storage.load();
        } catch (IOException e) {
            System.out.println("Could not load saved data:");
            System.out.println("  " + e.getMessage());
            System.out.println("Fix or move that file and try again. Nothing was changed.");
            return;
        }

        new Main(storage, tracker).run();
    }

    // ---------------------------------------------------------------
    // Menu loop
    // ---------------------------------------------------------------

    public void run() {
        System.out.println("=== Taekwondo Lesson Tracker ===");
        System.out.println(tracker.getAllStudents().size() + " student(s) loaded.");

        while (true) {
            printMenu();
            int choice = readInt("Choose an option: ");
            if (choice == 0) {
                System.out.println("Goodbye!");
                return;
            }
            try {
                switch (choice) {
                    case 1: addStudent(); break;
                    case 2: createPackage(); break;
                    case 3: logLesson(); break;
                    case 4: recordPayment(); break;
                    case 5: viewStatus(); break;
                    case 6: listStudents(); break;
                    default: System.out.println("That's not a menu option.");
                }
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("! " + e.getMessage());
            }
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println("1) Add student");
        System.out.println("2) Create lesson package");
        System.out.println("3) Log completed lesson");
        System.out.println("4) Record payment");
        System.out.println("5) View student status");
        System.out.println("6) List all students");
        System.out.println("0) Exit");
    }

    // ---------------------------------------------------------------
    // Menu actions
    // ---------------------------------------------------------------

    private void addStudent() {
        String name = readLine("Student name: ");
        String contact = readLine("Contact info (phone/email, optional): ");
        Student student = tracker.addStudent(name, contact);
        save();
        System.out.println("Added " + student.getName() + " as student #" + student.getId() + ".");
    }

    private void createPackage() {
        Student student = pickStudent();
        if (student == null) {
            return;
        }
        int size = readInt("Number of lessons in package: ");
        int price = readInt("Price (whole dollars): $");
        LessonPackage p = tracker.createPackage(student.getId(), size, price);
        if (readYesNo("Has " + student.getName() + " paid for it? (y/n): ")) {
            p.setPaid(true);
        }
        save();
        System.out.println("Created package " + p + " for " + student.getName() + ".");
    }

    private void logLesson() {
        Student student = pickStudent();
        if (student == null) {
            return;
        }
        LessonPackage p = tracker.logLesson(student.getId());
        save();
        System.out.println("Logged a lesson for " + student.getName() + ". "
                + p.getLessonsLeft() + " of " + p.getSize() + " lessons left in package #" + p.getId() + ".");
        if (p.isUsedUp()) {
            System.out.println("That was the last lesson in this package.");
        }
    }

    private void recordPayment() {
        Student student = pickStudent();
        if (student == null) {
            return;
        }
        List<LessonPackage> packages = student.getPackages();
        if (packages.isEmpty()) {
            System.out.println(student.getName() + " has no packages yet. Create one first.");
            return;
        }

        System.out.println("Packages for " + student.getName() + ":");
        for (LessonPackage p : packages) {
            System.out.println("  " + p);
        }

        int packageId;
        if (packages.size() == 1) {
            packageId = packages.get(0).getId();
        } else {
            packageId = readInt("Package ID: ");
        }

        boolean paid = readYesNo("Mark as paid? (y = paid, n = unpaid): ");
        LessonPackage p = tracker.setPaid(student.getId(), packageId, paid);
        save();
        System.out.println("Package #" + p.getId() + " is now " + (p.isPaid() ? "PAID" : "UNPAID") + ".");
    }

    private void viewStatus() {
        Student student = pickStudent();
        if (student == null) {
            return;
        }
        System.out.println();
        System.out.println(student);
        if (!student.getContact().isEmpty()) {
            System.out.println("Contact: " + student.getContact());
        }

        LessonPackage active = student.getActivePackage();
        if (active == null) {
            System.out.println("No lessons left. Create a new package to continue.");
        } else {
            System.out.println("Active package: " + active.getLessonsLeft() + " of " + active.getSize()
                    + " lessons left - " + (active.isPaid() ? "PAID" : "UNPAID")
                    + " ($" + active.getPrice() + ")");
        }

        if (!student.getPackages().isEmpty()) {
            System.out.println("All packages:");
            for (LessonPackage p : student.getPackages()) {
                System.out.println("  " + p);
            }
        }
    }

    private void listStudents() {
        List<Student> all = tracker.getAllStudents();
        if (all.isEmpty()) {
            System.out.println("No students yet.");
            return;
        }
        for (Student s : all) {
            System.out.println("  " + s + " - " + shortStatus(s));
        }
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    private String shortStatus(Student s) {
        LessonPackage active = s.getActivePackage();
        if (active == null) {
            return "no lessons left";
        }
        return active.getLessonsLeft() + " lessons left, " + (active.isPaid() ? "paid" : "UNPAID");
    }

    /**
     * Asks for a student by ID or by part of their name.
     * Returns null if no student was chosen.
     */
    private Student pickStudent() {
        if (tracker.getAllStudents().isEmpty()) {
            System.out.println("No students yet. Add one first.");
            return null;
        }

        String input = readLine("Student ID or name (blank to list all): ");
        if (isNumber(input)) {
            return tracker.requireStudent(Integer.parseInt(input));
        }

        List<Student> matches = input.isEmpty()
                ? tracker.getAllStudents()
                : tracker.findStudentsByName(input);

        if (matches.isEmpty()) {
            System.out.println("No student matches \"" + input + "\".");
            return null;
        }
        if (matches.size() == 1 && !input.isEmpty()) {
            System.out.println("Selected " + matches.get(0) + ".");
            return matches.get(0);
        }

        for (Student s : matches) {
            System.out.println("  " + s + " - " + shortStatus(s));
        }
        return tracker.requireStudent(readInt("Student ID: "));
    }

    private void save() {
        try {
            storage.save(tracker);
        } catch (IOException e) {
            System.out.println("! WARNING: could not save data: " + e.getMessage());
            System.out.println("! Your change is kept for now but will be lost when you exit.");
        }
    }

    private String readLine(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) {          // input closed (e.g. Ctrl+D)
            System.out.println();
            System.out.println("Input closed. Goodbye!");
            System.exit(0);
        }
        return in.nextLine().trim();
    }

    private int readInt(String prompt) {
        while (true) {
            String text = readLine(prompt);
            if (isNumber(text)) {
                try {
                    return Integer.parseInt(text);
                } catch (NumberFormatException e) {
                    // number too big for an int; fall through to the message
                }
            }
            System.out.println("Please enter a whole number.");
        }
    }

    private boolean readYesNo(String prompt) {
        while (true) {
            String text = readLine(prompt).toLowerCase();
            if (text.equals("y") || text.equals("yes")) {
                return true;
            }
            if (text.equals("n") || text.equals("no")) {
                return false;
            }
            System.out.println("Please enter y or n.");
        }
    }

    private static boolean isNumber(String text) {
        return !text.isEmpty() && text.length() <= 9 && text.chars().allMatch(Character::isDigit);
    }
}
