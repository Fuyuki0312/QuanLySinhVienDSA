import java.util.ArrayList;

public class Sort {

    // Bo tieu chi sap xep nhieu tieu chi (dung cho Merge Sort tu cai dat va cac thuat toan so sanh)
    public enum SortCriteria {
        GPA("GPA4 -> GPA10"),
        CLASS_GPA("Lop -> GPA4 -> GPA10"),
        NAME_ID("Ho ten -> MSSV"),
        MSSV("MSSV");

        public final String label;

        SortCriteria(String label) {
            this.label = label;
        }

        public static SortCriteria fromString(String raw) {
            if (raw == null) return GPA;
            switch (raw.trim().toUpperCase()) {
                case "CLASS_GPA": return CLASS_GPA;
                case "NAME_ID":   return NAME_ID;
                case "MSSV":      return MSSV;
                default:          return GPA;
            }
        }
    }

    // Hàm so sánh mặc định (giảm dần): GPA thang 4 giảm dần -> nếu bằng nhau xét GPA thang 10 giảm dần
    // Trả về < 0 nếu s1 đứng trước s2 | > 0 nếu s1 đứng sau s2 | = 0 nếu bằng nhau
    private static int compareStudents(Student s1, Student s2) {
        int cmpGpa4 = Double.compare(s2.getGpa4(), s1.getGpa4());
        if (cmpGpa4 != 0) {
            return cmpGpa4;
        }
        return Double.compare(s2.getGpa10(), s1.getGpa10());
    }

    // Hàm so sánh có chọn chiều sắp xếp cho tiêu chí mặc định GPA4 -> GPA10
    private static int compareStudents(Student s1, Student s2, boolean ascending) {
        int cmp = compareStudents(s1, s2);
        return ascending ? -cmp : cmp;
    }

    // Hàm so sánh nhiều tiêu chí (dùng chung cho Merge Sort và các thuật toán so sánh):
    // - GPA      : GPA4 -> GPA10 (ascending=false: cao -> thấp; true: thấp -> cao)
    // - CLASS_GPA: Gom theo Lớp A->Z, trong từng lớp xếp GPA4 -> GPA10 theo chiều ascending
    // - NAME_ID  : Tên (không phân biệt hoa thường) -> MSSV (ascending=true: A->Z; false: Z->A)
    // - MSSV     : MSSV (ascending=true: tăng dần; false: giảm dần)
    public static int compareByCriteria(Student s1, Student s2, SortCriteria criteria, boolean ascending) {
        if (criteria == null || criteria == SortCriteria.GPA) {
            return compareStudents(s1, s2, ascending);
        }
        switch (criteria) {
            case CLASS_GPA: {
                int cmpClass = s1.getClassName().compareToIgnoreCase(s2.getClassName());
                if (cmpClass != 0) {
                    return cmpClass; // Luon gom lop A -> Z de moi lop thanh 1 nhom ro rang
                }
                return compareStudents(s1, s2, ascending);
            }
            case NAME_ID: {
                int cmpName = s1.getName().compareToIgnoreCase(s2.getName());
                int cmp = (cmpName != 0) ? cmpName : s1.getMssv().compareTo(s2.getMssv());
                return ascending ? cmp : -cmp;
            }
            case MSSV: {
                int cmp = s1.getMssv().compareTo(s2.getMssv());
                return ascending ? cmp : -cmp;
            }
            default:
                return compareStudents(s1, s2, ascending);
        }
    }

    private static String orderLabel(boolean ascending) {
        return ascending ? "Tang dan" : "Giam dan";
    }

    // ==================== 1. Java Sort (TimSort - O(n log n), Stable) ====================
    public static long javaSort(ArrayList<Student> students) {
        return javaSort(students, false, SortCriteria.GPA);
    }

    public static long javaSort(ArrayList<Student> students, boolean ascending) {
        return javaSort(students, ascending, SortCriteria.GPA);
    }

    public static long javaSort(ArrayList<Student> students, boolean ascending, SortCriteria criteria) {
        ArrayList<Student> arr = new ArrayList<>(students);

        long startTime = System.nanoTime();
        arr.sort((s1, s2) -> compareByCriteria(s1, s2, criteria, ascending));
        long elapsedTime = System.nanoTime() - startTime;

        System.out.printf("Java Sort      [%s | %s]: %.4f ms (%d ns)\n",
                criteria.label, orderLabel(ascending), elapsedTime / 1_000_000.0, elapsedTime);
        return elapsedTime;
    }

