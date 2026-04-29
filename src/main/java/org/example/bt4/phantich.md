# PHẦN A — PHÂN TÍCH VÀ ĐỀ XUẤT

## 1. Phân tích Input và Output

### Dữ liệu đầu vào (Controller sang Service)

* `String categoryName`: Tên danh mục sản phẩm cần áp dụng giảm giá.
* `double discountPercentage`: Tỷ lệ phần trăm giảm giá.

### Kết quả mong đợi (Output)

* **Trường hợp thành công:** Thông báo "Cập nhật thành công X sản phẩm".
* **Trường hợp lỗi:**
    * Phần trăm giảm giá không hợp lệ (ví dụ: số âm hoặc > 100%).
    * Không tìm thấy sản phẩm nào thuộc danh mục hoặc trạng thái phù hợp để cập nhật.

## 2. Các giải pháp kỹ thuật

### Giải pháp 1: Tải Entity lên RAM và lưu hàng loạt (Load → Update → saveAll)

**Cách triển khai:**

1. Truy vấn danh sách: `List<Product> products = repo.findByCategoryNameAndStatus(categoryName, "ACTIVE");`
2. Duyệt qua danh sách và tính toán lại giá mới cho từng đối tượng.
3. Lưu lại toàn bộ: `repo.saveAll(products);`

**Cơ chế hoạt động:**

* JPA tải toàn bộ 50.000 bản ghi vào Persistence Context (RAM).
* Hibernate thực hiện theo dõi thay đổi thông qua cơ chế Dirty Checking.
* Khi commit giao dịch, Hibernate tạo ra hàng chục nghìn câu lệnh UPDATE riêng lẻ.

### Giải pháp 2: Cập nhật trực tiếp bằng JPQL (@Modifying)

**Cách triển khai:**
Sử dụng annotation `@Modifying` kết hợp với câu lệnh `UPDATE` trực tiếp trong Repository.

```java

@Modifying
@Query("""
            UPDATE Product p
            SET p.price = p.price - (p.price * :discount / 100)
            WHERE p.category.name = :categoryName
            AND p.status = 'ACTIVE'
        """)
int updatePriceByCategory(@Param("categoryName") String categoryName, @Param("discount") double discount);
```

**Cơ chế hoạt động:**

* Không tải dữ liệu lên RAM (không tạo Entity).
* Cơ sở dữ liệu tự xử lý logic tính toán thông qua một câu lệnh SQL duy nhất.
* Phương thức trả về số lượng dòng (bản ghi) bị tác động bởi lệnh Update.

---

# PHẦN B — SO SÁNH CHI TIẾT

| Tiêu chí                  | Giải pháp 1 (Load RAM)                    | Giải pháp 2 (JPQL UPDATE)                   |
|:--------------------------|:------------------------------------------|:--------------------------------------------|
| **Tiêu tốn RAM**          | Rất cao (chứa 50.000 Entity)              | Gần như không đáng kể                       |
| **Hiệu năng**             | Chậm (do xử lý tuần tự)                   | Rất nhanh                                   |
| **Số lượng truy vấn**     | Khoảng 50.000 câu UPDATE                  | Duy nhất 1 câu UPDATE                       |
| **Thời gian Transaction** | Kéo dài                                   | Ngắn                                        |
| **Tính nhất quán**        | An toàn (đồng bộ với Persistence Context) | Có rủi ro lệch dữ liệu giữa DB và Cache RAM |
| **Khả năng mở rộng**      | Kém                                       | Tốt                                         |

### Phân tích rủi ro của Giải pháp 2

Do cập nhật trực tiếp trong DB nên JPQL UPDATE sẽ bỏ qua Persistence Context (Lớp Cache cấp 1 của Hibernate). Nếu trước
đó trong cùng một Session đã tải dữ liệu Product lên RAM, dữ liệu đó sẽ trở nên cũ (stale data).

**Cách xử lý:**
Sử dụng các thuộc tính sau trong annotation để buộc Hibernate đồng bộ lại:
`@Modifying(clearAutomatically = true, flushAutomatically = true)`

---

# KẾT LUẬN

Đối với yêu cầu xử lý **50.000 bản ghi**, **Giải pháp 2 (JPQL UPDATE)** là lựa chọn tối ưu nhất.

**Lý do:**

1. Tối ưu số lượng truy vấn: Chỉ tốn 1 query thay vì n query.
2. Tiết kiệm tài nguyên: Tránh tình trạng tràn bộ nhớ (Out of Memory) khi tải lượng lớn dữ liệu.
3. Phù hợp với các tác vụ xử lý hàng loạt (Batch Processing).

PHẦN C — Thiết kế & Code

1. Luồng xử lý Service
   Flow logic
    1. Validate discount

        * Nếu < 0 hoặc > 100 → throw Exception (Bẫy 1)

    2. Kiểm tra tồn tại sản phẩm

        * countByCategoryAndStatus
        * Nếu = 0 → throw Exception (Bẫy 2)

    3. Gọi repository UPDATE
    4. Trả về số lượng đã update