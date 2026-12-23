package com.example.demo.service;

import com.example.demo.entity.Order;
import com.example.demo.entity.OrderItem;
import com.example.demo.entity.OrderStatus;
import com.example.demo.repository.CartRepository;
import com.example.demo.repository.OrderItemRepository;
import com.example.demo.repository.OrderRepository;
import com.example.demo.repository.ProductRepository;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentService {

    @Value("${razorpay.key_id}")
    private String razorpayKeyId;

    @Value("${razorpay.key_secret}")
    private String razorpayKeySecret;

    private volatile RazorpayClient cachedClient;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;

    public PaymentService(OrderRepository orderRepository,
                          OrderItemRepository orderItemRepository,
                          CartRepository cartRepository,
                          ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
    }

    private RazorpayClient getClient() throws RazorpayException {
        RazorpayClient client = cachedClient;
        if (client == null) {
            synchronized (this) {
                if (cachedClient == null) {
                    cachedClient = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
                }
                client = cachedClient;
            }
        }
        return client;
    }

    /**
     * Calls Razorpay outside any database transaction so a slow gateway request
     * does not hold a pooled DB connection, then persists the order in a short transaction.
     */
    public String createOrder(int userId, BigDecimal totalAmount, List<OrderItem> orderItems, Integer addressId, String formattedAddress) throws RazorpayException {
        if (!isConfigured(razorpayKeyId) || !isConfigured(razorpayKeySecret)) {
            throw new IllegalStateException(
                "Razorpay is not configured. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET to real test-mode " +
                "credentials from your Razorpay dashboard (see .env.example) - payments cannot be processed with placeholder keys.");
        }

        long amountInPaise = totalAmount.multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

        var orderRequest = new JSONObject();
        orderRequest.put("amount", amountInPaise);
        orderRequest.put("currency", "INR");
        orderRequest.put("receipt", "txn_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));

        com.razorpay.Order razorpayOrder = getClient().orders.create(orderRequest);
        String orderId = razorpayOrder.get("id");

        persistPendingOrder(orderId, userId, totalAmount, orderItems, addressId, formattedAddress);
        return orderId;
    }

    @Transactional
    protected void persistPendingOrder(String orderId, int userId, BigDecimal totalAmount, List<OrderItem> orderItems, Integer addressId, String formattedAddress) {
        Order order = new Order();
        order.setOrderId(orderId);
        order.setUserId(userId);
        order.setTotalAmount(totalAmount);
        order.setStatus(OrderStatus.PENDING);
        order.setCreatedAt(LocalDateTime.now());
        order.setAddressId(addressId);
        order.setFormattedAddress(formattedAddress);
        orderRepository.save(order);

        for (OrderItem item : orderItems) {
            item.setOrder(order);
        }
        orderItemRepository.saveAll(orderItems);
    }

    private static boolean isConfigured(String value) {
        return value != null && !value.isBlank() && !value.startsWith("your-razorpay");
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean verifyPayment(String razorpayOrderId, String razorpayPaymentId, String razorpaySignature, int userId) {
        if (razorpayOrderId == null || razorpayOrderId.isBlank()
                || razorpayPaymentId == null || razorpayPaymentId.isBlank()
                || razorpaySignature == null || razorpaySignature.isBlank()) {
            throw new IllegalArgumentException("Missing payment verification parameters");
        }

        JSONObject attributes = new JSONObject();
        attributes.put("razorpay_order_id", razorpayOrderId);
        attributes.put("razorpay_payment_id", razorpayPaymentId);
        attributes.put("razorpay_signature", razorpaySignature);

        boolean isSignatureValid;
        try {
            isSignatureValid = com.razorpay.Utils.verifyPaymentSignature(attributes, razorpayKeySecret);
        } catch (Exception e) {
            throw new RuntimeException("Payment signature verification failed", e);
        }

        if (!isSignatureValid) {
            return false;
        }

        Order order = orderRepository.findById(razorpayOrderId)
            .orElseThrow(() -> new RuntimeException("Order not found"));
        if (order.getUserId() != userId) {
            throw new RuntimeException("Payment order does not belong to this user");
        }
        if (order.getStatus() == OrderStatus.SUCCESS) {
            return true;
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new RuntimeException("Order is not payable in its current state: " + order.getStatus());
        }

        order.setStatus(OrderStatus.SUCCESS);
        order.setUpdatedAt(LocalDateTime.now());
        orderRepository.save(order);

        List<OrderItem> orderItems = orderItemRepository.findByOrderId(razorpayOrderId);
        for (OrderItem orderItem : orderItems) {
            int updated = productRepository.decrementStockIfAvailable(orderItem.getProductId(), orderItem.getQuantity());
            if (updated == 0) {
                throw new RuntimeException("Insufficient stock for product ID: " + orderItem.getProductId());
            }
        }

        cartRepository.deleteAllCartItemsByUserId(userId);

        return true;
    }
}
