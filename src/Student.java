import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A private-lesson student and their lesson packages.
 *
 * Packages are kept in the order they were created. Lessons are used up
 * oldest-first, so the "active" package is the oldest one that still has
 * lessons left.
 */
public class Student {

    private final int id;
    private final String name;
    private final String contact;
    private final List<LessonPackage> packages = new ArrayList<>();

    public Student(int id, String name, String contact) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name cannot be blank.");
        }
        this.id = id;
        this.name = name.trim();
        this.contact = contact == null ? "" : contact.trim();
    }

    /** Adds a package to the end of this student's list. */
    public void addPackage(LessonPackage lessonPackage) {
        if (lessonPackage.getStudentId() != id) {
            throw new IllegalArgumentException("Package #" + lessonPackage.getId()
                    + " belongs to student #" + lessonPackage.getStudentId() + ", not #" + id + ".");
        }
        packages.add(lessonPackage);
    }

    /** The oldest package with lessons left, or null if there isn't one. */
    public LessonPackage getActivePackage() {
        for (LessonPackage p : packages) {
            if (!p.isUsedUp()) {
                return p;
            }
        }
        return null;
    }

    /** Finds one of this student's packages by ID, or null if not found. */
    public LessonPackage findPackage(int packageId) {
        for (LessonPackage p : packages) {
            if (p.getId() == packageId) {
                return p;
            }
        }
        return null;
    }

    /** Read-only view of the packages, oldest first. */
    public List<LessonPackage> getPackages() {
        return Collections.unmodifiableList(packages);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getContact() {
        return contact;
    }

    @Override
    public String toString() {
        return name + " (#" + id + ")";
    }
}
