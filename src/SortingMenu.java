import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Scanner;

/**
 * Phan C: Giao dien console cua Sorting Menu.
 * Cach dung tu Main (giong ExperimentMode): SortingMenu.showMenu(students, studentMap, backStack, sc)
 * - Ham chi hien thi 1 lan menu, xu ly 1 lua chon roi tra ve; Main lap lai theo backStack.
 * - Chon 0: tu goi backStack.pollLast() (Main KHONG pop them).
 * - Cac ham sort chay tren BAN SAO, khong lam thay doi danh sach goc.
 */
public class SortingMenu {

    // Mac dinh sap xep giam dan theo GPA4 -> GPA10; co the doi chieu (muc 10) va doi tieu chi (muc 11)
    private static boolean ascending = false;
    private static Sort.SortCriteria criteria = Sort.SortCriteria.GPA;

    public static void showMenu(
            ArrayList<Student> students,
            HashMap<String, Student> studentMap,
            ArrayDeque<String> backStack,
            Scanner sc) {

        System.out.println("\n===== SORTING MENU =====");
        System.out.println("So luong sinh vien hien co: " + students.size());
        System.out.println("Tieu chi sap xep          : " + criteria.label);
        System.out.println("Chieu sap xep hien tai    : " + (ascending ? "Tang dan (^)" : "Giam dan (v)"));
        System.out.println("1. Java Sort");
        System.out.println("2. Bubble Sort");
        System.out.println("3. Selection Sort");
        System.out.println("4. Insertion Sort");
        System.out.println("5. Merge Sort (tu cai dat, on dinh)");
        System.out.println("6. Quick Sort");
        System.out.println("7. Heap Sort");
        System.out.println("8. Counting Sort (chi ho tro GPA4 -> GPA10)");
        System.out.println("9. Doi chieu sap xep (Giam dan <-> Tang dan)");
        System.out.println("10. Doi tieu chi sap xep (GPA / Lop->GPA / Ten->MSSV / MSSV)");
        System.out.println("0. Back");

        int choice = readValidChoice(sc, 0, 11);

        if (choice == 0) {
            backStack.pollLast();
            return;
        }

        if (choice == 10) {
            ascending = !ascending;
            System.out.println("Da chuyen chieu sap xep sang: " + (ascending ? "Tang dan" : "Giam dan") + ".");
            return;
        }

        if (choice == 11) {
            System.out.println("Chon tieu chi sap xep:");
            System.out.println("1. GPA4 -> GPA10 (mac dinh)");
            System.out.println("2. Lop -> GPA4 -> GPA10");
            System.out.println("3. Ho ten -> MSSV");
            System.out.println("4. MSSV");
            int c = readValidChoice(sc, 1, 4);
            switch (c) {
                case 1: criteria = Sort.SortCriteria.GPA; break;
                case 2: criteria = Sort.SortCriteria.CLASS_GPA; break;
                case 3: criteria = Sort.SortCriteria.NAME_ID; break;
                case 4: criteria = Sort.SortCriteria.MSSV; break;
            }
            System.out.println("Da chuyen tieu chi sang: " + criteria.label);
            return;
        }

        if (choice == 9) {
            // TODO (thanh vien phu trach nut All): goi ham chay tat ca thuat toan o day.
            // Ten ham do nguoi phu trach tu dat; menu nay khong tu y goi ham nao khac.
            System.out.println("Chuc nang All dang duoc phat trien.");
            return;
        }

        if (students.isEmpty()) {
            System.out.println("Danh sach sinh vien dang trong, khong co gi de sap xep.");
            return;
        }

        if (choice == 8 && criteria != Sort.SortCriteria.GPA) {
            System.out.println("Luu y: Counting Sort chi ho tro tieu chi GPA4 -> GPA10 (khoa so nguyen). Hay doi tieu chi ve GPA hoac chon Merge Sort.");
            return;
        }

        System.out.println("\nKet qua do thoi gian tren " + students.size() + " sinh vien (" + criteria.label + " | " + (ascending ? "Tang dan" : "Giam dan") + "):");
        switch (choice) {
            case 1: Sort.javaSort(students, ascending, criteria); break;
            case 2: Sort.bubbleSort(students, ascending, criteria); break;
            case 3: Sort.selectionSort(students, ascending, criteria); break;
            case 4: Sort.insertionSort(students, ascending, criteria); break;
            case 5: Sort.mergeSort(students, ascending, criteria); break;
            case 6: Sort.quickSort(students, ascending, criteria); break;
            case 7: Sort.heapSort(students, ascending, criteria); break;
            case 8: Sort.countingSort(students, ascending); break;
        }
    }

    // Doc 1 so nguyen trong [min, max], lap lai den khi hop le (khong bao gio nem exception)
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
