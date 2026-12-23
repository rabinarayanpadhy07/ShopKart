package com.example.demo.repository;

import com.example.demo.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Integer> {
    @Query("SELECT oi FROM OrderItem oi WHERE oi.order.orderId = :orderId")
    List<OrderItem> findByOrderId(String orderId);

    @Query("SELECT oi FROM OrderItem oi JOIN FETCH oi.order WHERE oi.order.orderId IN :orderIds")
    List<OrderItem> findByOrderIdIn(List<String> orderIds);

    @Query("SELECT oi FROM OrderItem oi JOIN FETCH oi.order o WHERE o.userId = :userId " +
           "AND o.status NOT IN (com.example.demo.entity.OrderStatus.FAILED, com.example.demo.entity.OrderStatus.PENDING)")
    List<OrderItem> findSuccessfulOrderItemsByUserId(int userId);

    @Query("SELECT COUNT(oi) > 0 FROM OrderItem oi WHERE oi.order.userId = :userId AND oi.order.status = com.example.demo.entity.OrderStatus.DELIVERED AND oi.productId = :productId")
    boolean hasUserPurchasedProduct(int userId, int productId);

    @Query("SELECT COALESCE(c.categoryName, 'Uncategorized / Deleted Product'), COALESCE(SUM(oi.quantity), 0) " +
           "FROM OrderItem oi JOIN oi.order o " +
           "LEFT JOIN Product p ON p.productId = oi.productId " +
           "LEFT JOIN p.category c " +
           "WHERE o.createdAt >= :start AND o.createdAt < :end " +
           "AND o.status NOT IN (com.example.demo.entity.OrderStatus.PENDING, com.example.demo.entity.OrderStatus.FAILED, com.example.demo.entity.OrderStatus.CANCELLED, com.example.demo.entity.OrderStatus.RETURNED, com.example.demo.entity.OrderStatus.REFUNDED) " +
           "GROUP BY c.categoryName")
    List<Object[]> aggregateCategorySalesBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(c.categoryName, 'Uncategorized / Deleted Product'), COALESCE(SUM(oi.quantity), 0) " +
           "FROM OrderItem oi JOIN oi.order o " +
           "LEFT JOIN Product p ON p.productId = oi.productId " +
           "LEFT JOIN p.category c " +
           "WHERE o.status NOT IN (com.example.demo.entity.OrderStatus.PENDING, com.example.demo.entity.OrderStatus.FAILED, com.example.demo.entity.OrderStatus.CANCELLED, com.example.demo.entity.OrderStatus.RETURNED, com.example.demo.entity.OrderStatus.REFUNDED) " +
           "GROUP BY c.categoryName")
    List<Object[]> aggregateOverallCategorySales();
}