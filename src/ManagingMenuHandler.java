import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Scanner;

/** Giao dien console cua Managing Mode. Cong vao: start(students, studentMap, scanner). */
public class ManagingMenuHandler {

    // Cong vao duy nhat: KHONG dong scanner, KHONG System.exit
    public static void start(ArrayList<Student> students, HashMap<String, Student> studentMap, Scanner scanner) {
        StudentManager manager = new StudentManager(students, studentMap);
        while (true) {
            printMenu(manager.getUndoCount());
            int choice = readInt(scanner, "Chon chuc nang: ");
            switch (choice) {
                case 1: displayAll(manager); break;
                case 2: addStudent(manager, scanner); break;
                case 3: deleteStudent(manager, scanner); break;
                case 4: adjustStudent(manager, scanner); break;
                case 5: searchById(manager, scanner); break;
                case 6: searchByName(manager, scanner); break;
                case 7: filterMenu(manager, scanner); break;
                case 8: showClassStats(manager); break;
                case 9: importCsv(manager, scanner); break;
                case 10: exportCsvReport(manager, scanner); break;
                case 11: undoLastEdit(manager); break;
                case 0: return;
                default: System.out.println("Lua chon khong hop le, vui long chon lai.");
            }
        }
    }

    private static void printMenu(int undoCount) {
        System.out.println();
        System.out.println("===== MANAGING MODE =====");
        System.out.println("1. Hien thi danh sach sinh vien");
        System.out.println("2. Them sinh vien moi");
        System.out.println("3. Xoa sinh vien theo MSSV");
        System.out.println("4. Cap nhat thong tin sinh vien");
        System.out.println("5. Tim sinh vien theo MSSV");
        System.out.println("6. Tim sinh vien theo ten");
        System.out.println("7. Loc Top K / Canh bao GPA");
        System.out.println("8. Thong ke theo lop");
        System.out.println("9. Doc du lieu tu file CSV");
        System.out.println("10. Xuat bao cao ra file CSV");
        System.out.println("11. Hoan tac sua diem gan nhat (Undo: " + undoCount + ")");
        System.out.println("0. Quay lai menu chinh");
    }

    // ---------- Chuc nang ----------

    private static void displayAll(StudentManager manager) {
        if (manager.size() == 0) {
            System.out.println("Danh sach sinh vien dang trong.");
            return;
        }
        printTable(manager.getAll());
    }

    private static void addStudent(StudentManager manager, Scanner scanner) {
        String mssv = readNonEmptyString(scanner, "Nhap MSSV: ");
        if (manager.findById(mssv) != null) {
            System.out.println("Loi: MSSV " + mssv + " da ton tai, khong them.");
            return;
        }
        String name = readNonEmptyString(scanner, "Nhap ho ten: ");
        String className = readNonEmptyString(scanner, "Nhap lop (vd: 25110A): ");
        double gpa4 = readDoubleInRange(scanner, "Nhap GPA he 4 (0.0 - 4.0): ", 0.0, 4.0);
        double gpa10 = readDoubleInRange(scanner, "Nhap GPA he 10 (0.0 - 10.0): ", 0.0, 10.0);
        if (manager.addStudent(mssv, name, className, gpa4, gpa10)) {
            System.out.println("Da them sinh vien thanh cong.");
        } else {
            System.out.println("Loi: MSSV da ton tai.");
        }
    }

    private static void deleteStudent(StudentManager manager, Scanner scanner) {
        String mssv = readNonEmptyString(scanner, "Nhap MSSV can xoa: ");
        if (manager.deleteStudent(mssv)) {
            System.out.println("Da xoa sinh vien " + mssv + ".");
        } else {
            System.out.println("Khong tim thay sinh vien co MSSV " + mssv + ".");
        }
    }

    private static void adjustStudent(StudentManager manager, Scanner scanner) {
        String mssv = readNonEmptyString(scanner, "Nhap MSSV can cap nhat: ");
        Student target = manager.findById(mssv);
        if (target == null) {
            System.out.println("Khong tim thay sinh vien co MSSV " + mssv + ".");
            return;
        }
        System.out.println("Thong tin hien tai:");
        printStudentDetail(target);
        String newName = readNonEmptyString(scanner, "Nhap ten moi: ");
        String newClass = readNonEmptyString(scanner, "Nhap lop moi (hien tai: " + target.getClassName() + "): ");
        double newGpa4 = readDoubleInRange(scanner, "Nhap GPA he 4 moi (0.0 - 4.0): ", 0.0, 4.0);
        double newGpa10 = readDoubleInRange(scanner, "Nhap GPA he 10 moi (0.0 - 10.0): ", 0.0, 10.0);
        manager.updateStudent(mssv, newName, newClass, newGpa4, newGpa10);
        System.out.println("Cap nhat thanh cong.");
    }

