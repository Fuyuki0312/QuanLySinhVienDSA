import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Web demo server su dung com.sun.net.httpserver co san trong JDK (khong can thu vien ngoai).
 * Goi truc tiep Student, StudentManager (Phan A) va Sort (Phan B + Phan C)
 * tren cung ArrayList<Student>, HashMap<String, Student> va ArrayDeque<String> backStack.
 * Khong sua doi bat ky file nao cua Phan A, B, C.
 *
 * Cach chay:
 *   javac -encoding UTF-8 -d out *.java
 *   java -cp out WebServer [port]
 * Sau do mo: http://localhost:8080
 */
public class WebServer {

    private static final Object DATA_LOCK = new Object();

    // Du lieu dung chung giong Main.java
    private static final ArrayList<Student> students = new ArrayList<>();
    private static final HashMap<String, Student> studentMap = new HashMap<>();
    private static final StudentManager manager = new StudentManager(students, studentMap);
    private static final ArrayDeque<String> backStack = new ArrayDeque<>();

    private static int autoId = 1;
    private static final String[] SIMULATED_CLASSES = {
            "25110A", "25110B", "25110C", "25110D", "25110E",
            "25110F", "25110G", "25110H", "25110I", "25110J"
    };
    private static int datasetVersion = 1;
    private static boolean unsortedDirty = false; // true khi Experiment them SV ngau nhien chua sap xep

    // Ket qua benchmark theo thu tu hien thi trong Sorting Menu
    private static final LinkedHashMap<String, BenchmarkRecord> benchmarks = new LinkedHashMap<>();

    // Ban sao danh sach sau khi sap xep gan nhat de hien thi kiem chung tren web (khong anh huong danh sach goc)
    private static ArrayList<Student> lastSortedList = null;
    private static String lastSortedAlgoName = null;
    private static boolean lastSortedAscending = false;
    private static Sort.SortCriteria lastSortedCriteria = Sort.SortCriteria.GPA;

    // Ket qua so sanh 4 cach tim kiem gan nhat (cho man SEARCH_BENCH)
    private static SearchAlgorithms.BenchmarkReport lastSearchReport = null;

