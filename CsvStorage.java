import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Saves and loads tracker data using two CSV files:
 *
 *   students.csv   id,name,contact
 *   packages.csv   id,studentId,size,price,lessonsUsed,paid
 *
 * Each save writes to a ".tmp" file first and then renames it over the real
 * file, so a crash in the middle of saving can't leave a half-written file.
 */
public class CsvStorage {

    public static final String STUDENTS_HEADER = "id,name,contact";
    public static final String PACKAGES_HEADER = "id,studentId,size,price,lessonsUsed,paid";

    private final Path dataDir;
    private final Path studentsFile;
    private final Path packagesFile;

    public CsvStorage(Path dataDir) {
        this.dataDir = dataDir;
        this.studentsFile = dataDir.resolve("students.csv");
        this.packagesFile = dataDir.resolve("packages.csv");
    }

    /**
     * Loads all saved data. Missing files are fine (first run) and give an
     * empty tracker. A badly formatted line stops the load with an error
     * naming the file and line, so bad data is never silently dropped.
     */
    public LessonTracker load() throws IOException {
        LessonTracker tracker = new LessonTracker();

        for (CsvRow row : readRows(studentsFile, 3)) {
            try {
                String[] f = row.fields;
                int id = Integer.parseInt(f[0].trim());
                tracker.restoreStudent(new Student(id, f[1], f[2]));
            } catch (RuntimeException e) {
                throw row.error(e);
            }
        }

        for (CsvRow row : readRows(packagesFile, 6)) {
            try {
                String[] f = row.fields;
                LessonPackage p = new LessonPackage(
                        Integer.parseInt(f[0].trim()),
                        Integer.parseInt(f[1].trim()),
                        Integer.parseInt(f[2].trim()),
                        Integer.parseInt(f[3].trim()),
                        Integer.parseInt(f[4].trim()),
                        parseBoolean(f[5]));
                tracker.restorePackage(p);
            } catch (RuntimeException e) {
                throw row.error(e);
            }
        }

        return tracker;
    }

    /** Writes all students and packages to the two CSV files. */
    public void save(LessonTracker tracker) throws IOException {
        Files.createDirectories(dataDir);

        List<String> studentLines = new ArrayList<>();
        List<String> packageLines = new ArrayList<>();
        studentLines.add(STUDENTS_HEADER);
        packageLines.add(PACKAGES_HEADER);

        for (Student s : tracker.getAllStudents()) {
            studentLines.add(s.getId() + "," + s.getName() + "," + s.getContact());
            for (LessonPackage p : s.getPackages()) {
                packageLines.add(p.getId() + "," + p.getStudentId() + "," + p.getSize() + ","
                        + p.getPrice() + "," + p.getLessonsUsed() + "," + p.isPaid());
            }
        }

        writeSafely(studentsFile, studentLines);
        writeSafely(packagesFile, packageLines);
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    /** One data line from a CSV file, remembered with its line number. */
    private static class CsvRow {
        final Path file;
        final int lineNumber;
        final String[] fields;

        CsvRow(Path file, int lineNumber, String[] fields) {
            this.file = file;
            this.lineNumber = lineNumber;
            this.fields = fields;
        }

        IOException error(Exception cause) {
            return new IOException(file + " line " + lineNumber + ": " + cause.getMessage(), cause);
        }
    }

    /** Reads every data line (skipping the header and blank lines). */
    private List<CsvRow> readRows(Path file, int expectedFields) throws IOException {
        List<CsvRow> rows = new ArrayList<>();
        if (!Files.exists(file)) {
            return rows;
        }
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {      // i = 0 is the header
            String line = lines.get(i);
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] fields = line.split(",", -1);     // -1 keeps empty trailing fields
            CsvRow row = new CsvRow(file, i + 1, fields);
            if (fields.length != expectedFields) {
                throw row.error(new IllegalArgumentException(
                        "expected " + expectedFields + " values but found " + fields.length));
            }
            rows.add(row);
        }
        return rows;
    }

    private static boolean parseBoolean(String text) {
        String t = text.trim().toLowerCase();
        if (t.equals("true")) {
            return true;
        }
        if (t.equals("false")) {
            return false;
        }
        throw new IllegalArgumentException("paid must be true or false, not \"" + text + "\"");
    }

    private static void writeSafely(Path target, List<String> lines) throws IOException {
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.write(temp, lines, StandardCharsets.UTF_8);
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
