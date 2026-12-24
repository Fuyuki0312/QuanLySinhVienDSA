# Hệ thống quản lý điểm sinh viên

Đồ án cuối kỳ môn Cấu trúc dữ liệu và Giải thuật (DSA).

## 1. Thông tin nhóm

- Lớp: 01
- Tên nhóm: Nhóm 1
- Đề tài 14: Quản lý điểm sinh viên

## 2. Danh sách thành viên

| MSSV     | Họ và tên               |
|----------|-------------------------|
| 25110097 | Nguyễn Huỳnh Đăng Khánh |
| 25110266 | Đào Đức Mạnh            |
| 22110188 | Nguyễn Đỗ Trung Nghĩa   |
| 25110264 | Hồ Minh Luân            |

## 3. Chức năng chính

- Quản lý thông tin và điểm sinh viên.
- Tìm kiếm, lọc và thống kê kết quả học tập.
- Nhập và xuất dữ liệu CSV.
- Đo và so sánh hiệu năng các thuật toán sắp xếp và tìm kiếm.

## 4. Hướng dẫn biên dịch và chạy

Môi trường khuyến nghị: JDK 21.

Mở Terminal hoặc Command Prompt tại thư mục gốc của project.

Biên dịch:

```bash
javac -encoding UTF-8 -d out src/*.java
```

Chạy chương trình:

```bash
java -cp out Main
```

Ngoài ra, có thể mở project bằng IntelliJ IDEA và chạy
hàm main trong file `src/Main.java`.

## 5. Dữ liệu mẫu

File `src/sample_students.csv` chứa dữ liệu mẫu của 30 sinh viên.

Để nhập dữ liệu mẫu:

1. Chọn `1. Managing Mode`.
2. Chọn chức năng số `9` để nhập CSV.
3. Nhập đường dẫn `src/sample_students.csv`.
4. Chọn chức năng số `1` để hiển thị danh sách sinh viên.

Người dùng cũng có thể tạo dữ liệu giả lập trong
Experiment Mode để thử nghiệm hiệu năng thuật toán.