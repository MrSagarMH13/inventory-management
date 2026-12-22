package com.ablsoft.inventory.repository;

import com.ablsoft.inventory.entity.Product;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /** Candidates for duplicate detection; the caller matches the exact (sku, date) pairs. */
    @EntityGraph(attributePaths = "importBatch")
    List<Product> findBySkuIn(Collection<String> skus);

    @Query("select coalesce(sum(p.unitPrice * p.quantity), 0) from Product p")
    BigDecimal sumInventoryValue();

    @Query("select coalesce(sum(p.quantity), 0) from Product p")
    long sumQuantity();

    /**
     * Number of products per purchase date. The number of distinct dates is small compared to
     * the number of rows, and lets the service compute the average stock age portably.
     */
    @Query("select new com.ablsoft.inventory.repository.PurchaseDateCount(p.purchaseDate, count(p)) "
            + "from Product p group by p.purchaseDate")
    List<PurchaseDateCount> countByPurchaseDate();

    boolean existsBySkuAndPurchaseDate(@Param("sku") String sku, @Param("purchaseDate") LocalDate purchaseDate);
}
