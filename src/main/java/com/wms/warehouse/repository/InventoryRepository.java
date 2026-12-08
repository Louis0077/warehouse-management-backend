
package com.wms.warehouse.repository;

import com.wms.warehouse.dto.InventoryResponse;
import com.wms.warehouse.entity.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface InventoryRepository
        extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByProductIdAndWarehouseId(
            Long productId,
            Long warehouseId);

    @Modifying
    @Query("""
            update Inventory i
            set i.quantity = i.quantity - :quantity, i.version = i.version + 1
            where i.product.id = :productId and i.warehouse.id = :warehouseId
              and i.quantity >= :quantity
            """)
    int decrementIfAvailable(@Param("productId") Long productId,
                             @Param("warehouseId") Long warehouseId,
                             @Param("quantity") int quantity);

    @Query("""
            select new com.wms.warehouse.dto.InventoryResponse(
                i.id, p.id, p.name, w.id, w.name, i.quantity)
            from Inventory i join i.product p join i.warehouse w
            where p.id = :productId and w.id = :warehouseId
            """)
    InventoryResponse readStock(@Param("productId") Long productId,
                                @Param("warehouseId") Long warehouseId);

    @Query("select coalesce(sum(i.quantity), 0) from Inventory i where i.product.id = :productId")
    long totalQuantityForProduct(@Param("productId") Long productId);

    boolean existsByProductIdAndQuantityGreaterThan(Long productId, int quantity);

    List<Inventory> findByWarehouseId(Long warehouseId, Pageable page);

    List<Inventory> findByProductId(Long productId, Pageable page);
}
