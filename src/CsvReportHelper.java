import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Doc du lieu sinh vien tu file CSV va xuat bao cao tong hop ra file CSV (UTF-8 BOM de mo bang Excel khong loi font).
 * Ho tro dinh dang:
 *   - 5 cot: mssv,name,className,gpa4,gpa10
 *   - 4 cot: mssv,name,gpa4,gpa10 (tu gan lop mac dinh Student.DEFAULT_CLASS)
 * Tu bo dong tieu de, dong trong; bo qua dong loi hoac trung MSSV va tra ve thong ke chi tiet.
 */
public class CsvReportHelper {

    public static class ImportResult {
        public final int added;
        public final int duplicates;
        public final int invalid;

        public ImportResult(int added, int duplicates, int invalid) {
            this.added = added;
            this.duplicates = duplicates;
            this.invalid = invalid;
        }
    }

    // Doc tu duong dan file tren o dia
    public static ImportResult importFromFile(Path path, StudentManager manager) throws IOException {
        try (BufferedReader br = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return importFromReader(br, manager);
        }
    }

    // Doc tu chuoi noi dung CSV (dung cho Web upload)
    public static ImportResult importFromContent(String csvContent, StudentManager manager) throws IOException {
        try (BufferedReader br = new BufferedReader(new StringReader(csvContent == null ? "" : csvContent))) {
            return importFromReader(br, manager);
        }
    }

    private static ImportResult importFromReader(BufferedReader br, StudentManager manager) throws IOException {
        int added = 0;
        int duplicates = 0;
        int invalid = 0;

        String line;
        boolean firstNonEmpty = true;
        while ((line = br.readLine()) != null) {
            // Bo ky tu UTF-8 BOM o dau file neu co
            if (firstNonEmpty && !line.isEmpty() && line.charAt(0) == '\uFEFF') {
                line = line.substring(1);
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }

            List<String> cols = parseCsvLine(trimmed);
            if (firstNonEmpty) {
                firstNonEmpty = false;
                // Bo qua dong tieu de neu cot dau la "mssv" / "id" / "ma"
                String c0 = cols.isEmpty() ? "" : cols.get(0).trim().toLowerCase(Locale.ROOT);
                if (c0.equals("mssv") || c0.equals("id") || c0.equals("ma sv") || c0.equals("masv")) {
                    continue;
                }
            }

            if (cols.size() != 4 && cols.size() != 5) {
                invalid++;
                continue;
            }

            String mssv = cols.get(0).trim();
            String name = cols.get(1).trim();
            String className;
            String gpa4Str;
            String gpa10Str;

            if (cols.size() == 5) {
                className = cols.get(2).trim();
                gpa4Str = cols.get(3).trim();
                gpa10Str = cols.get(4).trim();
            } else {
                className = Student.DEFAULT_CLASS;
                gpa4Str = cols.get(2).trim();
                gpa10Str = cols.get(3).trim();
            }

            if (mssv.isEmpty() || name.isEmpty()) {
                invalid++;
                continue;
            }

            double gpa4;
            double gpa10;
            try {
                gpa4 = Double.parseDouble(gpa4Str.replace(',', '.'));
                gpa10 = Double.parseDouble(gpa10Str.replace(',', '.'));
            } catch (NumberFormatException e) {
                invalid++;
                continue;
            }

            if (Double.isNaN(gpa4) || Double.isInfinite(gpa4) || gpa4 < 0.0 || gpa4 > 4.0
                    || Double.isNaN(gpa10) || Double.isInfinite(gpa10) || gpa10 < 0.0 || gpa10 > 10.0) {
                invalid++;
                continue;
            }

            if (manager.addStudent(mssv, name, className, gpa4, gpa10)) {
                added++;
            } else {
                duplicates++;
            }
        }

        return new ImportResult(added, duplicates, invalid);
    }

