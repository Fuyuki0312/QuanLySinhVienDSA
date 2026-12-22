public class Student {
    public static final String DEFAULT_CLASS = "25110A";

    // 1. Thuộc tính (mssv dùng final vì không bao giờ sửa mã số sinh viên)
    private final String mssv;
    private String name;
    private String className;
    private double gpa4;
    private double gpa10;

    // 2. Hàm dựng 4 tham số (giữ tương thích ngược, mặc định lớp 25110A)
    public Student(String mssv, String name, double gpa4, double gpa10) {
        this(mssv, name, DEFAULT_CLASS, gpa4, gpa10);
    }

    // Hàm dựng 5 tham số đầy đủ (có lớp học)
    public Student(String mssv, String name, String className, double gpa4, double gpa10) {
        this.mssv = mssv;
        this.name = name;
        this.className = (className == null || className.trim().isEmpty()) ? DEFAULT_CLASS : className.trim();
        this.gpa4 = gpa4;
        this.gpa10 = gpa10;
    }

    // 3. Getters
    public String getMssv() {
        return mssv;
    }

    public String getName() {
        return name;
    }

    public String getClassName() {
        return className;
    }

    public double getGpa4() {
        return gpa4;
    }

    public double getGpa10() {
        return gpa10;
    }

    // 4. Setters
    public void setName(String name) {
        this.name = name;
    }

    public void setClassName(String className) {
        this.className = (className == null || className.trim().isEmpty()) ? DEFAULT_CLASS : className.trim();
    }

    public void setGpa4(double gpa4) {
        this.gpa4 = gpa4;
    }

    public void setGpa10(double gpa10) {
        this.gpa10 = gpa10;
    }

    // 5. Cập nhật thông tin sinh viên (giữ nguyên bản cũ + thêm bản có lớp)
    public void updateInfo(String name, double gpa4, double gpa10) {
        this.name = name;
        this.gpa4 = gpa4;
        this.gpa10 = gpa10;
    }

    public void updateInfo(String name, String className, double gpa4, double gpa10) {
        this.name = name;
        setClassName(className);
        this.gpa4 = gpa4;
        this.gpa10 = gpa10;
    }

    // 6. Định dạng chuỗi khi in đối tượng Student ra console
    @Override
    public String toString() {
        return String.format("%-12s | %-22s | %-8s | GPA4: %-4.2f | GPA10: %-5.2f",
                mssv, name, className, gpa4, gpa10);
    }
}
