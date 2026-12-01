import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The business rules of the tracker: adding students, creating packages,
 * logging lessons and recording payments.
 *
 * This class knows nothing about the menu or the CSV files, which makes it
 * easy to test (see TestRunner).
 *
 * Errors are reported by throwing IllegalArgumentException (bad input) or
 * IllegalStateException (action not allowed right now). Main catches these
 * and prints the message.
 */
public class LessonTracker {

    private final Map<Integer, Student> students = new LinkedHashMap<>();
    private final Set<Integer> packageIds = new HashSet<>();
    private int nextStudentId = 1;
    private int nextPackageId = 1;

    // ---------------------------------------------------------------
    // Main actions
    // ---------------------------------------------------------------

    /** Adds a new student and gives them the next ID number. */
    public Student addStudent(String name, String contact) {
        String cleanName = cleanText(name, "Name", true);
        String cleanContact = cleanText(contact, "Contact info", false);
        Student student = new Student(nextStudentId, cleanName, cleanContact);
        students.put(student.getId(), student);
        nextStudentId++;
        return student;
    }

    /** Creates a new, unpaid package for a student. */
    public LessonPackage createPackage(int studentId, int size, int price) {
        Student student = requireStudent(studentId);
        LessonPackage lessonPackage = new LessonPackage(nextPackageId, studentId, size, price, 0, false);
        student.addPackage(lessonPackage);
        packageIds.add(lessonPackage.getId());
        nextPackageId++;
        return lessonPackage;
    }

    /**
     * Logs one lesson against the student's active package.
     * Refuses if the student has no lessons left or the package is unpaid.
     */
    public LessonPackage logLesson(int studentId) {
        Student student = requireStudent(studentId);
        LessonPackage active = student.getActivePackage();
        if (active == null) {
            throw new IllegalStateException(student.getName()
                    + " has no lessons left. Create a new package first.");
        }
        active.logLesson();
        return active;
    }

    /** Marks one of a student's packages as paid or unpaid. */
    public LessonPackage setPaid(int studentId, int packageId, boolean paid) {
        Student student = requireStudent(studentId);
        LessonPackage lessonPackage = student.findPackage(packageId);
        if (lessonPackage == null) {
            throw new IllegalArgumentException(student.getName()
                    + " has no package with ID " + packageId + ".");
        }
        lessonPackage.setPaid(paid);
        return lessonPackage;
    }

    // ---------------------------------------------------------------
    // Looking things up
    // ---------------------------------------------------------------

    /** Returns the student with this ID, or null. */
    public Student getStudent(int studentId) {
        return students.get(studentId);
    }

    /** Returns the student with this ID, or throws if there isn't one. */
    public Student requireStudent(int studentId) {
        Student student = students.get(studentId);
        if (student == null) {
            throw new IllegalArgumentException("No student with ID " + studentId + ".");
        }
        return student;
    }

    /** All students, in the order they were added. */
    public List<Student> getAllStudents() {
        return new ArrayList<>(students.values());
    }

    /** Students whose name contains the search text (not case-sensitive). */
    public List<Student> findStudentsByName(String query) {
        String needle = query == null ? "" : query.trim().toLowerCase();
        List<Student> matches = new ArrayList<>();
        for (Student s : students.values()) {
            if (s.getName().toLowerCase().contains(needle)) {
                matches.add(s);
            }
        }
        return matches;
    }

    // ---------------------------------------------------------------
    // Used by CsvStorage when loading saved data
    // ---------------------------------------------------------------

    /** Puts a saved student back, keeping their original ID. */
    void restoreStudent(Student student) {
        if (students.containsKey(student.getId())) {
            throw new IllegalArgumentException("Duplicate student ID " + student.getId() + ".");
        }
        cleanText(student.getName(), "Name", true);
        cleanText(student.getContact(), "Contact info", false);
        students.put(student.getId(), student);
        nextStudentId = Math.max(nextStudentId, student.getId() + 1);
    }

    /** Puts a saved package back on its student, keeping its original ID. */
    void restorePackage(LessonPackage lessonPackage) {
        if (packageIds.contains(lessonPackage.getId())) {
            throw new IllegalArgumentException("Duplicate package ID " + lessonPackage.getId() + ".");
        }
        Student student = students.get(lessonPackage.getStudentId());
        if (student == null) {
            throw new IllegalArgumentException("Package #" + lessonPackage.getId()
                    + " refers to missing student #" + lessonPackage.getStudentId() + ".");
        }
        student.addPackage(lessonPackage);
        packageIds.add(lessonPackage.getId());
        nextPackageId = Math.max(nextPackageId, lessonPackage.getId() + 1);
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    /**
     * Trims text and checks it's safe to store in a CSV file.
     * Commas aren't allowed because they separate the columns.
     */
    static String cleanText(String value, String fieldName, boolean required) {
        String cleaned = value == null ? "" : value.trim();
        if (required && cleaned.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " cannot be blank.");
        }
        if (cleaned.contains(",")) {
            throw new IllegalArgumentException(fieldName + " cannot contain commas.");
        }
        return cleaned;
    }
}
