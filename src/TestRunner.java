import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Simple tests that use only the standard library (no JUnit).
 *
 * Run from the project folder:
 *   javac src/*.java -d out
 *   java -cp out TestRunner
 *
 * Exits with code 1 if any test fails.
 */
public class TestRunner {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws IOException {
        testNewPackageStartsFullAndUnpaid();
        testCannotLogLessonOnUnpaidPackage();
        testLoggingLessonReducesLessonsLeft();
        testCannotLogLessonWhenUsedUp();
        testActivePackageMovesToNextPackage();
        testIdsAreUnique();
        testInputValidation();
        testSetPaidOnWrongPackage();
        testSaveAndLoadRoundTrip();
        testLoadFromEmptyFolder();
        testLoadRejectsBadFile();
        testLowLessonWarning();

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    // Tests

    private static void testNewPackageStartsFullAndUnpaid() {
        LessonTracker t = new LessonTracker();
        Student s = t.addStudent("Jordan Lee", "555-1234");
        LessonPackage p = t.createPackage(s.getId(), 10, 450);
        check("new package has all lessons left", p.getLessonsLeft() == 10);
        check("new package is unpaid", !p.isPaid());
        check("new package is the active package", s.getActivePackage() == p);
    }

    private static void testCannotLogLessonOnUnpaidPackage() {
        LessonTracker t = new LessonTracker();
        Student s = t.addStudent("Jordan Lee", "");
        LessonPackage p = t.createPackage(s.getId(), 5, 200);
        expectThrows("logging a lesson on an unpaid package is refused",
                IllegalStateException.class, () -> t.logLesson(s.getId()));
        check("refused lesson does not change the count", p.getLessonsLeft() == 5);
    }

    private static void testLoggingLessonReducesLessonsLeft() {
        LessonTracker t = new LessonTracker();
        Student s = t.addStudent("Jordan Lee", "");
        LessonPackage p = t.createPackage(s.getId(), 5, 200);
        t.setPaid(s.getId(), p.getId(), true);
        t.logLesson(s.getId());
        t.logLesson(s.getId());
        check("two lessons logged leaves 3", p.getLessonsLeft() == 3);
        check("lessons used is 2", p.getLessonsUsed() == 2);
    }

    private static void testCannotLogLessonWhenUsedUp() {
        LessonTracker t = new LessonTracker();
        Student s = t.addStudent("Jordan Lee", "");
        LessonPackage p = t.createPackage(s.getId(), 1, 50);
        t.setPaid(s.getId(), p.getId(), true);
        t.logLesson(s.getId());
        check("package is used up", p.isUsedUp());
        check("no active package when all are used up", s.getActivePackage() == null);
        expectThrows("logging with no lessons left is refused",
                IllegalStateException.class, () -> t.logLesson(s.getId()));
        expectThrows("logging with no packages at all is refused",
                IllegalStateException.class, () -> t.logLesson(t.addStudent("New", "").getId()));
    }

    private static void testActivePackageMovesToNextPackage() {
        LessonTracker t = new LessonTracker();
        Student s = t.addStudent("Jordan Lee", "");
        LessonPackage first = t.createPackage(s.getId(), 1, 50);
        LessonPackage second = t.createPackage(s.getId(), 4, 180);
        t.setPaid(s.getId(), first.getId(), true);
        t.setPaid(s.getId(), second.getId(), true);
        check("oldest package is active first", s.getActivePackage() == first);
        t.logLesson(s.getId());
        check("next package becomes active", s.getActivePackage() == second);
        t.logLesson(s.getId());
        check("lesson goes to the second package", second.getLessonsLeft() == 3);
    }

    private static void testIdsAreUnique() {
        LessonTracker t = new LessonTracker();
        Student a = t.addStudent("A", "");
        Student b = t.addStudent("B", "");
        LessonPackage pa = t.createPackage(a.getId(), 5, 100);
        LessonPackage pb = t.createPackage(b.getId(), 5, 100);
        check("student IDs count up from 1", a.getId() == 1 && b.getId() == 2);
        check("package IDs are unique across students", pa.getId() != pb.getId());
    }

