/**
 * A block of private lessons that belongs to one student.
 * Money is stored in whole dollars.
 */
public class LessonPackage {

    public static final int LOW_THRESHOLD = 2;
    
    private final int id;
    private final int studentId;
    private final int size;     // total lessons in the package
    private final int price;    // whole dollars
    private int lessonsUsed;
    private boolean paid;

    public LessonPackage(int id, int studentId, int size, int price, int lessonsUsed, boolean paid) {
        if (size <= 0) {
            throw new IllegalArgumentException("Package size must be at least 1 lesson.");
        }
        if (price < 0) {
            throw new IllegalArgumentException("Price cannot be negative.");
        }
        if (lessonsUsed < 0 || lessonsUsed > size) {
            throw new IllegalArgumentException("Lessons used must be between 0 and " + size + ".");
        }
        this.id = id;
        this.studentId = studentId;
        this.size = size;
        this.price = price;
        this.lessonsUsed = lessonsUsed;
        this.paid = paid;
    }

    // Lessons still available in this package
    public int getLessonsLeft() {
        return size - lessonsUsed;
    }

    // True when every lesson in the package has been used
    public boolean isUsedUp() {
        return getLessonsLeft() == 0;
    }

    // True when lessons are running low but not yet gone
    public boolean isLow() {
    return !isUsedUp() && getLessonsLeft() <= LOW_THRESHOLD;
    }

    /**
     * Records one completed lesson.
     * Refuses if the package is unpaid or has no lessons left.
     */
    public void logLesson() {
        if (!paid) {
            throw new IllegalStateException("Package #" + id + " is unpaid. Record a payment before logging lessons.");
        }
        if (isUsedUp()) {
            throw new IllegalStateException("Package #" + id + " has no lessons left.");
        }
        lessonsUsed++;
    }

    public void setPaid(boolean paid) {
        this.paid = paid;
    }

    public int getId() {
        return id;
    }

    public int getStudentId() {
        return studentId;
    }

    public int getSize() {
        return size;
    }

    public int getPrice() {
        return price;
    }

    public int getLessonsUsed() {
        return lessonsUsed;
    }

    public boolean isPaid() {
        return paid;
    }

    // One-line summary, e.g. "#3: 7 of 10 lessons left, $450, PAID"
    @Override
    public String toString() {
        return "#" + id + ": " + getLessonsLeft() + " of " + size + " lessons left, $"
                + price + ", " + (paid ? "PAID" : "UNPAID");
    }
}