    // Quan ly job nen (sinh du lieu lon, chay thuat toan sort) de web khong bi do / timeout
    private static final ExecutorService jobExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "dsa-demo-worker");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicInteger jobSeq = new AtomicInteger(0);
    private static volatile JobInfo currentJob = null;

    private static Path webRoot;

    static {
        backStack.addLast("MAIN");
    }

    private static class BenchmarkRecord {
        final String key;
        final String name;
        final String complexity;
        final boolean stable;
        final boolean ascending;
        final String criteriaLabel;
        final int n;
        final long elapsedNs;
        final String status; // OK | STACK_OVERFLOW

        BenchmarkRecord(String key, String name, String complexity, boolean stable, boolean ascending,
                        String criteriaLabel, int n, long elapsedNs, String status) {
            this.key = key;
            this.name = name;
            this.complexity = complexity;
            this.stable = stable;
            this.ascending = ascending;
            this.criteriaLabel = criteriaLabel;
            this.n = n;
            this.elapsedNs = elapsedNs;
            this.status = status;
        }
    }

    private static class JobInfo {
        final int id;
        final String type;  // GENERATE | SORT
        final String label;
        final long startedAtMs;
        volatile String status; // RUNNING | DONE | ERROR
        volatile long finishedAtMs;
        volatile String message;
        volatile long durationNs;

        JobInfo(int id, String type, String label) {
            this.id = id;
            this.type = type;
            this.label = label;
            this.startedAtMs = System.currentTimeMillis();
            this.status = "RUNNING";
        }
    }

    public static void main(String[] args) throws IOException {
        int port = 8080;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                System.out.println("Port khong hop le, dung mac dinh 8080.");
            }
        }

        webRoot = resolveWebRoot();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.setExecutor(Executors.newCachedThreadPool());

        // API routes
        server.createContext("/api/state", WebServer::handleState);
        server.createContext("/api/nav/push", WebServer::handleNavPush);
        server.createContext("/api/nav/back", WebServer::handleNavBack);
        server.createContext("/api/nav/restart", WebServer::handleNavRestart);
        server.createContext("/api/students", WebServer::handleStudents);
        server.createContext("/api/students/add", WebServer::handleStudentAdd);
        server.createContext("/api/students/update", WebServer::handleStudentUpdate);
        server.createContext("/api/students/undo", WebServer::handleStudentUndo);
        server.createContext("/api/students/delete", WebServer::handleStudentDelete);
        server.createContext("/api/students/seed", WebServer::handleSeed);
        server.createContext("/api/students/clear", WebServer::handleClear);
        server.createContext("/api/stats/classes", WebServer::handleClassStats);
        server.createContext("/api/stats/hashtable", WebServer::handleHashTableStats);
        server.createContext("/api/csv/import", WebServer::handleCsvImport);
        server.createContext("/api/csv/export", WebServer::handleCsvExport);
        server.createContext("/api/experiment/generate", WebServer::handleGenerate);
        server.createContext("/api/sort/run", WebServer::handleSortRun);
        server.createContext("/api/sort/result", WebServer::handleSortResult);
        server.createContext("/api/sort/clear", WebServer::handleClearBenchmarks);
        server.createContext("/api/search/benchmark", WebServer::handleSearchBenchmark);
        server.createContext("/api/job", WebServer::handleJob);

        // Static files
        server.createContext("/", WebServer::handleStatic);

        server.start();
        System.out.println("====================================================");
        System.out.println("  Student Management System - Web Demo Server");
        System.out.println("  Mo trinh duyet tai: http://localhost:" + port);
        System.out.println("  Thu muc web: " + webRoot.toAbsolutePath());
        System.out.println("  Nhan Ctrl+C de dung server.");
        System.out.println("====================================================");
    }

    private static Path resolveWebRoot() {
        Path direct = Paths.get("web");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path parent = Paths.get("..", "web");
        if (Files.isDirectory(parent)) {
            return parent.normalize();
        }
        return direct;
    }

    // ==================== API HANDLERS ====================

    private static void handleState(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        String json;
        synchronized (DATA_LOCK) {
            json = buildStateJson();
        }
        sendJson(ex, 200, json);
    }

    private static void handleNavPush(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        Map<String, String> form = parseFormBody(ex);
        String screen = form.getOrDefault("screen", "").trim().toUpperCase();
        if (!screen.equals("MANAGING") && !screen.equals("EXPERIMENT")
                && !screen.equals("SORTING") && !screen.equals("SEARCH_BENCH")) {
            sendError(ex, 400, "Màn hình không hợp lệ.");
            return;
        }
        synchronized (DATA_LOCK) {
            if (backStack.isEmpty()) {
                backStack.addLast("MAIN");
            }
            String top = backStack.peekLast();
            if (!screen.equals(top)) {
                // Neu tu MAIN chon thang SORTING de demo nhanh, tu day EXPERIMENT truoc cho dung luong cay dieu huong
                if ("SORTING".equals(screen) && "MAIN".equals(top)) {
                    backStack.addLast("EXPERIMENT");
                }
                backStack.addLast(screen);
            }
            String autoSortedMsg = null;
            if ("MANAGING".equals(screen) && !isJobRunning()) {
                autoSortedMsg = ensureSortedForManaging();
            }
            sendJson(ex, 200, buildStateJson(autoSortedMsg));
        }
    }

    private static void handleNavBack(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        synchronized (DATA_LOCK) {
            if (!backStack.isEmpty()) {
                backStack.pollLast();
            }
            sendJson(ex, 200, buildStateJson());
        }
    }

    private static void handleNavRestart(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        synchronized (DATA_LOCK) {
            backStack.clear();
            backStack.addLast("MAIN");
            sendJson(ex, 200, buildStateJson());
        }
    }

    private static void handleStudents(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Hệ thống đang xử lý tác vụ nặng, vui lòng đợi xong.");
            return;
        }

        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        String mode = q.getOrDefault("mode", "all");
        int page = parseIntOrDefault(q.get("page"), 1);
        int limit = parseIntOrDefault(q.get("limit"), 25);
        if (page < 1) page = 1;
        if (limit < 1) limit = 25;
        if (limit > 200) limit = 200;

        synchronized (DATA_LOCK) {
            if ("topK".equals(mode) || "filterGpa".equals(mode)) {
                ensureSortedForManaging();
            }
            List<Student> source;
            String complexityNote;

            switch (mode) {
                case "first20": {
                    int end = Math.min(20, students.size());
                    source = students.subList(0, end);
                    complexityNote = "O(1) — duyệt tối đa 20 phần tử đầu";
                    page = 1;
                    limit = 20;
                    break;
                }
                case "searchId": {
                    String mssv = q.getOrDefault("q", "").trim();
                    String method = q.getOrDefault("method", "hash").trim().toLowerCase();
                    ArrayList<Student> list = new ArrayList<>();
                    if (!mssv.isEmpty()) {
                        SearchAlgorithms.SearchResult res = "binary".equals(method)
                                ? manager.findByIdBinarySearch(mssv)
                                : manager.findByIdCustomHash(mssv);
                        if (res.student != null) list.add(res.student);
                        complexityNote = String.format("%s (%s) — %.4f ms (%,d ns), %d phép so sánh",
                                res.methodName, res.complexity, res.elapsedNs / 1_000_000.0, res.elapsedNs, res.comparisons);
                    } else {
                        complexityNote = "Nhập MSSV để tìm bằng Bảng băm tự cài đặt O(1) hoặc Nhị phân O(log n)";
                    }
                    source = list;
                    break;
                }
                case "searchName": {
                    String keyword = q.getOrDefault("q", "").trim();
                    source = keyword.isEmpty() ? students : manager.findByName(keyword);
                    complexityNote = "O(n) — duyệt tuần tự theo từ khóa tên";
                    break;
                }
                case "topK": {
                    int k = parseIntOrDefault(q.get("k"), 5);
                    if (k < 1) {
                        sendError(ex, 400, "K phải >= 1.");
                        return;
                    }
                    source = manager.getTopK(k);
                    complexityNote = "O(k) — lấy " + k + " phần tử đầu danh sách đã sắp xếp";
                    break;
                }
                case "filterGpa": {
                    double threshold;
                    try {
                        threshold = Double.parseDouble(q.getOrDefault("threshold", "3.2").replace(',', '.'));
                    } catch (NumberFormatException e) {
                        sendError(ex, 400, "Ngưỡng GPA 4 không hợp lệ.");
                        return;
                    }
                    if (Double.isNaN(threshold) || Double.isInfinite(threshold) || threshold < 0.0 || threshold > 4.0) {
                        sendError(ex, 400, "Ngưỡng GPA 4 phải trong khoảng 0.0 đến 4.0.");
                        return;
                    }
                    boolean atLeast = !"false".equalsIgnoreCase(q.getOrDefault("atLeast", "true"));
                    source = manager.filterByGpa4(threshold, atLeast);
                    complexityNote = "O(log n + k) — Binary Search tìm ranh giới GPA4 " + (atLeast ? ">= " : "< ") + threshold;
                    break;
                }
                default: {
                    source = manager.getAll();
                    complexityNote = "O(n) — danh sách đang lưu trong ArrayList";
                    break;
                }
            }

            int totalMatched = source.size();
            int totalPages = Math.max(1, (int) Math.ceil((double) totalMatched / limit));
            if (page > totalPages) page = totalPages;
            int fromIndex = (page - 1) * limit;
            int toIndex = Math.min(fromIndex + limit, totalMatched);

            StringBuilder sb = new StringBuilder(4096);
            sb.append("{");
            sb.append("\"mode\":").append(jsonStr(mode)).append(",");
            sb.append("\"totalStudents\":").append(students.size()).append(",");
            sb.append("\"totalMatched\":").append(totalMatched).append(",");
            sb.append("\"page\":").append(page).append(",");
            sb.append("\"limit\":").append(limit).append(",");
            sb.append("\"totalPages\":").append(totalPages).append(",");
            sb.append("\"unsortedDirty\":").append(unsortedDirty).append(",");
            sb.append("\"complexityNote\":").append(jsonStr(complexityNote)).append(",");
            sb.append("\"items\":[");
            for (int i = fromIndex; i < toIndex; i++) {
                if (i > fromIndex) sb.append(",");
                Student s = source.get(i);
                sb.append("{");
                sb.append("\"rank\":").append(i + 1).append(",");
                sb.append("\"mssv\":").append(jsonStr(s.getMssv())).append(",");
                sb.append("\"name\":").append(jsonStr(s.getName())).append(",");
                sb.append("\"className\":").append(jsonStr(s.getClassName())).append(",");
                sb.append("\"gpa4\":").append(s.getGpa4()).append(",");
                sb.append("\"gpa10\":").append(s.getGpa10());
                sb.append("}");
            }
            sb.append("]}");
            sendJson(ex, 200, sb.toString());
        }
    }

    private static void handleStudentAdd(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy, chưa thể thêm sinh viên.");
            return;
        }
        Map<String, String> form = parseFormBody(ex);
        String mssv = form.getOrDefault("mssv", "").trim();
        String name = form.getOrDefault("name", "").trim();
        String className = form.getOrDefault("className", Student.DEFAULT_CLASS).trim();
        if (className.isEmpty()) className = Student.DEFAULT_CLASS;
        if (mssv.isEmpty() || name.isEmpty()) {
            sendError(ex, 400, "MSSV và Họ tên không được để trống.");
            return;
        }
        Double gpa4 = parseBoundedDouble(form.get("gpa4"), 0.0, 4.0);
        if (gpa4 == null) {
            sendError(ex, 400, "GPA hệ 4 phải là số thực trong khoảng 0.0 đến 4.0.");
            return;
        }
        Double gpa10 = parseBoundedDouble(form.get("gpa10"), 0.0, 10.0);
        if (gpa10 == null) {
            sendError(ex, 400, "GPA hệ 10 phải là số thực trong khoảng 0.0 đến 10.0.");
            return;
        }

        synchronized (DATA_LOCK) {
            ensureSortedForManaging();
            boolean ok = manager.addStudent(mssv, name, className, gpa4, gpa10);
            if (!ok) {
                sendError(ex, 409, "MSSV \"" + mssv + "\" đã tồn tại trong HashMap (trùng lặp).");
                return;
            }
            onDatasetMutated();
            sendJson(ex, 200, "{\"ok\":true,\"message\":" + jsonStr("Đã thêm sinh viên " + mssv + " bằng Binary Search + chèn O(n).") + ",\"totalStudents\":" + students.size() + "}");
        }
    }

    private static void handleStudentUpdate(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy, chưa thể cập nhật.");
            return;
        }
        Map<String, String> form = parseFormBody(ex);
        String mssv = form.getOrDefault("mssv", "").trim();
        String name = form.getOrDefault("name", "").trim();
        String className = form.getOrDefault("className", "").trim();
        if (mssv.isEmpty() || name.isEmpty()) {
            sendError(ex, 400, "MSSV và Họ tên mới không được để trống.");
            return;
        }
        Double gpa4 = parseBoundedDouble(form.get("gpa4"), 0.0, 4.0);
        if (gpa4 == null) {
            sendError(ex, 400, "GPA hệ 4 phải trong khoảng 0.0 đến 4.0.");
            return;
        }
        Double gpa10 = parseBoundedDouble(form.get("gpa10"), 0.0, 10.0);
        if (gpa10 == null) {
            sendError(ex, 400, "GPA hệ 10 phải trong khoảng 0.0 đến 10.0.");
            return;
        }

        synchronized (DATA_LOCK) {
            ensureSortedForManaging();
            Student existing = manager.findById(mssv);
            if (existing == null) {
                sendError(ex, 404, "Không tìm thấy sinh viên có MSSV " + mssv + ".");
                return;
            }
            String finalClass = className.isEmpty() ? existing.getClassName() : className;
            boolean gpaChanged = existing.getGpa4() != gpa4 || existing.getGpa10() != gpa10;
            manager.updateStudent(mssv, name, finalClass, gpa4, gpa10);
            onDatasetMutated();
            String msg = gpaChanged
                    ? "Đã cập nhật " + mssv + " (GPA đổi: xóa khỏi ArrayList rồi chèn lại — O(n))."
                    : "Đã cập nhật thông tin cho " + mssv + " (GPA giữ nguyên: chỉ sửa qua HashMap — O(1)).";
            sendJson(ex, 200, "{\"ok\":true,\"gpaChanged\":" + gpaChanged + ",\"message\":" + jsonStr(msg) + "}");
        }
    }

    private static void handleStudentUndo(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy, chưa thể hoàn tác.");
            return;
        }
        synchronized (DATA_LOCK) {
            ensureSortedForManaging();
            StudentManager.UndoResult res = manager.undoLastUpdate();
            if ("EMPTY".equals(res.status)) {
                sendError(ex, 400, "Không có thao tác sửa điểm nào để hoàn tác.");
                return;
            }
            if ("STUDENT_DELETED".equals(res.status)) {
                sendError(ex, 409, "Không thể hoàn tác cho MSSV " + res.record.mssv + " vì sinh viên này đã bị xóa.");
                return;
            }
            onDatasetMutated();
            String msg = String.format(java.util.Locale.US,
                    "Đã hoàn tác sửa SV %s: GPA4 %.2f → %.2f, GPA10 %.2f → %.2f (Lớp: %s).",
                    res.record.mssv, res.record.newGpa4, res.record.oldGpa4,
                    res.record.newGpa10, res.record.oldGpa10, res.record.oldClassName);
            sendJson(ex, 200, "{\"ok\":true,\"undoCount\":" + manager.getUndoCount() + ",\"message\":" + jsonStr(msg) + "}");
        }
    }

    private static void handleStudentDelete(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy, chưa thể xóa.");
            return;
        }
        Map<String, String> form = parseFormBody(ex);
        String mssv = form.getOrDefault("mssv", "").trim();
        if (mssv.isEmpty()) {
            sendError(ex, 400, "Vui lòng nhập MSSV cần xóa.");
            return;
        }
        synchronized (DATA_LOCK) {
            boolean ok = manager.deleteStudent(mssv);
            if (!ok) {
                sendError(ex, 404, "Không tìm thấy sinh viên có MSSV " + mssv + ".");
                return;
            }
            onDatasetMutated();
            if (students.isEmpty()) {
                unsortedDirty = false;
            }
            sendJson(ex, 200, "{\"ok\":true,\"message\":" + jsonStr("Đã xóa sinh viên " + mssv + " (O(n)).") + ",\"totalStudents\":" + students.size() + "}");
        }
    }

    private static void handleSeed(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy.");
            return;
        }
        // 8 sinh vien mau chia 3 lop (25110A, 25110B, 25110C)
        Student[] sample = {
                new Student("25110001", "Nguyễn Văn An",   "25110A", 3.80, 9.20),
                new Student("25110002", "Trần Thị Bình",   "25110A", 3.80, 9.00),
                new Student("25110003", "Lê Hoàng Cường",  "25110B", 3.50, 8.60),
                new Student("25110004", "Phạm Minh Đức",   "25110B", 3.20, 8.10),
                new Student("25110005", "Võ Thị Em",       "25110B", 3.20, 7.90),
                new Student("25110006", "Đặng Quốc Phong", "25110C", 2.80, 7.40),
                new Student("25110007", "Bùi Thu Giang",   "25110C", 2.40, 6.80),
                new Student("25110008", "Đỗ Văn Hùng",     "25110C", 1.90, 5.90)
        };
        int added = 0;
        synchronized (DATA_LOCK) {
            for (Student s : sample) {
                if (manager.addStudent(s.getMssv(), s.getName(), s.getClassName(), s.getGpa4(), s.getGpa10())) {
                    added++;
                }
            }
            if (added > 0) {
                onDatasetMutated();
            }
            String msg = added > 0
                    ? "Đã nạp " + added + " sinh viên mẫu (theo đúng thứ tự GPA4 ↓, GPA10 ↓)."
                    : "Cả 8 sinh viên mẫu đã có sẵn trong danh sách.";
            sendJson(ex, 200, "{\"ok\":true,\"added\":" + added + ",\"totalStudents\":" + students.size() + ",\"message\":" + jsonStr(msg) + "}");
        }
    }

    private static void handleClear(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy.");
            return;
        }
        synchronized (DATA_LOCK) {
            students.clear();
            studentMap.clear();
            manager.invalidateSearchIndexes();
            manager.clearUndoHistory();
            autoId = 1;
            unsortedDirty = false;
            onDatasetMutated();
            sendJson(ex, 200, "{\"ok\":true,\"message\":\"Đã xóa sạch danh sách sinh viên và kết quả đo.\"}");
        }
    }

    private static void handleClassStats(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy.");
            return;
        }
        synchronized (DATA_LOCK) {
            ArrayList<StudentManager.ClassStat> stats = manager.getClassStatistics();
            StringBuilder sb = new StringBuilder(1024);
            sb.append("{\"totalStudents\":").append(students.size());
            sb.append(",\"totalClasses\":").append(stats.size());
            sb.append(",\"items\":[");
            for (int i = 0; i < stats.size(); i++) {
                if (i > 0) sb.append(",");
                StudentManager.ClassStat st = stats.get(i);
                sb.append("{");
                sb.append("\"className\":").append(jsonStr(st.className)).append(",");
                sb.append("\"count\":").append(st.count).append(",");
                sb.append("\"avgGpa4\":").append(String.format(java.util.Locale.US, "%.2f", st.avgGpa4)).append(",");
                sb.append("\"avgGpa10\":").append(String.format(java.util.Locale.US, "%.2f", st.avgGpa10)).append(",");
                sb.append("\"warningCount\":").append(st.warningCount);
                sb.append("}");
            }
            sb.append("]}");
            sendJson(ex, 200, sb.toString());
        }
    }

    private static void handleHashTableStats(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy.");
            return;
        }
        synchronized (DATA_LOCK) {
            CustomHashTable.Stats st = manager.getHashTableStats();
            String json = String.format(java.util.Locale.US,
                    "{\"size\":%d,\"capacity\":%d,\"usedBuckets\":%d,\"loadFactor\":%.3f,\"collisions\":%d,\"maxChainLength\":%d}",
                    st.size, st.capacity, st.usedBuckets, st.loadFactor, st.collisions, st.maxChainLength);
            sendJson(ex, 200, json);
        }
    }

    private static void handleCsvImport(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy, chưa thể nạp CSV.");
            return;
        }
        Map<String, String> form = parseFormBody(ex);
        boolean useSample = "true".equalsIgnoreCase(form.getOrDefault("sample", "false"));
        String content = form.get("content");

        synchronized (DATA_LOCK) {
            ensureSortedForManaging();
            CsvReportHelper.ImportResult res;
            try {
                if (useSample) {
                    Path samplePath = webRoot.getParent() != null
                            ? webRoot.getParent().resolve("sample_students.csv")
                            : Paths.get("sample_students.csv");
                    if (!Files.exists(samplePath)) {
                        samplePath = Paths.get("sample_students.csv");
                    }
                    if (!Files.exists(samplePath)) {
                        sendError(ex, 404, "Không tìm thấy file sample_students.csv trong thư mục project.");
                        return;
                    }
                    res = CsvReportHelper.importFromFile(samplePath, manager);
                } else {
                    if (content == null || content.trim().isEmpty()) {
                        sendError(ex, 400, "Nội dung file CSV rỗng.");
                        return;
                    }
                    res = CsvReportHelper.importFromContent(content, manager);
                }
            } catch (IOException e) {
                sendError(ex, 500, "Lỗi đọc dữ liệu CSV: " + e.getMessage());
                return;
            }

            if (res.added > 0) {
                onDatasetMutated();
            }
            String msg = String.format("Đọc CSV hoàn tất: thêm %d SV, bỏ qua trùng %d, dòng lỗi %d.",
                    res.added, res.duplicates, res.invalid);
            sendJson(ex, 200, "{\"ok\":true,\"added\":" + res.added
                    + ",\"duplicates\":" + res.duplicates
                    + ",\"invalid\":" + res.invalid
                    + ",\"totalStudents\":" + students.size()
                    + ",\"message\":" + jsonStr(msg) + "}");
        }
    }

    private static void handleCsvExport(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        if (isJobRunning()) {
            sendError(ex, 409, "Đang có tác vụ nền chạy, chưa thể xuất báo cáo.");
            return;
        }
        byte[] csvBytes;
        synchronized (DATA_LOCK) {
            if (students.isEmpty()) {
                sendError(ex, 400, "Danh sách sinh viên đang trống, chưa có dữ liệu để xuất báo cáo.");
                return;
            }
            ensureSortedForManaging();
            csvBytes = CsvReportHelper.buildReportCsvBytes(manager);
        }
        Headers headers = ex.getResponseHeaders();
        headers.set("Content-Type", "text/csv; charset=UTF-8");
        headers.set("Content-Disposition", "attachment; filename=\"bao_cao_sinh_vien.csv\"");
        headers.set("Cache-Control", "no-store");
        ex.sendResponseHeaders(200, csvBytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(csvBytes);
        }
    }

    private static void handleGenerate(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        Map<String, String> form = parseFormBody(ex);
        int count = parseIntOrDefault(form.get("count"), 0);
        if (count != 100_000 && count != 1_000_000 && count != 5_000_000) {
            sendError(ex, 400, "Chỉ hỗ trợ sinh 100,000 / 1,000,000 / 5,000,000 sinh viên giả lập.");
            return;
        }

        JobInfo job;
        synchronized (DATA_LOCK) {
            if (isJobRunning()) {
                sendError(ex, 409, "Đang có tác vụ khác chạy: " + currentJob.label);
                return;
            }
            job = new JobInfo(jobSeq.incrementAndGet(), "GENERATE",
                    "Sinh " + String.format("%,d", count) + " sinh viên giả lập");
            currentJob = job;
        }

        jobExecutor.submit(() -> {
            long startNs = System.nanoTime();
            try {
                synchronized (DATA_LOCK) {
                    // Logic giong het ExperimentMode.addSimulatedStudents
                    Random rand = new Random();
                    students.ensureCapacity(students.size() + count);
                    int added = 0;
                    while (added < count) {
                        String mssv = String.format("SV%07d", autoId++);
                        if (!studentMap.containsKey(mssv)) {
                            String name = "Student_" + mssv;
                            String className = SIMULATED_CLASSES[rand.nextInt(SIMULATED_CLASSES.length)];
                            double gpa4 = Math.round(rand.nextDouble() * 400.0) / 100.0;
                            double gpa10 = Math.round(rand.nextDouble() * 1000.0) / 100.0;
                            Student s = new Student(mssv, name, className, gpa4, gpa10);
                            students.add(s);
                            studentMap.put(mssv, s);
                            added++;
                        }
                    }
                    unsortedDirty = true;
                    onDatasetMutated();
                }
                long elapsedNs = System.nanoTime() - startNs;
                job.durationNs = elapsedNs;
                job.finishedAtMs = System.currentTimeMillis();
                job.message = String.format("Đã thêm %,d sinh viên giả lập (%.1f ms). Tổng hiện tại: %,d SV.",
                        count, elapsedNs / 1_000_000.0, students.size());
                job.status = "DONE";
            } catch (OutOfMemoryError oom) {
                job.finishedAtMs = System.currentTimeMillis();
                job.message = "Hết bộ nhớ Java Heap (OutOfMemoryError) khi sinh " + String.format("%,d", count)
                        + " sinh viên. Hãy chạy lại server với: java -Xmx4g -cp out WebServer";
                job.status = "ERROR";
            } catch (Throwable t) {
                job.finishedAtMs = System.currentTimeMillis();
                job.message = "Lỗi khi sinh dữ liệu: " + t.getMessage();
                job.status = "ERROR";
            }
        });

        sendJson(ex, 202, "{\"jobId\":" + job.id + ",\"job\":" + jobToJson(job) + "}");
    }

    private static void handleSortRun(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        Map<String, String> form = parseFormBody(ex);
        String algo = form.getOrDefault("algo", "").trim().toLowerCase();
        boolean ascending = "asc".equalsIgnoreCase(form.getOrDefault("order", "desc").trim());
        Sort.SortCriteria criteria = Sort.SortCriteria.fromString(form.get("criteria"));
        String orderText = ascending ? "Tăng dần" : "Giảm dần";

        AlgoMeta meta = getAlgoMeta(algo);
        if (meta == null) {
            sendError(ex, 400, "Thuật toán không hợp lệ.");
            return;
        }
        if ("counting".equals(algo) && criteria != Sort.SortCriteria.GPA) {
            sendError(ex, 400, "Counting Sort chỉ áp dụng cho tiêu chí GPA4 → GPA10 (khóa số nguyên). Hãy chọn Merge Sort hoặc đổi tiêu chí về GPA.");
            return;
        }

        JobInfo job;
        int snapshotSize;
        synchronized (DATA_LOCK) {
            if (isJobRunning()) {
                sendError(ex, 409, "Đang có tác vụ khác chạy: " + currentJob.label);
                return;
            }
            if (students.isEmpty()) {
                sendError(ex, 400, "Danh sách sinh viên đang trống, không có gì để sắp xếp.");
                return;
            }
            snapshotSize = students.size();
            job = new JobInfo(jobSeq.incrementAndGet(), "SORT",
                    meta.name + " [" + criteria.label + " | " + orderText + "] (" + String.format("%,d", snapshotSize) + " SV)");
            currentJob = job;
        }

        jobExecutor.submit(() -> {
            try {
                final ArrayList<Student> snapshot;
                final int verAtStart;
                synchronized (DATA_LOCK) {
                    snapshot = new ArrayList<>(students);
                    verAtStart = datasetVersion;
                }

                // Goi TRUC TIEP ham static trong Sort.java (ho tro 4 tieu chi va 2 chieu)
                long elapsedNs;
                switch (algo) {
                    case "java":      elapsedNs = Sort.javaSort(snapshot, ascending, criteria); break;
                    case "bubble":    elapsedNs = Sort.bubbleSort(snapshot, ascending, criteria); break;
                    case "selection": elapsedNs = Sort.selectionSort(snapshot, ascending, criteria); break;
                    case "insertion": elapsedNs = Sort.insertionSort(snapshot, ascending, criteria); break;
                    case "merge":     elapsedNs = Sort.mergeSort(snapshot, ascending, criteria); break;
                    case "quick":     elapsedNs = Sort.quickSort(snapshot, ascending, criteria); break;
                    case "heap":      elapsedNs = Sort.heapSort(snapshot, ascending, criteria); break;
                    case "counting":  elapsedNs = Sort.countingSort(snapshot, ascending); break;
                    default: throw new IllegalArgumentException("Unknown algo: " + algo);
                }

                // Tao ban hien thi bang chinh Merge Sort tu cai dat (chay SAU khi da do xong elapsedNs)
                ArrayList<Student> sortedForDisplay = null;
                if (elapsedNs >= 0) {
                    sortedForDisplay = Sort.mergeSortCopy(snapshot, ascending, criteria);
                }

                synchronized (DATA_LOCK) {
                    if (datasetVersion == verAtStart) {
                        String status = (elapsedNs < 0) ? "STACK_OVERFLOW" : "OK";
                        String benchKey = algo + "_" + criteria.name() + (ascending ? "_asc" : "_desc");
                        benchmarks.put(benchKey, new BenchmarkRecord(
                                benchKey, meta.name, meta.complexity, meta.stable, ascending,
                                criteria.label, snapshotSize, Math.max(0, elapsedNs), status));
                        if (sortedForDisplay != null) {
                            lastSortedList = sortedForDisplay;
                            lastSortedAlgoName = meta.name;
                            lastSortedAscending = ascending;
                            lastSortedCriteria = criteria;
                        }
                    }
                }
                job.durationNs = Math.max(0, elapsedNs);
                job.finishedAtMs = System.currentTimeMillis();
                if (elapsedNs < 0) {
                    job.message = meta.name + " (" + criteria.label + " | " + orderText + ") gặp tràn ngăn xếp (StackOverflowError) với " + String.format("%,d", snapshotSize) + " sinh viên.";
                } else {
                    job.message = String.format("%s (%s | %s) hoàn tất trên %,d SV trong %.4f ms (%,d ns).",
                            meta.name, criteria.label, orderText, snapshotSize, elapsedNs / 1_000_000.0, elapsedNs);
                }
                job.status = "DONE";
            } catch (OutOfMemoryError oom) {
                job.finishedAtMs = System.currentTimeMillis();
                job.message = "Hết bộ nhớ Java Heap khi chạy " + meta.name + ". Gợi ý chạy với -Xmx4g.";
                job.status = "ERROR";
            } catch (Throwable t) {
                job.finishedAtMs = System.currentTimeMillis();
                job.message = "Lỗi khi chạy " + meta.name + ": " + t.getMessage();
                job.status = "ERROR";
            }
        });

        sendJson(ex, 202, "{\"jobId\":" + job.id + ",\"job\":" + jobToJson(job) + "}");
    }

    private static void handleSortResult(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        int page = parseIntOrDefault(q.get("page"), 1);
        int limit = parseIntOrDefault(q.get("limit"), 25);
        if (page < 1) page = 1;
        if (limit < 1) limit = 25;
        if (limit > 200) limit = 200;

        synchronized (DATA_LOCK) {
            if (lastSortedList == null || lastSortedList.isEmpty()) {
                sendJson(ex, 200, "{\"hasResult\":false,\"algoName\":null,\"total\":0,\"page\":1,\"limit\":" + limit + ",\"totalPages\":1,\"items\":[]}");
                return;
            }
            int total = lastSortedList.size();
            int totalPages = Math.max(1, (int) Math.ceil((double) total / limit));
            if (page > totalPages) page = totalPages;
            int fromIndex = (page - 1) * limit;
            int toIndex = Math.min(fromIndex + limit, total);

            StringBuilder sb = new StringBuilder(4096);
            sb.append("{");
            sb.append("\"hasResult\":true,");
            sb.append("\"algoName\":").append(jsonStr(lastSortedAlgoName)).append(",");
            sb.append("\"ascending\":").append(lastSortedAscending).append(",");
            sb.append("\"criteriaLabel\":").append(jsonStr(lastSortedCriteria.label)).append(",");
            sb.append("\"total\":").append(total).append(",");
            sb.append("\"page\":").append(page).append(",");
            sb.append("\"limit\":").append(limit).append(",");
            sb.append("\"totalPages\":").append(totalPages).append(",");
            sb.append("\"items\":[");
            for (int i = fromIndex; i < toIndex; i++) {
                if (i > fromIndex) sb.append(",");
                Student s = lastSortedList.get(i);
                sb.append("{");
                sb.append("\"rank\":").append(i + 1).append(",");
                sb.append("\"mssv\":").append(jsonStr(s.getMssv())).append(",");
                sb.append("\"name\":").append(jsonStr(s.getName())).append(",");
                sb.append("\"className\":").append(jsonStr(s.getClassName())).append(",");
                sb.append("\"gpa4\":").append(s.getGpa4()).append(",");
                sb.append("\"gpa10\":").append(s.getGpa10());
                sb.append("}");
            }
            sb.append("]}");
            sendJson(ex, 200, sb.toString());
        }
    }

    private static void handleClearBenchmarks(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        synchronized (DATA_LOCK) {
            benchmarks.clear();
            lastSortedList = null;
            lastSortedAlgoName = null;
            sendJson(ex, 200, buildStateJson());
        }
    }

    private static void handleSearchBenchmark(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        Map<String, String> form = parseFormBody(ex);
        int queryCount = parseIntOrDefault(form.get("queries"), 1000);
        if (queryCount < 100) queryCount = 100;
        if (queryCount > 5000) queryCount = 5000;

        JobInfo job;
        int snapshotSize;
        synchronized (DATA_LOCK) {
            if (isJobRunning()) {
                sendError(ex, 409, "Đang có tác vụ khác chạy: " + currentJob.label);
                return;
            }
            if (students.size() < 100_000) {
                sendError(ex, 400, "Danh sách hiện có " + String.format("%,d", students.size())
                        + " sinh viên (chưa đủ 100,000 SV). Vui lòng vào Experiment Mode sinh ít nhất 100,000 SV trước!");
                return;
            }
            snapshotSize = students.size();
            job = new JobInfo(jobSeq.incrementAndGet(), "SEARCH_BENCH",
                    "So sánh 4 cách tìm kiếm (" + String.format("%,d", queryCount)
                            + " truy vấn trên " + String.format("%,d", snapshotSize) + " SV)");
            currentJob = job;
        }

        final int finalQueries = queryCount;
        jobExecutor.submit(() -> {
            long startNs = System.nanoTime();
            try {
                final ArrayList<Student> snapshot;
                final int verAtStart;
                synchronized (DATA_LOCK) {
                    snapshot = new ArrayList<>(students);
                    verAtStart = datasetVersion;
                }

                SearchAlgorithms.BenchmarkReport report = SearchAlgorithms.runBenchmark(snapshot, finalQueries);

                synchronized (DATA_LOCK) {
                    if (datasetVersion == verAtStart) {
                        lastSearchReport = report;
                    }
                }
                long elapsedNs = System.nanoTime() - startNs;
                job.durationNs = elapsedNs;
                job.finishedAtMs = System.currentTimeMillis();
                job.message = String.format("Đã hoàn tất so sánh 4 cách tìm kiếm (%d truy vấn trên %,d SV).",
                        finalQueries, snapshotSize);
                job.status = "DONE";
            } catch (OutOfMemoryError oom) {
                job.finishedAtMs = System.currentTimeMillis();
                job.message = "Hết bộ nhớ Java Heap khi chạy benchmark tìm kiếm. Gợi ý chạy với -Xmx4g.";
                job.status = "ERROR";
            } catch (Throwable t) {
                job.finishedAtMs = System.currentTimeMillis();
                job.message = "Lỗi khi so sánh tìm kiếm: " + t.getMessage();
                job.status = "ERROR";
            }
        });

        sendJson(ex, 202, "{\"jobId\":" + job.id + ",\"job\":" + jobToJson(job) + "}");
    }

    private static void handleJob(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        JobInfo j = currentJob;
        if (j == null) {
            sendJson(ex, 200, "{\"job\":null}");
            return;
        }
        sendJson(ex, 200, "{\"job\":" + jobToJson(j) + "}");
    }

    // ==================== STATIC FILES ====================

    private static void handleStatic(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        String path = ex.getRequestURI().getPath();
        if (path == null || path.equals("/")) {
            path = "/index.html";
        }
        // Chan path traversal
        if (path.contains("..")) {
            sendError(ex, 403, "Forbidden");
            return;
        }
        Path target = webRoot.resolve(path.substring(1)).normalize();
        if (!target.startsWith(webRoot.normalize()) || !Files.exists(target) || Files.isDirectory(target)) {
            sendError(ex, 404, "Not Found");
            return;
        }

        byte[] content = Files.readAllBytes(target);
        Headers headers = ex.getResponseHeaders();
        headers.set("Content-Type", contentType(target.getFileName().toString()));
        headers.set("Cache-Control", "no-store");
        ex.sendResponseHeaders(200, content.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(content);
        }
    }

    private static String contentType(String filename) {
        if (filename.endsWith(".html")) return "text/html; charset=UTF-8";
        if (filename.endsWith(".css")) return "text/css; charset=UTF-8";
        if (filename.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (filename.endsWith(".svg")) return "image/svg+xml";
        if (filename.endsWith(".json")) return "application/json; charset=UTF-8";
        return "application/octet-stream";
    }

    // ==================== HELPERS ====================

    private static class AlgoMeta {
        final String name;
        final String complexity;
        final boolean stable;

        AlgoMeta(String name, String complexity, boolean stable) {
            this.name = name;
            this.complexity = complexity;
            this.stable = stable;
        }
    }

    private static AlgoMeta getAlgoMeta(String algo) {
        switch (algo) {
            case "java":      return new AlgoMeta("Java Sort (TimSort)", "O(n log n)", true);
            case "bubble":    return new AlgoMeta("Bubble Sort", "O(n²)", true);
            case "selection": return new AlgoMeta("Selection Sort", "O(n²)", false);
            case "insertion": return new AlgoMeta("Insertion Sort", "O(n²)", true);
            case "merge":     return new AlgoMeta("Merge Sort", "O(n log n)", true);
            case "quick":     return new AlgoMeta("Quick Sort", "O(n log n) avg", false);
            case "heap":      return new AlgoMeta("Heap Sort", "O(n log n)", false);
            case "counting":  return new AlgoMeta("Counting Sort", "O(n + K)", true);
            default: return null;
        }
    }

    private static boolean isJobRunning() {
        JobInfo j = currentJob;
        return j != null && "RUNNING".equals(j.status);
    }

    private static void onDatasetMutated() {
        datasetVersion++;
        benchmarks.clear();
        lastSortedList = null;
        lastSortedAlgoName = null;
        lastSearchReport = null;
    }

    // Dam bao tien dieu kien cho StudentManager (Managing Mode): students luon giam dan GPA4 -> GPA10.
    // Goi trong DATA_LOCK. Tra ve thong bao neu vua thuc hien sap xep lai, nguoc lai null.
    private static String ensureSortedForManaging() {
        if (!unsortedDirty) {
            return null;
        }
        if (students.size() <= 1) {
            unsortedDirty = false;
            return null;
        }
        long startNs = System.nanoTime();
        students.sort((s1, s2) -> {
            int cmp = Double.compare(s2.getGpa4(), s1.getGpa4());
            return (cmp != 0) ? cmp : Double.compare(s2.getGpa10(), s1.getGpa10());
        });
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000;
        unsortedDirty = false;
        onDatasetMutated();
        return String.format("Đã tự động sắp xếp lại %,d sinh viên (GPA4 ↓ → GPA10 ↓, %d ms) để đảm bảo điều kiện của Managing Mode.",
                students.size(), elapsedMs);
    }

    private static String buildStateJson() {
        return buildStateJson(null);
    }

    private static String buildStateJson(String notice) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("{");
        if (notice != null) {
            sb.append("\"notice\":").append(jsonStr(notice)).append(",");
        }
        sb.append("\"backStack\":[");
        int idx = 0;
        for (String s : backStack) {
            if (idx++ > 0) sb.append(",");
            sb.append(jsonStr(s));
        }
        sb.append("],");
        String cur = backStack.isEmpty() ? null : backStack.peekLast();
        sb.append("\"currentScreen\":").append(cur == null ? "null" : jsonStr(cur)).append(",");
        sb.append("\"totalStudents\":").append(students.size()).append(",");
        sb.append("\"datasetVersion\":").append(datasetVersion).append(",");
        sb.append("\"unsortedDirty\":").append(unsortedDirty).append(",");
        sb.append("\"hasSortedResult\":").append(lastSortedList != null && !lastSortedList.isEmpty()).append(",");
        sb.append("\"lastSortedAlgo\":").append(jsonStr(lastSortedAlgoName)).append(",");
        sb.append("\"lastSortedAscending\":").append(lastSortedAscending).append(",");
        sb.append("\"lastSortedCriteria\":").append(jsonStr(lastSortedCriteria.label)).append(",");
        sb.append("\"undoCount\":").append(manager.getUndoCount()).append(",");
        sb.append("\"undoHistory\":[");
        ArrayList<StudentManager.EditRecord> history = manager.getUndoHistory(8);
        for (int i = 0; i < history.size(); i++) {
            if (i > 0) sb.append(",");
            StudentManager.EditRecord rec = history.get(i);
            sb.append("{");
            sb.append("\"mssv\":").append(jsonStr(rec.mssv)).append(",");
            sb.append("\"oldName\":").append(jsonStr(rec.oldName)).append(",");
            sb.append("\"newName\":").append(jsonStr(rec.newName)).append(",");
            sb.append("\"oldClass\":").append(jsonStr(rec.oldClassName)).append(",");
            sb.append("\"newClass\":").append(jsonStr(rec.newClassName)).append(",");
            sb.append("\"oldGpa4\":").append(String.format(java.util.Locale.US, "%.2f", rec.oldGpa4)).append(",");
            sb.append("\"newGpa4\":").append(String.format(java.util.Locale.US, "%.2f", rec.newGpa4)).append(",");
            sb.append("\"oldGpa10\":").append(String.format(java.util.Locale.US, "%.2f", rec.oldGpa10)).append(",");
            sb.append("\"newGpa10\":").append(String.format(java.util.Locale.US, "%.2f", rec.newGpa10));
            sb.append("}");
        }
        sb.append("],");
        sb.append("\"activeJob\":").append(currentJob == null ? "null" : jobToJson(currentJob)).append(",");
        sb.append("\"benchmarks\":[");
        int bIdx = 0;
        for (BenchmarkRecord r : benchmarks.values()) {
            if (bIdx++ > 0) sb.append(",");
            sb.append("{");
            sb.append("\"key\":").append(jsonStr(r.key)).append(",");
            sb.append("\"name\":").append(jsonStr(r.name)).append(",");
            sb.append("\"complexity\":").append(jsonStr(r.complexity)).append(",");
            sb.append("\"stable\":").append(r.stable).append(",");
            sb.append("\"ascending\":").append(r.ascending).append(",");
            sb.append("\"criteriaLabel\":").append(jsonStr(r.criteriaLabel)).append(",");
            sb.append("\"n\":").append(r.n).append(",");
            sb.append("\"elapsedNs\":").append(r.elapsedNs).append(",");
            sb.append("\"elapsedMs\":").append(String.format(java.util.Locale.US, "%.4f", r.elapsedNs / 1_000_000.0)).append(",");
            sb.append("\"status\":").append(jsonStr(r.status));
            sb.append("}");
        }
        sb.append("],\"searchBenchmark\":");
        if (lastSearchReport == null) {
            sb.append("null");
        } else {
            sb.append("{");
            sb.append("\"datasetSize\":").append(lastSearchReport.datasetSize).append(",");
            sb.append("\"queryCount\":").append(lastSearchReport.queryCount).append(",");
            CustomHashTable.Stats hs = lastSearchReport.hashStats;
            sb.append("\"hashStats\":{");
            sb.append("\"size\":").append(hs.size).append(",");
            sb.append("\"capacity\":").append(hs.capacity).append(",");
            sb.append("\"loadFactor\":").append(String.format(java.util.Locale.US, "%.3f", hs.loadFactor)).append(",");
            sb.append("\"collisions\":").append(hs.collisions).append(",");
            sb.append("\"maxChainLength\":").append(hs.maxChainLength);
            sb.append("},\"items\":[");
            for (int i = 0; i < lastSearchReport.items.size(); i++) {
                if (i > 0) sb.append(",");
                SearchAlgorithms.BenchmarkItem it = lastSearchReport.items.get(i);
                sb.append("{");
                sb.append("\"key\":").append(jsonStr(it.key)).append(",");
                sb.append("\"name\":").append(jsonStr(it.name)).append(",");
                sb.append("\"complexity\":").append(jsonStr(it.complexity)).append(",");
                sb.append("\"setupMs\":").append(String.format(java.util.Locale.US, "%.2f", it.setupNs / 1_000_000.0)).append(",");
                sb.append("\"searchTotalNs\":").append(it.searchTotalNs).append(",");
                sb.append("\"searchTotalMs\":").append(String.format(java.util.Locale.US, "%.4f", it.searchTotalNs / 1_000_000.0)).append(",");
                sb.append("\"avgMicros\":").append(String.format(java.util.Locale.US, "%.3f", it.avgMicros)).append(",");
                sb.append("\"avgComparisons\":").append(String.format(java.util.Locale.US, "%.1f", it.avgComparisons)).append(",");
                sb.append("\"foundCount\":").append(it.foundCount);
                sb.append("}");
            }
            sb.append("]}");
        }
        sb.append("}");
        return sb.toString();
    }

    private static String jobToJson(JobInfo j) {
        long elapsedMs = "RUNNING".equals(j.status)
                ? (System.currentTimeMillis() - j.startedAtMs)
                : (j.finishedAtMs - j.startedAtMs);
        StringBuilder sb = new StringBuilder(256);
        sb.append("{");
        sb.append("\"id\":").append(j.id).append(",");
        sb.append("\"type\":").append(jsonStr(j.type)).append(",");
        sb.append("\"label\":").append(jsonStr(j.label)).append(",");
        sb.append("\"status\":").append(jsonStr(j.status)).append(",");
        sb.append("\"elapsedMs\":").append(Math.max(0, elapsedMs)).append(",");
        sb.append("\"durationNs\":").append(j.durationNs).append(",");
        sb.append("\"message\":").append(j.message == null ? "null" : jsonStr(j.message));
        sb.append("}");
        return sb.toString();
    }

    private static Map<String, String> parseFormBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            byte[] bytes = is.readAllBytes();
            String body = new String(bytes, StandardCharsets.UTF_8);
            return parseQuery(body);
        }
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        String[] pairs = raw.split("&");
        for (String pair : pairs) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String k = eq >= 0 ? pair.substring(0, eq) : pair;
            String v = eq >= 0 ? pair.substring(eq + 1) : "";
            map.put(URLDecoder.decode(k, StandardCharsets.UTF_8),
                    URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
        return map;
    }

    private static int parseIntOrDefault(String s, int def) {
        if (s == null || s.trim().isEmpty()) return def;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static Double parseBoundedDouble(String s, double min, double max) {
        if (s == null || s.trim().isEmpty()) return null;
        try {
            double v = Double.parseDouble(s.trim().replace(',', '.'));
            if (Double.isNaN(v) || Double.isInfinite(v) || v < min || v > max) return null;
            return v;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, "{\"error\":" + jsonStr(message) + "}");
    }

    private static String jsonStr(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