    private static void searchById(StudentManager manager, Scanner scanner) {
        System.out.println("Chon phuong phap tim theo MSSV:");
        System.out.println("1. Bang bam tu cai dat (CustomHashTable - O(1))");
        System.out.println("2. Tim kiem nhi phan theo MSSV (Binary Search - O(log n))");
        int method = readInt(scanner, "Chon (1 hoac 2): ");
        if (method != 1 && method != 2) {
            System.out.println("Lua chon khong hop le.");
            return;
        }
        String mssv = readNonEmptyString(scanner, "Nhap MSSV can tim: ");
        SearchAlgorithms.SearchResult res = (method == 1)
                ? manager.findByIdCustomHash(mssv)
                : manager.findByIdBinarySearch(mssv);

        if (res.student == null) {
            System.out.println("Khong tim thay sinh vien co MSSV " + mssv + ".");
        } else {
            printStudentDetail(res.student);
        }
        System.out.printf("Phuong phap: %s (%s) | Thoi gian: %.4f ms (%d ns) | So phep so sanh: %d%n",
                res.methodName, res.complexity, res.elapsedNs / 1_000_000.0, res.elapsedNs, res.comparisons);
        if (method == 1) {
            CustomHashTable.Stats st = manager.getHashTableStats();
            System.out.printf("CustomHashTable: size=%d, buckets=%d, loadFactor=%.2f, collisions=%d, maxChain=%d%n",
                    st.size, st.capacity, st.loadFactor, st.collisions, st.maxChainLength);
        }
    }

    private static void searchByName(StudentManager manager, Scanner scanner) {
        String keyword = readNonEmptyString(scanner, "Nhap tu khoa ten: ");
        ArrayList<Student> result = manager.findByName(keyword);
        if (result.isEmpty()) {
            System.out.println("Khong co sinh vien nao co ten chua \"" + keyword + "\".");
        } else {
            System.out.println("Tim thay " + result.size() + " sinh vien:");
            printTable(result);
        }
    }

    private static void filterMenu(StudentManager manager, Scanner scanner) {
        System.out.println("7.1. Top K sinh vien GPA cao nhat");
        System.out.println("7.2. Loc sinh vien theo nguong GPA 4");
        int sub = readInt(scanner, "Chon (1 hoac 2): ");
        if (sub == 1) {
            int k = readInt(scanner, "Nhap K (>= 1): ");
            if (k < 1) {
                System.out.println("K phai >= 1.");
                return;
            }
            ArrayList<Student> result = manager.getTopK(k);
            if (result.isEmpty()) {
                System.out.println("Danh sach dang trong.");
            } else {
                System.out.println("Top " + result.size() + " sinh vien:");
                printTable(result);
            }
        } else if (sub == 2) {
            double x = readDoubleInRange(scanner, "Nhap nguong X (0.0 - 4.0): ", 0.0, 4.0);
            System.out.println("1. Lay GPA4 >= X (xet hoc bong)");
            System.out.println("2. Lay GPA4 < X (canh bao hoc vu)");
            int mode = readInt(scanner, "Chon (1 hoac 2): ");
            if (mode != 1 && mode != 2) {
                System.out.println("Lua chon khong hop le.");
                return;
            }
            ArrayList<Student> result = manager.filterByGpa4(x, mode == 1);
            if (result.isEmpty()) {
                System.out.println("Khong co sinh vien nao thoa dieu kien.");
            } else {
                System.out.println("Co " + result.size() + " sinh vien thoa dieu kien:");
                printTable(result);
            }
        } else {
            System.out.println("Lua chon khong hop le.");
        }
    }

    private static void showClassStats(StudentManager manager) {
        ArrayList<StudentManager.ClassStat> stats = manager.getClassStatistics();
        if (stats.isEmpty()) {
            System.out.println("Danh sach sinh vien dang trong, chua co du lieu thong ke.");
            return;
        }
        System.out.println("\n--- THONG KE THEO LOP ---");
        System.out.printf("%-12s %-10s %-10s %-10s %-16s%n",
                "Lop", "Si so", "GPA4 TB", "GPA10 TB", "Canh bao (<2.0)");
        System.out.println("-----------------------------------------------------------------");
        for (StudentManager.ClassStat st : stats) {
            System.out.printf("%-12s %-10d %-10.2f %-10.2f %-16d%n",
                    st.className, st.count, st.avgGpa4, st.avgGpa10, st.warningCount);
        }
    }

