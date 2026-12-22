import java.util.ArrayList;
import java.util.HashMap;
import java.util.Random;

/**
 * Cac thuat toan tim kiem sinh vien theo MSSV (tu cai dat):
 * 1. Tim kiem tuyen tinh (Linear Search) - O(n)
 * 2. Tim kiem nhi phan theo MSSV (Binary Search tren mang da sap xep bang Merge Sort tu cai dat) - O(log n)
 * 3. Tim kiem bang bang bam tu cai dat (CustomHashTable) - O(1) trung binh
 */
public class SearchAlgorithms {

    public static class SearchResult {
        public final Student student;
        public final String methodName;
        public final String complexity;
        public final long elapsedNs;
        public final int comparisons;

        public SearchResult(Student student, String methodName, String complexity, long elapsedNs, int comparisons) {
            this.student = student;
            this.methodName = methodName;
            this.complexity = complexity;
            this.elapsedNs = elapsedNs;
            this.comparisons = comparisons;
        }
    }

    // 1. Tim kiem tuyen tinh theo MSSV - O(n)
    public static SearchResult linearSearchById(ArrayList<Student> students, String mssv) {
        long start = System.nanoTime();
        int comparisons = 0;
        Student found = null;
        if (mssv != null) {
            for (int i = 0; i < students.size(); i++) {
                comparisons++;
                Student s = students.get(i);
                if (s.getMssv().equals(mssv)) {
                    found = s;
                    break;
                }
            }
        }
        long elapsed = System.nanoTime() - start;
        return new SearchResult(found, "Linear Search (MSSV)", "O(n)", elapsed, comparisons);
    }

    // Sap xep ban sao theo MSSV tang dan bang Merge Sort tu cai dat - O(n log n), Stable
    public static Student[] mergeSortById(ArrayList<Student> students) {
        Student[] arr = students.toArray(new Student[0]);
        Student[] tmp = new Student[arr.length];
        mergeSortByIdRange(arr, tmp, 0, arr.length - 1);
        return arr;
    }

    private static void mergeSortByIdRange(Student[] a, Student[] tmp, int lo, int hi) {
        if (lo >= hi) return;
        int mid = lo + (hi - lo) / 2;
        mergeSortByIdRange(a, tmp, lo, mid);
        mergeSortByIdRange(a, tmp, mid + 1, hi);

        System.arraycopy(a, lo, tmp, lo, hi - lo + 1);
        int i = lo;
        int j = mid + 1;
        for (int k = lo; k <= hi; k++) {
            if (i > mid) {
                a[k] = tmp[j++];
            } else if (j > hi) {
                a[k] = tmp[i++];
            } else if (tmp[j].getMssv().compareTo(tmp[i].getMssv()) < 0) {
                a[k] = tmp[j++];
            } else {
                a[k] = tmp[i++];
            }
        }
    }

    // 2. Tim kiem nhi phan theo MSSV tren mang da sap xep theo MSSV - O(log n)
    public static SearchResult binarySearchById(Student[] sortedById, String mssv) {
        long start = System.nanoTime();
        int comparisons = 0;
        Student found = null;
        if (mssv != null && sortedById != null) {
            int low = 0;
            int high = sortedById.length - 1;
            while (low <= high) {
                int mid = low + (high - low) / 2;
                comparisons++;
                int cmp = sortedById[mid].getMssv().compareTo(mssv);
                if (cmp == 0) {
                    found = sortedById[mid];
                    break;
                } else if (cmp < 0) {
                    low = mid + 1;
                } else {
                    high = mid - 1;
                }
            }
        }
        long elapsed = System.nanoTime() - start;
        return new SearchResult(found, "Binary Search (MSSV)", "O(log n)", elapsed, comparisons);
    }

    // 3. Tim kiem theo MSSV bang bang bam tu cai dat (CustomHashTable) - O(1) trung binh
    public static SearchResult hashTableSearchById(CustomHashTable table, String mssv) {
        long start = System.nanoTime();
        CustomHashTable.LookupResult lookup = table.getWithMetrics(mssv);
        long elapsed = System.nanoTime() - start;
        return new SearchResult(lookup.student, "CustomHashTable (Separate Chaining)", "O(1)", elapsed, lookup.comparisons);
    }

    // ==================== BENCHMARK SO SANH 4 CACH TIM KIEM (100,000+ SV) ====================

    public static class BenchmarkItem {
        public final String key;
        public final String name;
        public final String complexity;
        public final long setupNs;
        public final long searchTotalNs;
        public final double avgMicros;
        public final double avgComparisons;
        public final int foundCount;
        public final int queryCount;

        public BenchmarkItem(String key, String name, String complexity, long setupNs, long searchTotalNs,
                             double avgComparisons, int foundCount, int queryCount) {
            this.key = key;
            this.name = name;
            this.complexity = complexity;
            this.setupNs = setupNs;
            this.searchTotalNs = searchTotalNs;
            this.avgMicros = queryCount > 0 ? (searchTotalNs / 1_000.0) / queryCount : 0.0;
            this.avgComparisons = avgComparisons;
            this.foundCount = foundCount;
            this.queryCount = queryCount;
        }
    }

