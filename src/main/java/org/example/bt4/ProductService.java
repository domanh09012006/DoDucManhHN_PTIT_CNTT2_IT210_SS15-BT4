package org.example.bt4;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;

    @Transactional
    public String applyDiscount(String categoryName, double discount) {

        // ===== Bẫy 1: Discount không hợp lệ =====
        if (discount < 0 || discount > 100) {
            throw new BadRequestException("Phần trăm giảm giá phải nằm trong khoảng 0 - 100");
        }

        // ===== Bẫy 2: Không có sản phẩm =====
        long count = productRepository.countByCategoryNameAndStatus(categoryName, "ACTIVE");

        if (count == 0) {
            throw new BadRequestException("Không tìm thấy sản phẩm nào để cập nhật");
        }

        // ===== Update =====
        int updatedRows = productRepository.updatePriceByCategory(categoryName, discount);

        return "Cập nhật thành công " + updatedRows + " sản phẩm";
    }
}
