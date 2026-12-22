import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Logic thuan cua Managing Mode (khong co Scanner / System.out).
 * Bat bien: students luon giam dan theo gpa4, bang nhau thi giam dan theo gpa10;
 * students va studentMap luon dong bo.
 */
public class StudentManager {
    private final ArrayList<Student> students;
    private final HashMap<String, Student> studentMap;
    // Bang bam tu cai dat (Separate Chaining) dong bo song song de tim MSSV O(1)
    private final CustomHashTable customTable;
    // Cache mang da sap xep theo MSSV (dung Merge Sort tu cai dat) de tim nhi phan O(log n)
    private Student[] sortedByIdCache;
    private boolean sortedByIdDirty = true;
    // Ngan xep hoan tac (Undo Stack) luu cac buoc sua thong tin/diem lien tiep
    private final ArrayDeque<EditRecord> undoStack = new ArrayDeque<>();

    // Ban ghi lich su 1 lan sua thong tin/diem sinh vien (dung cho Undo Stack)
    public static class EditRecord {
        public final String mssv;
        public final String oldName;
        public final String oldClassName;
        public final double oldGpa4;
        public final double oldGpa10;
        public final String newName;
        public final String newClassName;
        public final double newGpa4;
        public final double newGpa10;

        public EditRecord(String mssv,
                          String oldName, String oldClassName, double oldGpa4, double oldGpa10,
                          String newName, String newClassName, double newGpa4, double newGpa10) {
            this.mssv = mssv;
            this.oldName = oldName;
            this.oldClassName = oldClassName;
            this.oldGpa4 = oldGpa4;
            this.oldGpa10 = oldGpa10;
            this.newName = newName;
            this.newClassName = newClassName;
            this.newGpa4 = newGpa4;
            this.newGpa10 = newGpa10;
        }
    }

    public static class UndoResult {
        public final String status; // OK | EMPTY | STUDENT_DELETED
        public final EditRecord record;
        public final String message;

        public UndoResult(String status, EditRecord record, String message) {
            this.status = status;
            this.record = record;
            this.message = message;
        }
    }

    public StudentManager(ArrayList<Student> students, HashMap<String, Student> studentMap) {
        this.students = students;
        this.studentMap = studentMap;
        this.customTable = new CustomHashTable();
        rebuildCustomTable();
    }

    // Dong bo lai bang bam tu cai dat neu danh sach bi thay doi ben ngoai (vd ExperimentMode / clear)
    public void invalidateSearchIndexes() {
        sortedByIdDirty = true;
        sortedByIdCache = null;
        rebuildCustomTable();
    }

    private void ensureCustomTableSynced() {
        if (customTable.size() != students.size()) {
            rebuildCustomTable();
            sortedByIdDirty = true;
            sortedByIdCache = null;
        }
    }

    private void rebuildCustomTable() {
        customTable.clear();
        if (!students.isEmpty()) {
            customTable.ensureCapacity(students.size());
            for (Student s : students) {
                customTable.put(s.getMssv(), s);
            }
        }
    }

    // Quy tac so sanh: tra ve true neu a phai dung TRUOC b (gpa4 cao hon; bang thi gpa10 cao hon)
    private boolean comesBefore(Student a, Student b) {
        if (a.getGpa4() != b.getGpa4()) {
            return a.getGpa4() > b.getGpa4();
        }
        return a.getGpa10() > b.getGpa10();
    }

    // Binary Search tim vi tri chen - O(log n)
    // Tim vi tri dau tien ma phan tu do KHONG dung truoc sinh vien moi
    // (bang nhau thi chen vao sau cac phan tu bang)
    private int findInsertIndex(Student s) {
        int low = 0;
        int high = students.size();
        while (low < high) {
            int mid = (low + high) / 2;
            if (comesBefore(students.get(mid), s) || !comesBefore(s, students.get(mid))) {
                low = mid + 1;   // students[mid] dung truoc hoac bang s -> s nam ben phai
            } else {
                high = mid;      // s phai dung truoc students[mid]
            }
        }
        return low;
    }

    // Ban ghi thong ke theo tung lop (si so, GPA4 TB, GPA10 TB, so SV canh bao < 2.0)
    public static class ClassStat {
        public final String className;
        public final int count;
        public final double avgGpa4;
        public final double avgGpa10;
        public final int warningCount;

        public ClassStat(String className, int count, double avgGpa4, double avgGpa10, int warningCount) {
            this.className = className;
            this.count = count;
            this.avgGpa4 = avgGpa4;
            this.avgGpa10 = avgGpa10;
            this.warningCount = warningCount;
        }
    }