    // Xuat bao cao tong hop ra file CSV tren o dia
    public static void exportReportToFile(Path outputPath, StudentManager manager) throws IOException {
        try (BufferedWriter bw = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {
            writeReportCsv(bw, manager);
        }
    }

    // Tao noi dung bao cao CSV dang byte UTF-8 (dung cho Web tai file)
    public static byte[] buildReportCsvBytes(StudentManager manager) throws IOException {
        java.io.StringWriter sw = new java.io.StringWriter(8192);
        try (BufferedWriter bw = new BufferedWriter(sw)) {
            writeReportCsv(bw, manager);
        }
        return sw.toString().getBytes(StandardCharsets.UTF_8);
    }

    // Ghi 3 phan bao cao trong 1 file CSV (co UTF-8 BOM de Excel hien tieng Viet dung dau):
    // 1. Thong ke theo lop
    // 2. Danh sach canh bao hoc vu (GPA4 < 2.0)
    // 3. Bang xep hang toan bo sinh vien
    private static void writeReportCsv(BufferedWriter bw, StudentManager manager) throws IOException {
        bw.write('\uFEFF'); // UTF-8 BOM

        ArrayList<StudentManager.ClassStat> classStats = manager.getClassStatistics();
        ArrayList<Student> warnings = manager.filterByGpa4(2.0, false);
        ArrayList<Student> all = manager.getAll();

        // Phan 1: Thong ke theo lop
        bw.write("THONG KE THEO LOP");
        bw.newLine();
        bw.write("Lop,Si so,GPA4 TB,GPA10 TB,Canh bao (<2.0)");
        bw.newLine();
        for (StudentManager.ClassStat st : classStats) {
            bw.write(csvEscape(st.className));
            bw.write(',');
            bw.write(Integer.toString(st.count));
            bw.write(',');
            bw.write(String.format(Locale.US, "%.2f", st.avgGpa4));
            bw.write(',');
            bw.write(String.format(Locale.US, "%.2f", st.avgGpa10));
            bw.write(',');
            bw.write(Integer.toString(st.warningCount));
            bw.newLine();
        }
        bw.newLine();

        // Phan 2: Canh bao hoc vu
        bw.write("DANH SACH SINH VIEN CANH BAO HOC VU (GPA4 < 2.0)");
        bw.newLine();
        bw.write("STT,MSSV,Ho ten,Lop,GPA4,GPA10");
        bw.newLine();
        for (int i = 0; i < warnings.size(); i++) {
            Student s = warnings.get(i);
            bw.write(Integer.toString(i + 1));
            bw.write(',');
            bw.write(csvEscape(s.getMssv()));
            bw.write(',');
            bw.write(csvEscape(s.getName()));
            bw.write(',');
            bw.write(csvEscape(s.getClassName()));
            bw.write(',');
            bw.write(String.format(Locale.US, "%.2f", s.getGpa4()));
            bw.write(',');
            bw.write(String.format(Locale.US, "%.2f", s.getGpa10()));
            bw.newLine();
        }
        bw.newLine();

        // Phan 3: Bang xep hang toan bo sinh vien
        bw.write("BANG XEP HANG SINH VIEN (GPA4 GIAM DAN -> GPA10 GIAM DAN)");
        bw.newLine();
        bw.write("Hang,MSSV,Ho ten,Lop,GPA4,GPA10,Phan loai");
        bw.newLine();
        for (int i = 0; i < all.size(); i++) {
            Student s = all.get(i);
            String label = s.getGpa4() >= 3.2 ? "Hoc bong" : (s.getGpa4() < 2.0 ? "Canh bao hoc vu" : "Binh thuong");
            bw.write(Integer.toString(i + 1));
            bw.write(',');
            bw.write(csvEscape(s.getMssv()));
            bw.write(',');
            bw.write(csvEscape(s.getName()));
            bw.write(',');
            bw.write(csvEscape(s.getClassName()));
            bw.write(',');
            bw.write(String.format(Locale.US, "%.2f", s.getGpa4()));
            bw.write(',');
            bw.write(String.format(Locale.US, "%.2f", s.getGpa10()));
            bw.write(',');
            bw.write(label);
            bw.newLine();
        }
        bw.flush();
    }

    // Phan tach 1 dong CSV ho tro truong boc trong dau ngoac kep "..."
    private static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>(6);
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cur.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    fields.add(cur.toString());
                    cur.setLength(0);
                } else {
                    cur.append(c);
                }
            }
        }
        fields.add(cur.toString());
        return fields;
    }

    private static String csvEscape(String value) {
        if (value == null) return "";
        if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