    private static void importCsv(StudentManager manager, Scanner scanner) {
        System.out.print("Nhap duong dan file CSV (Enter de dung sample_students.csv): ");
        String line = scanner.nextLine().trim();
        Path path = Paths.get(line.isEmpty() ? "sample_students.csv" : line);
        try {
            CsvReportHelper.ImportResult res = CsvReportHelper.importFromFile(path, manager);
            System.out.println("Doc CSV xong: them " + res.added
                    + ", bo qua trung MSSV " + res.duplicates
                    + ", dong loi " + res.invalid + ".");
        } catch (IOException e) {
            System.out.println("Loi doc file CSV (" + path + "): " + e.getMessage());
        }
    }

    private static void exportCsvReport(StudentManager manager, Scanner scanner) {
        if (manager.size() == 0) {
            System.out.println("Danh sach sinh vien dang trong, khong co du lieu de xuat bao cao.");
            return;
        }
        System.out.print("Nhap ten file bao cao CSV (Enter de dung bao_cao_sinh_vien.csv): ");
        String line = scanner.nextLine().trim();
        Path path = Paths.get(line.isEmpty() ? "bao_cao_sinh_vien.csv" : line);
        try {
            CsvReportHelper.exportReportToFile(path, manager);
            System.out.println("Da xuat bao cao CSV thanh cong tai: " + path.toAbsolutePath());
        } catch (IOException e) {
            System.out.println("Loi xuat file CSV: " + e.getMessage());
        }
    }

    private static void undoLastEdit(StudentManager manager) {
        StudentManager.UndoResult res = manager.undoLastUpdate();
        System.out.println(res.message);
    }

    // ---------- In an ----------

    private static void printTable(ArrayList<Student> list) {
        String format = "%-5s %-12s %-26s %-10s %-8s %-8s%n";
        System.out.printf(format, "STT", "MSSV", "Ho ten", "Lop", "GPA 4", "GPA 10");
        System.out.println("----------------------------------------------------------------------------");
        for (int i = 0; i < list.size(); i++) {
            Student s = list.get(i);
            System.out.printf("%-5d %-12s %-26s %-10s %-8.2f %-8.2f%n",
                    i + 1, s.getMssv(), s.getName(), s.getClassName(), s.getGpa4(), s.getGpa10());
        }
    }

    private static void printStudentDetail(Student s) {
        System.out.println("MSSV   : " + s.getMssv());
        System.out.println("Ho ten : " + s.getName());
        System.out.println("Lop    : " + s.getClassName());
        System.out.println("GPA 4  : " + s.getGpa4());
        System.out.println("GPA 10 : " + s.getGpa10());
    }

    // ---------- Doc du lieu an toan (doc ca dong, khong bao gio nem InputMismatchException) ----------

    private static int readInt(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Vui long nhap so nguyen hop le.");
            }
        }
    }

    private static double readDouble(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim().replace(',', '.');
            try {
                double value = Double.parseDouble(line);
                if (Double.isNaN(value) || Double.isInfinite(value)) {
                    System.out.println("Gia tri khong hop le.");
                    continue;
                }
                return value;
            } catch (NumberFormatException e) {
                System.out.println("Vui long nhap so thuc hop le.");
            }
        }
    }

    private static double readDoubleInRange(Scanner scanner, String prompt, double min, double max) {
        while (true) {
            double value = readDouble(scanner, prompt);
            if (value >= min && value <= max) {
                return value;
            }
            System.out.println("Gia tri phai nam trong khoang " + min + " den " + max + ".");
        }
    }

    private static String readNonEmptyString(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            if (!line.isEmpty()) {
                return line;
            }
            System.out.println("Khong duoc de trong.");
        }
    }

    // ---------- Chay doc lap voi du lieu mau (da sap xep dung quy tac) ----------

    public static void main(String[] args) {
        ArrayList<Student> students = new ArrayList<>();
        HashMap<String, Student> studentMap = new HashMap<>();
        Scanner scanner = new Scanner(System.in);

        Student[] sample = {
            new Student("25110001", "Nguyen Van An",   "25110A", 3.80, 9.2),
            new Student("25110002", "Tran Thi Binh",   "25110A", 3.80, 9.0), // trung gpa4, gpa10 thap hon
            new Student("25110003", "Le Hoang Cuong",  "25110B", 3.50, 8.6),
            new Student("25110004", "Pham Minh Duc",   "25110B", 3.20, 8.1),
            new Student("25110005", "Vo Thi Em",       "25110B", 3.20, 7.9), // trung gpa4, gpa10 thap hon
            new Student("25110006", "Dang Quoc Phong", "25110C", 2.80, 7.4),
            new Student("25110007", "Bui Thu Giang",   "25110C", 2.40, 6.8),
            new Student("25110008", "Do Van Hung",     "25110C", 1.90, 5.9)
        };
        for (Student s : sample) {
            students.add(s);
            studentMap.put(s.getMssv(), s);
        }

        start(students, studentMap, scanner);
        System.out.println("Ket thuc chuong trinh (che do chay doc lap).");
    }
}