    // Them sinh vien - O(n) (giu tuong thich nguoc, mac dinh lop Student.DEFAULT_CLASS)
    public boolean addStudent(String mssv, String name, double gpa4, double gpa10) {
        return addStudent(mssv, name, Student.DEFAULT_CLASS, gpa4, gpa10);
    }

    // Them sinh vien day du co lop - O(n) (tim vi tri O(log n) + dich phan tu O(n))
    // Tra ve false neu trung MSSV
    public boolean addStudent(String mssv, String name, String className, double gpa4, double gpa10) {
        if (studentMap.containsKey(mssv)) { // O(1)
            return false;
        }
        Student newStudent = new Student(mssv, name, className, gpa4, gpa10);
        int index = findInsertIndex(newStudent);
        students.add(index, newStudent);
        studentMap.put(mssv, newStudent);
        customTable.put(mssv, newStudent);
        sortedByIdDirty = true;
        return true;
    }

    // Xoa sinh vien - O(n). Tra ve false neu khong tim thay
    public boolean deleteStudent(String mssv) {
        Student target = studentMap.remove(mssv); // O(1)
        if (target == null) {
            return false;
        }
        students.remove(target); // O(n): tim tuyen tinh va dich phan tu
        customTable.remove(mssv);
        sortedByIdDirty = true;
        return true;
    }

    // Cap nhat thong tin (giu tuong thich nguoc, giu nguyen lop cu)
    public boolean updateStudent(String mssv, String newName, double newGpa4, double newGpa10) {
        Student target = studentMap.get(mssv);
        if (target == null) {
            return false;
        }
        return updateStudent(mssv, newName, target.getClassName(), newGpa4, newGpa10);
    }

    // Cap nhat thong tin day du (ten, lop, GPA4, GPA10) - O(1) neu GPA khong doi, nguoc lai O(n)
    // Tu dong luu ban ghi truoc khi sua vao undoStack de hoan tac nhieu buoc.
    // Tra ve false neu khong tim thay MSSV
    public boolean updateStudent(String mssv, String newName, String newClassName, double newGpa4, double newGpa10) {
        Student target = studentMap.get(mssv); // O(1)
        if (target == null) {
            return false;
        }
        String normalizedClass = (newClassName == null || newClassName.trim().isEmpty())
                ? target.getClassName() : newClassName.trim();

        // Luu trang thai cu vao undoStack truoc khi thay doi
        undoStack.addLast(new EditRecord(
                mssv,
                target.getName(), target.getClassName(), target.getGpa4(), target.getGpa10(),
                newName, normalizedClass, newGpa4, newGpa10
        ));

        applyUpdateWithoutHistory(target, newName, normalizedClass, newGpa4, newGpa10);
        return true;
    }

    private void applyUpdateWithoutHistory(Student target, String name, String className, double gpa4, double gpa10) {
        if (target.getGpa4() == gpa4 && target.getGpa10() == gpa10) {
            // Chi doi ten hoac lop: thu tu GPA khong doi, khong dong vao ArrayList -> O(1)
            target.setName(name);
            target.setClassName(className);
            return;
        }
        // GPA doi: phai xoa truoc khi sua, roi chen lai bang Binary Search de giu bat bien
        students.remove(target);                      // O(n)
        target.updateInfo(name, className, gpa4, gpa10);
        students.add(findInsertIndex(target), target); // O(log n) + O(n)
    }

    // Hoan tac buoc sua gan nhat (pop dinh undoStack va khoi phuc trang thai cu + vi tri dung trong ArrayList)
    public UndoResult undoLastUpdate() {
        if (undoStack.isEmpty()) {
            return new UndoResult("EMPTY", null, "Khong co thao tac sua diem nao de hoan tac.");
        }
        EditRecord rec = undoStack.pollLast();
        Student target = studentMap.get(rec.mssv);
        if (target == null) {
            return new UndoResult("STUDENT_DELETED", rec,
                    "Khong the hoan tac cho MSSV " + rec.mssv + " vi sinh vien nay da bi xoa khoi danh sach.");
        }
        applyUpdateWithoutHistory(target, rec.oldName, rec.oldClassName, rec.oldGpa4, rec.oldGpa10);
        String msg = String.format(java.util.Locale.US,
                "Da hoan tac sua SV %s: GPA4 %.2f -> %.2f, GPA10 %.2f -> %.2f (Lop: %s, Ten: %s).",
                rec.mssv, rec.newGpa4, rec.oldGpa4, rec.newGpa10, rec.oldGpa10, rec.oldClassName, rec.oldName);
        return new UndoResult("OK", rec, msg);
    }

    public int getUndoCount() {
        return undoStack.size();
    }