    private static void testInputValidation() {
        LessonTracker t = new LessonTracker();
        expectThrows("blank name is refused", IllegalArgumentException.class,
                () -> t.addStudent("   ", ""));
        expectThrows("comma in name is refused", IllegalArgumentException.class,
                () -> t.addStudent("Lee, Jordan", ""));
        expectThrows("comma in contact is refused", IllegalArgumentException.class,
                () -> t.addStudent("Jordan", "555, ext 2"));
        Student s = t.addStudent("Jordan", "");
        expectThrows("package size 0 is refused", IllegalArgumentException.class,
                () -> t.createPackage(s.getId(), 0, 100));
        expectThrows("negative price is refused", IllegalArgumentException.class,
                () -> t.createPackage(s.getId(), 5, -1));
        expectThrows("unknown student is refused", IllegalArgumentException.class,
                () -> t.createPackage(999, 5, 100));
        check("failed packages are not added", s.getPackages().isEmpty());
    }

    private static void testSetPaidOnWrongPackage() {
        LessonTracker t = new LessonTracker();
        Student a = t.addStudent("A", "");
        Student b = t.addStudent("B", "");
        LessonPackage pb = t.createPackage(b.getId(), 5, 100);
        expectThrows("can't mark another student's package paid", IllegalArgumentException.class,
                () -> t.setPaid(a.getId(), pb.getId(), true));
    }

    private static void testSaveAndLoadRoundTrip() throws IOException {
        Path dir = Files.createTempDirectory("tkd-test");
        try {
            LessonTracker t = new LessonTracker();
            Student s = t.addStudent("Jordan Lee", "jordan@example.com");
            t.addStudent("Sam Park", "");
            LessonPackage p = t.createPackage(s.getId(), 10, 450);
            t.setPaid(s.getId(), p.getId(), true);
            t.logLesson(s.getId());
            t.logLesson(s.getId());
            t.logLesson(s.getId());

            CsvStorage storage = new CsvStorage(dir);
            storage.save(t);
            LessonTracker loaded = storage.load();

            Student ls = loaded.getStudent(s.getId());
            check("loaded student exists", ls != null);
            check("loaded name matches", ls != null && ls.getName().equals("Jordan Lee"));
            check("loaded contact matches", ls != null && ls.getContact().equals("jordan@example.com"));
            check("empty contact survives", loaded.getStudent(2).getContact().isEmpty());
            LessonPackage lp = ls == null ? null : ls.getActivePackage();
            check("loaded package has 7 lessons left", lp != null && lp.getLessonsLeft() == 7);
            check("loaded package is paid", lp != null && lp.isPaid());
            check("loaded price matches", lp != null && lp.getPrice() == 450);

            Student next = loaded.addStudent("New Student", "");
            check("IDs continue after loading", next.getId() == 3);
            LessonPackage nextPkg = loaded.createPackage(next.getId(), 5, 100);
            check("package IDs continue after loading", nextPkg.getId() == p.getId() + 1);
        } finally {
            deleteFolder(dir);
        }
    }

    private static void testLoadFromEmptyFolder() throws IOException {
        Path dir = Files.createTempDirectory("tkd-test");
        try {
            LessonTracker loaded = new CsvStorage(dir.resolve("not-created-yet")).load();
            check("first run loads an empty tracker", loaded.getAllStudents().isEmpty());
        } finally {
            deleteFolder(dir);
        }
    }

    private static void testLoadRejectsBadFile() throws IOException {
        Path dir = Files.createTempDirectory("tkd-test");
        try {
            Files.write(dir.resolve("students.csv"),
                    Arrays.asList(CsvStorage.STUDENTS_HEADER, "1,Jordan"), StandardCharsets.UTF_8);
            boolean threw = false;
            try {
                new CsvStorage(dir).load();
            } catch (IOException e) {
                threw = e.getMessage().contains("line 2");
            }
            check("badly formatted file gives an error naming the line", threw);
        } finally {
            deleteFolder(dir);
        }
    }

    private static void testLowLessonWarning() {
        LessonTracker t = new LessonTracker();
        Student s = t.addStudent("Jordan Lee", "");
        LessonPackage p = t.createPackage(s.getId(), 3, 100);
        t.setPaid(s.getId(), p.getId(), true);
        check("3 lessons left is not low", !p.isLow());
        t.logLesson(s.getId());
        check("2 lessons left is low", p.isLow());
        t.logLesson(s.getId());
        t.logLesson(s.getId());
        check("0 lessons left is not 'low' (it's used up)", !p.isLow());
    }

    // Test helpers

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }

    private static void expectThrows(String name, Class<? extends Throwable> expected, Runnable action) {
        try {
            action.run();
            check(name + " (nothing was thrown)", false);
        } catch (Throwable e) {
            check(name, expected.isInstance(e));
        }
    }

    private static void deleteFolder(Path dir) throws IOException {
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }
}
