import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Scanner;

/**
 * Chuong trinh chinh: dieu huong bang backStack (ArrayDeque<String>).
 * Cac man hinh: MAIN, MANAGING, EXPERIMENT, SORTING.
 * - Nhap 0 o bat ky man hinh nao => xoa phan tu cuoi cua backStack; backStack rong => thoat chuong trinh.
 * - ManagingMenuHandler.start(...) (Phan A) chi return khi nguoi dung chon 0, nen Main tu pop.
 * - ExperimentMode.showMenu(...) (Phan B) va SortingMenu.showMenu(...) (Phan C) tu xu ly backStack, Main KHONG pop them.
 */
public class Main {

    public static void main(String[] args) {
        ArrayList<Student> students = new ArrayList<>();
        HashMap<String, Student> studentMap = new HashMap<>();
        ArrayDeque<String> backStack = new ArrayDeque<>();
        Scanner sc = new Scanner(System.in);

        backStack.addLast("MAIN");

        while (!backStack.isEmpty()) {
            String currentScreen = backStack.peekLast();

            switch (currentScreen) {
                case "MAIN":
                    showMainMenu(backStack, sc);
                    break;
                case "MANAGING":
                    // Dam bao tien dieu kien cua Phan A: danh sach phai giam dan theo GPA4 -> GPA10
                    // (khac phuc truong hop vua sinh SV ngau nhien o Experiment Mode ma khong can sua code A/B)
                    ensureSortedForManaging(students);
                    ManagingMenuHandler.start(students, studentMap, sc);
                    backStack.pollLast();
                    break;
                case "EXPERIMENT":
                    ExperimentMode.showMenu(students, studentMap, backStack, sc);
                    break;
                case "SORTING":
                    SortingMenu.showMenu(students, studentMap, backStack, sc);
                    break;
                case "SEARCH_BENCH":
                    SearchBenchmarkMenu.showMenu(students, backStack, sc);
                    break;
                default:
                    System.out.println("Man hinh khong xac dinh: " + currentScreen);
                    backStack.pollLast();
            }
        }

        System.out.println("\nbackStack da rong -> Chuong trinh ket thuc.");
        sc.close();
    }

    private static void showMainMenu(ArrayDeque<String> backStack, Scanner sc) {
        System.out.println("\n===== STUDENT MANAGEMENT SYSTEM =====");
        System.out.println("1. Managing Mode");
        System.out.println("2. Experiment Mode");
        System.out.println("3. Search Benchmark (So sanh tim kiem 100,000 SV)");
        System.out.println("0. Thoat");

        int choice = readValidChoice(sc, 0, 3);
        switch (choice) {
            case 1:
                backStack.addLast("MANAGING");
                break;
            case 2:
                backStack.addLast("EXPERIMENT");
                break;
            case 3:
                backStack.addLast("SEARCH_BENCH");
                break;
            case 0:
                backStack.pollLast();
                break;
        }
    }

    // Kiem tra va sap xep lai danh sach giam dan (GPA4 -> GPA10) neu chua dung thu tu.
    // Giu nguyen tien dieu kien cho StudentManager (Binary Search, Top K, loc GPA4) ma khong sua code Phan A/B.
    private static void ensureSortedForManaging(ArrayList<Student> students) {
        if (students.size() <= 1 || isSortedDescending(students)) {
            return;
        }
        System.out.println("\nDang tu dong sap xep lai " + students.size()
                + " sinh vien (GPA4 giam dan -> GPA10 giam dan) de dam bao dieu kien Managing Mode...");
        long start = System.nanoTime();
        students.sort((s1, s2) -> {
            int cmp = Double.compare(s2.getGpa4(), s1.getGpa4());
            return (cmp != 0) ? cmp : Double.compare(s2.getGpa10(), s1.getGpa10());
        });
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println("Da sap xep lai xong (" + ms + " ms).");
    }

    private static boolean isSortedDescending(ArrayList<Student> students) {
        for (int i = 1; i < students.size(); i++) {
            Student prev = students.get(i - 1);
            Student curr = students.get(i);
            if (prev.getGpa4() < curr.getGpa4()
                    || (prev.getGpa4() == curr.getGpa4() && prev.getGpa10() < curr.getGpa10())) {
                return false;
            }
        }
        return true;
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
}