    // Tra ve danh sach lich su tu dinh stack xuong (buoc gan nhat o dau)
    public ArrayList<EditRecord> getUndoHistory(int maxItems) {
        ArrayList<EditRecord> list = new ArrayList<>();
        java.util.Iterator<EditRecord> it = undoStack.descendingIterator();
        while (it.hasNext() && list.size() < maxItems) {
            list.add(it.next());
        }
        return list;
    }

    public void clearUndoHistory() {
        undoStack.clear();
    }

    // Tim theo MSSV - O(1) qua bang bam tu cai dat (giu chu ky cu)
    public Student findById(String mssv) {
        ensureCustomTableSynced();
        return customTable.get(mssv);
    }

    // Tim theo MSSV bang bang bam tu cai dat (CustomHashTable) kem thoi gian & so phep so sanh - O(1)
    public SearchAlgorithms.SearchResult findByIdCustomHash(String mssv) {
        ensureCustomTableSynced();
        return SearchAlgorithms.hashTableSearchById(customTable, mssv);
    }

    // Tim theo MSSV bang tim kiem nhi phan (Binary Search tren ban sao da sap theo MSSV) - O(log n)
    public SearchAlgorithms.SearchResult findByIdBinarySearch(String mssv) {
        ensureCustomTableSynced();
        if (sortedByIdDirty || sortedByIdCache == null) {
            sortedByIdCache = SearchAlgorithms.mergeSortById(students);
            sortedByIdDirty = false;
        }
        return SearchAlgorithms.binarySearchById(sortedByIdCache, mssv);
    }

    public CustomHashTable getCustomHashTable() {
        ensureCustomTableSynced();
        return customTable;
    }

    public CustomHashTable.Stats getHashTableStats() {
        ensureCustomTableSynced();
        return customTable.getStats();
    }

    // Tim theo ten (chua tu khoa, khong phan biet hoa thuong) - O(n)
    public ArrayList<Student> findByName(String keyword) {
        ArrayList<Student> result = new ArrayList<>();
        String key = keyword.toLowerCase();
        for (Student s : students) {
            if (s.getName().toLowerCase().contains(key)) {
                result.add(s);
            }
        }
        return result;
    }

    // Top K - O(k): mang da sap xep nen lay k phan tu dau
    public ArrayList<Student> getTopK(int k) {
        ArrayList<Student> result = new ArrayList<>();
        int limit = Math.min(k, students.size());
        for (int i = 0; i < limit; i++) {
            result.add(students.get(i));
        }
        return result;
    }

    // Binary Search - O(log n): tra ve chi so dau tien co gpa4 < threshold
    // => [0, boundary) la nhom gpa4 >= threshold, [boundary, size) la nhom gpa4 < threshold
    private int findBoundary(double threshold) {
        int low = 0;
        int high = students.size();
        while (low < high) {
            int mid = (low + high) / 2;
            if (students.get(mid).getGpa4() >= threshold) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    // Loc theo nguong GPA4 - O(log n + k) voi k la so phan tu trich ra
    // atLeast = true: lay gpa4 >= threshold; false: lay gpa4 < threshold
    public ArrayList<Student> filterByGpa4(double threshold, boolean atLeast) {
        int boundary = findBoundary(threshold);
        ArrayList<Student> result = new ArrayList<>();
        int from = atLeast ? 0 : boundary;
        int to = atLeast ? boundary : students.size();
        for (int i = from; i < to; i++) {
            result.add(students.get(i));
        }
        return result;
    }

    // Thong ke theo lop - O(n + c log c) voi c la so lop
    // Gom: si so, GPA4 TB, GPA10 TB, so SV canh bao hoc vu (GPA4 < 2.0)
    public ArrayList<ClassStat> getClassStatistics() {
        // dung mang double[4] cho moi lop: [0]=count, [1]=sumGpa4, [2]=sumGpa10, [3]=warningCount
        TreeMap<String, double[]> acc = new TreeMap<>();
        for (Student s : students) {
            String cls = s.getClassName();
            double[] stats = acc.get(cls);
            if (stats == null) {
                stats = new double[4];
                acc.put(cls, stats);
            }
            stats[0] += 1;
            stats[1] += s.getGpa4();
            stats[2] += s.getGpa10();
            if (s.getGpa4() < 2.0) {
                stats[3] += 1;
            }
        }

        ArrayList<ClassStat> result = new ArrayList<>(acc.size());
        for (Map.Entry<String, double[]> entry : acc.entrySet()) {
            double[] st = entry.getValue();
            int count = (int) st[0];
            result.add(new ClassStat(
                    entry.getKey(),
                    count,
                    count > 0 ? st[1] / count : 0.0,
                    count > 0 ? st[2] / count : 0.0,
                    (int) st[3]
            ));
        }
        return result;
    }

    public ArrayList<Student> getAll() {
        return students;
    }

    public int size() {
        return students.size();
    }
}
