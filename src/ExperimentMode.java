import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Random;
import java.util.Scanner;

public class ExperimentMode {
    private static int autoId = 1;
    private static final String[] SIMULATED_CLASSES = {
            "25110A", "25110B", "25110C", "25110D", "25110E",
            "25110F", "25110G", "25110H", "25110I", "25110J"
    };

    public static void showMenu(
            ArrayList<Student> students,
            HashMap<String, Student> studentMap,
            ArrayDeque<String> backStack,
            Scanner sc) {

        System.out.println("\n===== EXPERIMENT MODE =====");
        System.out.println("So luong sinh vien hien co: " + students.size());
        System.out.println("1. Display first 20 students");
        System.out.println("2. Add 100,000 simulated students");
        System.out.println("3. Add 1,000,000 simulated students");
        System.out.println("4. Add 5,000,000 simulated students");
        System.out.println("5. Sort");
        System.out.println("0. Back");

        int choice = readValidChoice(sc, 0, 5);

        switch (choice) {
            case 1:
                displayFirst20Students(students);
                break;
            case 2:
                addSimulatedStudents(100_000, students, studentMap);
                break;
            case 3:
                addSimulatedStudents(1_000_000, students, studentMap);
                break;
            case 4:
                addSimulatedStudents(5_000_000, students, studentMap);
                break;
            case 5:
                backStack.addLast("SORTING");
                break;
            case 0:
                backStack.pollLast();
                break;
        }
    }

    private static int readValidChoice(Scanner sc, int min, int max) {
        while (true) {
            System.out.print("Nhap lua chon (" + min + "-" + max + "): ");
            String input = sc.nextLine().trim();
            try {
                int choice = Integer.parseInt(input);
                if (choice >= min && choice <= max) {
                    return choice;
                }
                System.out.println("Loi: Vui long nhap so tu " + min + " den " + max + "!");
            } catch (NumberFormatException e) {
                System.out.println("Loi: Input khong hop le! Vui long nhap so nguyen.");
            }
        }
    }

    // Da dong bo dinh dang bang voi ManagingMenuHandler (khong phu thuoc toString)
    private static void displayFirst20Students(ArrayList<Student> students) {
        if (students.isEmpty()) {
            System.out.println("Danh sach sinh vien dang trong.");
            return;
        }

        int limit = Math.min(20, students.size());
        System.out.println("\n--- DANH SACH " + limit + " SINH VIEN DAU TIEN ---");
        System.out.printf("%-5s %-12s %-26s %-10s %-8s %-8s%n", "STT", "MSSV", "Ho ten", "Lop", "GPA 4", "GPA 10");
        System.out.println("----------------------------------------------------------------------------");
        for (int i = 0; i < limit; i++) {
            Student s = students.get(i);
            System.out.printf("%-5d %-12s %-26s %-10s %-8.2f %-8.2f%n",
                    i + 1, s.getMssv(), s.getName(), s.getClassName(), s.getGpa4(), s.getGpa10());
        }
    }

    private static void addSimulatedStudents(
            int count,
            ArrayList<Student> students,
            HashMap<String, Student> studentMap) {

        System.out.println("Dang sinh " + count + " sinh vien gia lap, vui long cho...");
        long startTime = System.nanoTime();

        Random rand = new Random();
        students.ensureCapacity(students.size() + count);

        int added = 0;
        while (added < count) {
            String mssv = String.format("SV%07d", autoId++);
            if (!studentMap.containsKey(mssv)) {
                String name = "Student_" + mssv;
                String className = SIMULATED_CLASSES[rand.nextInt(SIMULATED_CLASSES.length)];
                double gpa = rand.nextDouble();
                double gpa4 = Math.round(gpa * 400.0) / 100.0;
                double gpa10 = Math.round(gpa * 1000.0) / 100.0;

                Student newStudent = new Student(mssv, name, className, gpa4, gpa10);
                students.add(newStudent);
                studentMap.put(mssv, newStudent);
                added++;
            }
        }

        long elapsedMs = (System.nanoTime() - startTime) / 1_000_000;
        System.out.println("Da them thanh cong " + count + " sinh vien (Thoi gian: " + elapsedMs + " ms).");
    }
    // Hàm main chạy test độc lập Phần B
    public static void main(String[] args) {
        ArrayList<Student> students = new ArrayList<>();
        HashMap<String, Student> studentMap = new HashMap<>();
        ArrayDeque<String> backStack = new ArrayDeque<>();
        Scanner sc = new Scanner(System.in);

        // Nạp sẵn 4 sinh viên mẫu để test tiêu chí GPA4 -> GPA10 -> Stable
        Student[] samples = {
                new Student("TEST01", "Nguyen Van A", 3.50, 8.20),
                new Student("TEST02", "Tran Thi B",   3.80, 9.00),
                new Student("TEST03", "Le Van C",     3.50, 8.90),
                new Student("TEST04", "Pham Thi D",   3.50, 8.90)
        };
        for (Student s : samples) {
            students.add(s);
            studentMap.put(s.getMssv(), s);
        }

        backStack.addLast("EXPERIMENT");

        while (!backStack.isEmpty()) {
            String currentScreen = backStack.peekLast();

            if (currentScreen.equals("EXPERIMENT")) {
                showMenu(students, studentMap, backStack, sc);
            } else if (currentScreen.equals("SORTING")) {
                System.out.println("\n--- [GIA LAP] SORTING MENU (PHAN C) ---");
                System.out.println("1. Test tat ca 4 ham Sort cua Phan B");
                System.out.println("0. Back (Quay lai Experiment Mode)");
                int opt = readValidChoice(sc, 0, 1);

                if (opt == 1) {
                    System.out.println("\nKet qua do thoi gian tren " + students.size() + " sinh vien:");
                    Sort.javaSort(students);
                    Sort.insertionSort(students);
                    Sort.selectionSort(students);
                    Sort.bubbleSort(students);
                } else {
                    backStack.pollLast();
                }
            }
        }

        System.out.println("\nbackStack da rong -> Chuong trinh ket thuc an toan!");
        sc.close();
    }
}