    // ==================== 2. Bubble Sort (O(n^2), Stable) ====================
    public static long bubbleSort(ArrayList<Student> students) {
        return bubbleSort(students, false, SortCriteria.GPA);
    }

    public static long bubbleSort(ArrayList<Student> students, boolean ascending) {
        return bubbleSort(students, ascending, SortCriteria.GPA);
    }

    public static long bubbleSort(ArrayList<Student> students, boolean ascending, SortCriteria criteria) {
        ArrayList<Student> arr = new ArrayList<>(students);
        int n = arr.size();

        long startTime = System.nanoTime();
        for (int i = 0; i < n - 1; i++) {
            boolean swapped = false;
            for (int j = 0; j < n - 1 - i; j++) {
                if (compareByCriteria(arr.get(j), arr.get(j + 1), criteria, ascending) > 0) {
                    Student temp = arr.get(j);
                    arr.set(j, arr.get(j + 1));
                    arr.set(j + 1, temp);
                    swapped = true;
                }
            }
            if (!swapped) {
                break;
            }
        }
        long elapsedTime = System.nanoTime() - startTime;

        System.out.printf("Bubble Sort    [%s | %s]: %.4f ms (%d ns)\n",
                criteria.label, orderLabel(ascending), elapsedTime / 1_000_000.0, elapsedTime);
        return elapsedTime;
    }

    // ==================== 3. Selection Sort (O(n^2), Không ổn định) ====================
    public static long selectionSort(ArrayList<Student> students) {
        return selectionSort(students, false, SortCriteria.GPA);
    }

    public static long selectionSort(ArrayList<Student> students, boolean ascending) {
        return selectionSort(students, ascending, SortCriteria.GPA);
    }

    public static long selectionSort(ArrayList<Student> students, boolean ascending, SortCriteria criteria) {
        ArrayList<Student> arr = new ArrayList<>(students);
        int n = arr.size();

        long startTime = System.nanoTime();
        for (int i = 0; i < n - 1; i++) {
            int bestIdx = i;
            for (int j = i + 1; j < n; j++) {
                if (compareByCriteria(arr.get(j), arr.get(bestIdx), criteria, ascending) < 0) {
                    bestIdx = j;
                }
            }
            if (bestIdx != i) {
                Student temp = arr.get(i);
                arr.set(i, arr.get(bestIdx));
                arr.set(bestIdx, temp);
            }
        }
        long elapsedTime = System.nanoTime() - startTime;

        System.out.printf("Selection Sort [%s | %s]: %.4f ms (%d ns)\n",
                criteria.label, orderLabel(ascending), elapsedTime / 1_000_000.0, elapsedTime);
        return elapsedTime;
    }

    // ==================== 4. Insertion Sort (O(n^2), Stable) ====================
    public static long insertionSort(ArrayList<Student> students) {
        return insertionSort(students, false, SortCriteria.GPA);
    }

    public static long insertionSort(ArrayList<Student> students, boolean ascending) {
        return insertionSort(students, ascending, SortCriteria.GPA);
    }

    public static long insertionSort(ArrayList<Student> students, boolean ascending, SortCriteria criteria) {
        ArrayList<Student> arr = new ArrayList<>(students);
        int n = arr.size();

        long startTime = System.nanoTime();
        for (int i = 1; i < n; i++) {
            Student key = arr.get(i);
            int j = i - 1;
            while (j >= 0 && compareByCriteria(arr.get(j), key, criteria, ascending) > 0) {
                arr.set(j + 1, arr.get(j));
                j--;
            }
            arr.set(j + 1, key);
        }
        long elapsedTime = System.nanoTime() - startTime;

        System.out.printf("Insertion Sort [%s | %s]: %.4f ms (%d ns)\n",
                criteria.label, orderLabel(ascending), elapsedTime / 1_000_000.0, elapsedTime);
        return elapsedTime;
    }

    // ==================== 5. Merge Sort tự cài đặt (O(n log n), Stable, nhiều tiêu chí) ====================
    public static long mergeSort(ArrayList<Student> students) {
        return mergeSort(students, false, SortCriteria.GPA);
    }

