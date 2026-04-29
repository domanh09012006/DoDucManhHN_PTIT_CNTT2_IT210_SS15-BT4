package org.example.bt4;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    long countByCategoryNameAndStatus(String categoryName, String status);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Product p
        SET p.price = p.price - (p.price * :discount / 100)
        WHERE p.category.name = :categoryName
        AND p.status = 'ACTIVE'
    """)
    int updatePriceByCategory(@Param("categoryName") String categoryName,
                              @Param("discount") double discount);
}
