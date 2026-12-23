package com.example.demo.service.admin;

import com.example.demo.repository.OrderItemRepository;
import com.example.demo.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class AdminBusinessService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public AdminBusinessService(OrderRepository orderRepository, OrderItemRepository orderItemRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    public Map<String, Object> calculateMonthlyBusiness(int month, int year) {
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("Invalid month: " + month);
        }
        if (year < 2000 || year > 2100) {
            throw new IllegalArgumentException("Invalid year: " + year);
        }
        LocalDateTime start = LocalDate.of(year, month, 1).atStartOfDay();
        LocalDateTime end = start.plusMonths(1);
        return buildReportBetween(start, end);
    }

    public Map<String, Object> calculateDailyBusiness(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Invalid date: Date cannot be null");
        }
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = start.plusDays(1);
        return buildReportBetween(start, end);
    }

    public Map<String, Object> calculateYearlyBusiness(int year) {
        if (year < 2000 || year > 2100) {
            throw new IllegalArgumentException("Invalid year: " + year);
        }
        LocalDateTime start = LocalDate.of(year, 1, 1).atStartOfDay();
        LocalDateTime end = start.plusYears(1);
        return buildReportBetween(start, end);
    }

    public Map<String, Object> calculateOverallBusiness() {
        BigDecimal totalBusinessAmount = orderRepository.calculateOverallBusiness();
        if (totalBusinessAmount == null) {
            totalBusinessAmount = BigDecimal.ZERO;
        }
        Map<String, Integer> categorySales = toCategorySalesMap(orderItemRepository.aggregateOverallCategorySales());

        Map<String, Object> response = new HashMap<>();
        response.put("totalBusiness", totalBusinessAmount);
        response.put("categorySales", categorySales);
        return response;
    }

    private Map<String, Object> buildReportBetween(LocalDateTime start, LocalDateTime end) {
        BigDecimal totalBusinessAmount = orderRepository.calculateBusinessBetween(start, end);
        if (totalBusinessAmount == null) {
            totalBusinessAmount = BigDecimal.ZERO;
        }
        Map<String, Integer> categorySales = toCategorySalesMap(
                orderItemRepository.aggregateCategorySalesBetween(start, end));

        Map<String, Object> businessReport = new HashMap<>();
        businessReport.put("totalBusiness", totalBusinessAmount);
        businessReport.put("categorySales", categorySales);
        return businessReport;
    }

    private Map<String, Integer> toCategorySalesMap(List<Object[]> rows) {
        Map<String, Integer> categorySales = new HashMap<>();
        for (Object[] row : rows) {
            String categoryName = row[0] != null ? String.valueOf(row[0]) : "Uncategorized / Deleted Product";
            int quantity = row[1] instanceof Number num ? num.intValue() : 0;
            categorySales.put(categoryName, categorySales.getOrDefault(categoryName, 0) + quantity);
        }
        return categorySales;
    }
}