    public static long mergeSort(ArrayList<Student> students, boolean ascending) {
        return mergeSort(students, ascending, SortCriteria.GPA);
    }

    public static long mergeSort(ArrayList<Student> students, boolean ascending, SortCriteria criteria) {
        Student[] arr = students.toArray(new Student[0]);
        Student[] tmp = new Student[arr.length];

        long startTime = System.nanoTime();
        mergeSortRange(arr, tmp, 0, arr.length - 1, criteria, ascending);
        long elapsedTime = System.nanoTime() - startTime;

        System.out.printf("Merge Sort     [%s | %s]: %.4f ms (%d ns)\n",
                criteria.label, orderLabel(ascending), elapsedTime / 1_000_000.0, elapsedTime);
        return elapsedTime;
    }

    // Tra ve ban sao danh sach da sap xep bang chinh Merge Sort tu cai dat (dung de hien thi ket qua tren Web)
    public static ArrayList<Student> mergeSortCopy(ArrayList<Student> students, boolean ascending, SortCriteria criteria) {
        Student[] arr = students.toArray(new Student[0]);
        Student[] tmp = new Student[arr.length];
        mergeSortRange(arr, tmp, 0, arr.length - 1, criteria, ascending);
        ArrayList<Student> res = new ArrayList<>(arr.length);
        for (Student s : arr) {
            res.add(s);
        }
        return res;
    }

    private static void mergeSortRange(Student[] a, Student[] tmp, int lo, int hi, SortCriteria criteria, boolean ascending) {
        if (lo >= hi) {
            return;
        }
        int mid = lo + (hi - lo) / 2;
        mergeSortRange(a, tmp, lo, mid, criteria, ascending);
        mergeSortRange(a, tmp, mid + 1, hi, criteria, ascending);

        // Tron 2 nua [lo..mid] va [mid+1..hi] giu nguyen tinh on dinh (Stable)
        System.arraycopy(a, lo, tmp, lo, hi - lo + 1);
        int i = lo;
        int j = mid + 1;
        for (int k = lo; k <= hi; k++) {
            if (i > mid) {
                a[k] = tmp[j++];
            } else if (j > hi) {
                a[k] = tmp[i++];
            } else if (compareByCriteria(tmp[j], tmp[i], criteria, ascending) < 0) {
                a[k] = tmp[j++]; // Chi lay phan tu nua phai khi NGAT dung truoc -> giu tinh on dinh
            } else {
                a[k] = tmp[i++];
            }
        }
    }

    // ==================== 6. Quick Sort (Hoare partition, pivot giữa mảng, Không ổn định) ====================
    public static long quickSort(ArrayList<Student> students) {
        return quickSort(students, false, SortCriteria.GPA);
    }

    public static long quickSort(ArrayList<Student> students, boolean ascending) {
        return quickSort(students, ascending, SortCriteria.GPA);
    }

    public static long quickSort(ArrayList<Student> students, boolean ascending, SortCriteria criteria) {
        Student[] arr = students.toArray(new Student[0]);

        long startTime = System.nanoTime();
        try {
            quickSortRange(arr, 0, arr.length - 1, criteria, ascending);
        } catch (StackOverflowError e) {
            System.out.println("Quick Sort     [" + criteria.label + " | " + orderLabel(ascending)
                    + "]: TRAN STACK (de quy qua sau voi " + arr.length + " phan tu), bo qua.");
            return -1;
        }
        long elapsedTime = System.nanoTime() - startTime;

        System.out.printf("Quick Sort     [%s | %s]: %.4f ms (%d ns)\n",
                criteria.label, orderLabel(ascending), elapsedTime / 1_000_000.0, elapsedTime);
        return elapsedTime;
    }

    private static void quickSortRange(Student[] a, int lo, int hi, SortCriteria criteria, boolean ascending) {
        if (lo >= hi) {
            return;
        }
        Student pivot = a[lo + (hi - lo) / 2];
        int i = lo;
        int j = hi;
        while (i <= j) {
            while (compareByCriteria(a[i], pivot, criteria, ascending) < 0) {
                i++;
            }
            while (compareByCriteria(a[j], pivot, criteria, ascending) > 0) {
                j--;
            }
            if (i <= j) {
                Student temp = a[i];
                a[i] = a[j];
                a[j] = temp;
                i++;
                j--;
            }
        }
        quickSortRange(a, lo, j, criteria, ascending);
        quickSortRange(a, i, hi, criteria, ascending);
    }

