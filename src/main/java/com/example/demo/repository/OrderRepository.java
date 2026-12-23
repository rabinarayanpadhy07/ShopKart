package com.example.demo.repository;

import com.example.demo.entity.Order;
import com.example.demo.entity.OrderStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<Order, String> {
    List<Order> findAllByOrderByCreatedAtDesc();

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o " +
           "WHERE o.createdAt >= :start AND o.createdAt < :end " +
           "AND o.status NOT IN (com.example.demo.entity.OrderStatus.PENDING, com.example.demo.entity.OrderStatus.FAILED, com.example.demo.entity.OrderStatus.CANCELLED, com.example.demo.entity.OrderStatus.RETURNED, com.example.demo.entity.OrderStatus.REFUNDED)")
    BigDecimal calculateBusinessBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status NOT IN (com.example.demo.entity.OrderStatus.PENDING, com.example.demo.entity.OrderStatus.FAILED, com.example.demo.entity.OrderStatus.CANCELLED, com.example.demo.entity.OrderStatus.RETURNED, com.example.demo.entity.OrderStatus.REFUNDED)")
    BigDecimal calculateOverallBusiness();

    @Query("SELECT o FROM Order o WHERE o.status = :status")
    List<Order> findAllByStatus(OrderStatus status);

    @Query("SELECT o FROM Order o WHERE o.status NOT IN (com.example.demo.entity.OrderStatus.PENDING, com.example.demo.entity.OrderStatus.FAILED, com.example.demo.entity.OrderStatus.CANCELLED, com.example.demo.entity.OrderStatus.RETURNED, com.example.demo.entity.OrderStatus.REFUNDED)")
    List<Order> findSuccessfulOrders();
}
