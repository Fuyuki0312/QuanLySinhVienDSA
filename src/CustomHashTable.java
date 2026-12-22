/**
 * Bang bam tu cai dat (Separate Chaining) luu anh xa MSSV -> Student.
 * Khong su dung java.util.HashMap.
 * - Ham bam chuoi da thuc (co so 31) ket hop tron bit cao de giam va cham.
 * - Tu dong rehash (nhan doi so bucket) khi he so tai (load factor) > 0.75.
 * - Ho tro tra ve thong so ky thuat (buckets, loadFactor, collisions, maxChainLength).
 */
public class CustomHashTable {

    private static final int DEFAULT_CAPACITY = 16;
    private static final double MAX_LOAD_FACTOR = 0.75;

    private static class Node {
        final String key;
        Student value;
        Node next;

        Node(String key, Student value, Node next) {
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    public static class LookupResult {
        public final Student student;
        public final int comparisons;

        public LookupResult(Student student, int comparisons) {
            this.student = student;
            this.comparisons = comparisons;
        }
    }

    public static class Stats {
        public final int size;
        public final int capacity;
        public final int usedBuckets;
        public final double loadFactor;
        public final int collisions;
        public final int maxChainLength;

        public Stats(int size, int capacity, int usedBuckets, double loadFactor, int collisions, int maxChainLength) {
            this.size = size;
            this.capacity = capacity;
            this.usedBuckets = usedBuckets;
            this.loadFactor = loadFactor;
            this.collisions = collisions;
            this.maxChainLength = maxChainLength;
        }
    }

    private Node[] buckets;
    private int size;
    private int threshold;

    public CustomHashTable() {
        this(DEFAULT_CAPACITY);
    }

    public CustomHashTable(int initialCapacity) {
        int cap = DEFAULT_CAPACITY;
        while (cap < initialCapacity) {
            cap <<= 1;
        }
        this.buckets = new Node[cap];
        this.size = 0;
        this.threshold = (int) (cap * MAX_LOAD_FACTOR);
    }

    // Ham bam chuoi tu cai dat: da thuc co so 31 + tron bit cao (h ^ (h >>> 16))
    private int hash(String key) {
        int h = 0;
        for (int i = 0; i < key.length(); i++) {
            h = 31 * h + key.charAt(i);
        }
        return h ^ (h >>> 16);
    }

    private int indexFor(String key, int tableLength) {
        return hash(key) & (tableLength - 1);
    }

    // Them hoac cap nhat gia tri theo khoa - O(1) trung binh
    public void put(String key, Student value) {
        if (key == null) return;
        int idx = indexFor(key, buckets.length);
        Node cur = buckets[idx];
        while (cur != null) {
            if (cur.key.equals(key)) {
                cur.value = value;
                return;
            }
            cur = cur.next;
        }
        buckets[idx] = new Node(key, value, buckets[idx]);
        size++;
        if (size > threshold) {
            rehash(buckets.length << 1);
        }
    }

    // Tra cuu theo MSSV - O(1) trung binh
    public Student get(String key) {
        return getWithMetrics(key).student;
    }

    // Tra cuu kem so lan so sanh thuc te (de do va thuyet trinh DSA)
    public LookupResult getWithMetrics(String key) {
        if (key == null || size == 0) {
            return new LookupResult(null, 0);
        }
        int idx = indexFor(key, buckets.length);
        Node cur = buckets[idx];
        int comparisons = 0;
        while (cur != null) {
            comparisons++;
            if (cur.key.equals(key)) {
                return new LookupResult(cur.value, comparisons);
            }
            cur = cur.next;
        }
        return new LookupResult(null, comparisons);
    }

    public boolean containsKey(String key) {
        return get(key) != null;
    }

    // Xoa theo MSSV - O(1) trung binh
    public Student remove(String key) {
        if (key == null || size == 0) return null;
        int idx = indexFor(key, buckets.length);
        Node cur = buckets[idx];
        Node prev = null;
        while (cur != null) {
            if (cur.key.equals(key)) {
                if (prev == null) {
                    buckets[idx] = cur.next;
                } else {
                    prev.next = cur.next;
                }
                size--;
                return cur.value;
            }
            prev = cur;
            cur = cur.next;
        }
        return null;
    }

    public void clear() {
        this.buckets = new Node[DEFAULT_CAPACITY];
        this.size = 0;
        this.threshold = (int) (DEFAULT_CAPACITY * MAX_LOAD_FACTOR);
    }

    public void ensureCapacity(int expectedElements) {
        int needed = (int) (expectedElements / MAX_LOAD_FACTOR) + 1;
        if (needed > buckets.length) {
            int newCap = buckets.length;
            while (newCap < needed && newCap > 0) {
                newCap <<= 1;
            }
            if (newCap > buckets.length) {
                rehash(newCap);
            }
        }
    }

    private void rehash(int newCapacity) {
        Node[] oldBuckets = this.buckets;
        Node[] newBuckets = new Node[newCapacity];
        for (Node head : oldBuckets) {
            Node cur = head;
            while (cur != null) {
                Node next = cur.next;
                int newIdx = indexFor(cur.key, newCapacity);
                cur.next = newBuckets[newIdx];
                newBuckets[newIdx] = cur;
                cur = next;
            }
        }
        this.buckets = newBuckets;
        this.threshold = (int) (newCapacity * MAX_LOAD_FACTOR);
    }

    public int size() {
        return size;
    }

    // Thong ke ky thuat cua bang bam (Separate Chaining)
    public Stats getStats() {
        int used = 0;
        int maxChain = 0;
        for (Node head : buckets) {
            if (head != null) {
                used++;
                int len = 0;
                Node cur = head;
                while (cur != null) {
                    len++;
                    cur = cur.next;
                }
                if (len > maxChain) {
                    maxChain = len;
                }
            }
        }
        int collisions = Math.max(0, size - used);
        double lf = buckets.length > 0 ? (double) size / buckets.length : 0.0;
        return new Stats(size, buckets.length, used, lf, collisions, maxChain);
    }
}