    // ==================== 7. Heap Sort (Max-heap - O(n log n), O(1) phụ, Không ổn định) ====================
    public static long heapSort(ArrayList<Student> students) {
        return heapSort(students, false, SortCriteria.GPA);
    }

    public static long heapSort(ArrayList<Student> students, boolean ascending) {
        return heapSort(students, ascending, SortCriteria.GPA);
    }

    public static long heapSort(ArrayList<Student> students, boolean ascending, SortCriteria criteria) {
        Student[] arr = students.toArray(new Student[0]);

        long startTime = System.nanoTime();
        heapSortArray(arr, criteria, ascending);
        long elapsedTime = System.nanoTime() - startTime;

        System.out.printf("Heap Sort      [%s | %s]: %.4f ms (%d ns)\n",
                criteria.label, orderLabel(ascending), elapsedTime / 1_000_000.0, elapsedTime);
        return elapsedTime;
    }

    private static void heapSortArray(Student[] a, SortCriteria criteria, boolean ascending) {
        int n = a.length;
        for (int i = n / 2 - 1; i >= 0; i--) {
            siftDown(a, n, i, criteria, ascending);
        }
        for (int end = n - 1; end > 0; end--) {
            Student temp = a[0];
            a[0] = a[end];
            a[end] = temp;
            siftDown(a, end, 0, criteria, ascending);
        }
    }

    private static void siftDown(Student[] a, int size, int i, SortCriteria criteria, boolean ascending) {
        while (true) {
            int left = 2 * i + 1;
            int right = left + 1;
            int largest = i;
            if (left < size && compareByCriteria(a[left], a[largest], criteria, ascending) > 0) {
                largest = left;
            }
            if (right < size && compareByCriteria(a[right], a[largest], criteria, ascending) > 0) {
                largest = right;
            }
            if (largest == i) {
                return;
            }
            Student temp = a[i];
            a[i] = a[largest];
            a[largest] = temp;
            i = largest;
        }
    }

    // ==================== 8. Counting Sort (O(n + K), Stable — áp dụng cho tiêu chí GPA4 -> GPA10) ====================
    public static long countingSort(ArrayList<Student> students) {
        return countingSort(students, false);
    }

    public static long countingSort(ArrayList<Student> students, boolean ascending) {
        Student[] arr = students.toArray(new Student[0]);

        long startTime = System.nanoTime();
        Student[] sorted = countingSortArray(arr, ascending);
        long elapsedTime = System.nanoTime() - startTime;

        System.out.printf("Counting Sort  [GPA4 -> GPA10 | %s]: %.4f ms (%d ns)\n",
                orderLabel(ascending), elapsedTime / 1_000_000.0, elapsedTime);
        return elapsedTime;
    }

    private static Student[] countingSortArray(Student[] a, boolean ascending) {
        Student[] byGpa10 = countingPass(a, false, ascending);
        return countingPass(byGpa10, true, ascending);
    }

    private static Student[] countingPass(Student[] src, boolean useGpa4, boolean ascending) {
        int n = src.length;
        int[] keys = new int[n];
        int maxKey = 0;
        for (int i = 0; i < n; i++) {
            double gpa = useGpa4 ? src[i].getGpa4() : src[i].getGpa10();
            keys[i] = Math.max(0, (int) Math.round(gpa * 100));
            if (keys[i] > maxKey) {
                maxKey = keys[i];
            }
        }

        int[] count = new int[maxKey + 1];
        for (int i = 0; i < n; i++) {
            count[keys[i]]++;
        }

        int total = 0;
        if (ascending) {
            for (int k = 0; k <= maxKey; k++) {
                int c = count[k];
                count[k] = total;
                total += c;
            }
        } else {
            for (int k = maxKey; k >= 0; k--) {
                int c = count[k];
                count[k] = total;
                total += c;
            }
        }

        Student[] dst = new Student[n];
        for (int i = 0; i < n; i++) {
            dst[count[keys[i]]++] = src[i];
        }
        return dst;
    }
}