    public static class BenchmarkReport {
        public final int datasetSize;
        public final int queryCount;
        public final ArrayList<BenchmarkItem> items;
        public final CustomHashTable.Stats hashStats;

        public BenchmarkReport(int datasetSize, int queryCount, ArrayList<BenchmarkItem> items, CustomHashTable.Stats hashStats) {
            this.datasetSize = datasetSize;
            this.queryCount = queryCount;
            this.items = items;
            this.hashStats = hashStats;
        }
    }

    // Chay so sanh 4 phuong phap tim kiem theo MSSV tren cung tap truy van (50% ton tai + 50% khong ton tai)
    public static BenchmarkReport runBenchmark(ArrayList<Student> students, int queryCount) {
        int n = students.size();
        if (queryCount < 2) queryCount = 1000;

        // Tao tap truy van cong bang: nua co that, nua khong ton tai, roi xao tron
        Random rand = new Random(42);
        String[] queries = new String[queryCount];
        int half = queryCount / 2;
        for (int i = 0; i < half; i++) {
            queries[i] = students.get(rand.nextInt(n)).getMssv();
        }
        for (int i = half; i < queryCount; i++) {
            queries[i] = "KHONG_TON_TAI_" + i;
        }
        for (int i = queryCount - 1; i > 0; i--) {
            int j = rand.nextInt(i + 1);
            String tmp = queries[i];
            queries[i] = queries[j];
            queries[j] = tmp;
        }

        ArrayList<BenchmarkItem> items = new ArrayList<>(4);

        // 1. Linear Search - O(n)
        long linStart = System.nanoTime();
        long linComps = 0;
        int linFound = 0;
        for (String q : queries) {
            for (int i = 0; i < n; i++) {
                linComps++;
                if (students.get(i).getMssv().equals(q)) {
                    linFound++;
                    break;
                }
            }
        }
        long linNs = System.nanoTime() - linStart;
        items.add(new BenchmarkItem("linear", "Linear Search", "O(n)", 0L, linNs,
                (double) linComps / queryCount, linFound, queryCount));

        // 2. Binary Search theo MSSV - O(log n) (tach rieng thoi gian sap xep chuan bi bang Merge Sort)
        long binSetupStart = System.nanoTime();
        Student[] sortedById = mergeSortById(students);
        long binSetupNs = System.nanoTime() - binSetupStart;

        long binStart = System.nanoTime();
        long binComps = 0;
        int binFound = 0;
        for (String q : queries) {
            int lo = 0, hi = sortedById.length - 1;
            while (lo <= hi) {
                int mid = lo + (hi - lo) / 2;
                binComps++;
                int cmp = sortedById[mid].getMssv().compareTo(q);
                if (cmp == 0) {
                    binFound++;
                    break;
                } else if (cmp < 0) {
                    lo = mid + 1;
                } else {
                    hi = mid - 1;
                }
            }
        }
        long binNs = System.nanoTime() - binStart;
        items.add(new BenchmarkItem("binary", "Binary Search (MSSV)", "O(log n)", binSetupNs, binNs,
                (double) binComps / queryCount, binFound, queryCount));

        // 3. CustomHashTable (tu cai dat, Separate Chaining) - O(1) trung binh
        long chtSetupStart = System.nanoTime();
        CustomHashTable customTable = new CustomHashTable(16);
        customTable.ensureCapacity(n);
        for (int i = 0; i < n; i++) {
            Student s = students.get(i);
            customTable.put(s.getMssv(), s);
        }
        long chtSetupNs = System.nanoTime() - chtSetupStart;

        long chtStart = System.nanoTime();
        long chtComps = 0;
        int chtFound = 0;
        for (String q : queries) {
            CustomHashTable.LookupResult r = customTable.getWithMetrics(q);
            chtComps += r.comparisons;
            if (r.student != null) chtFound++;
        }
        long chtNs = System.nanoTime() - chtStart;
        CustomHashTable.Stats hashStats = customTable.getStats();
        items.add(new BenchmarkItem("custom_hash", "CustomHashTable (Tự cài đặt)", "O(1)", chtSetupNs, chtNs,
                (double) chtComps / queryCount, chtFound, queryCount));

        // 4. Java HashMap (thu vien chuan de doi chieu) - O(1)
        long jhmSetupStart = System.nanoTime();
        HashMap<String, Student> jMap = new HashMap<>((int) (n / 0.75) + 1);
        for (int i = 0; i < n; i++) {
            Student s = students.get(i);
            jMap.put(s.getMssv(), s);
        }
        long jhmSetupNs = System.nanoTime() - jhmSetupStart;

        long jhmStart = System.nanoTime();
        int jhmFound = 0;
        for (String q : queries) {
            if (jMap.get(q) != null) jhmFound++;
        }
        long jhmNs = System.nanoTime() - jhmStart;
        items.add(new BenchmarkItem("java_hashmap", "Java HashMap (Đối chiếu)", "O(1)", jhmSetupNs, jhmNs,
                1.0, jhmFound, queryCount));

        return new BenchmarkReport(n, queryCount, items, hashStats);
    }
}
