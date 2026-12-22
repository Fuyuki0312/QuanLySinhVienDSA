import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Scanner;

/**
 * Man hinh console rieng de so sanh 4 phuong phap tim kiem theo MSSV tren >= 100,000 sinh vien.
 * Tu xu ly backStack khi chon 0 (Main khong pop them).
 */
public class SearchBenchmarkMenu {

    private static final int MIN_STUDENTS = 100_000;

    public static void showMenu(
            ArrayList<Student> students,
            ArrayDeque<String> backStack,
            Scanner sc) {

        System.out.println("\n===== SEARCH BENCHMARK (SO SANH TIM KIEM 100,000 SV) =====");
        System.out.println("So luong sinh vien hien co: " + students.size());
        if (students.size() < MIN_STUDENTS) {
            System.out.println("[!] Danh sach chua du 100,000 sinh vien.");
            System.out.println("    Hay quay lai Menu chinh -> Experiment Mode de sinh it nhat 100,000 SV truoc.");
        }
        System.out.println("1. Chay so sanh 4 cach tim kiem (1,000 truy van MSSV)");
        System.out.println("0. Back");

        int choice = readValidChoice(sc, 0, 1);
        if (choice == 0) {
            backStack.pollLast();
            return;
        }

        if (students.size() < MIN_STUDENTS) {
            System.out.println("Khong the chay: can it nhat 100,000 sinh vien (hien co " + students.size() + ").");
            return;
        }

        System.out.println("\nDang chay benchmark 4 phuong phap tim kiem tren " + students.size() + " sinh vien...");
        SearchAlgorithms.BenchmarkReport report = SearchAlgorithms.runBenchmark(students, 1000);

        System.out.printf("%n%-30s %-10s %12s %12s %12s %12s%n",
                "Phuong phap", "Do phuc tap", "Chuan bi(ms)", "Tim(ms)", "TB(us/lan)", "So sanh TB");
        System.out.println("---------------------------------------------------------------------------------------------");
        for (SearchAlgorithms.BenchmarkItem it : report.items) {
            System.out.printf("%-30s %-10s %12.2f %12.4f %12.3f %12.1f%n",
                    it.name, it.complexity,
                    it.setupNs / 1_000_000.0,
                    it.searchTotalNs / 1_000_000.0,
                    it.avgMicros,
                    it.avgComparisons);
        }
        CustomHashTable.Stats hs = report.hashStats;
        System.out.printf("%nCustomHashTable: size=%d, buckets=%d, loadFactor=%.2f, collisions=%d, maxChain=%d%n",
                hs.size, hs.capacity, hs.loadFactor, hs.collisions, hs.maxChainLength);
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
