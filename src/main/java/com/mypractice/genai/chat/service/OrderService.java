package com.mypractice.genai.chat.service;

import com.mypractice.genai.chat.OrderStatusEnum;
import com.mypractice.genai.chat.dto.OrderDto;
import com.mypractice.genai.chat.dto.OrderLookupResult;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import static com.mypractice.genai.chat.OrderStatusEnum.*;

@Component
public class OrderService {
    private final ConcurrentMap<Long, OrderDto> orders = new ConcurrentHashMap<>();

    public OrderService() {
        OrderStatusEnum[] stages = {CREATED, PENDING, PAID, DELIVERED, COMPLETED};
        int ordersPerStage = 4;
        for (int i = 0; i < stages.length * ordersPerStage; i++) {
            long orderId = 101L + i;
            int stageIndex = i / ordersPerStage;
            OrderStatusEnum status = stages[stageIndex];
            OrderStatusEnum nextStage = stageIndex + 1 < stages.length ? stages[stageIndex + 1] : null;
            String userId = "user-" + (i % ordersPerStage + 1);
            BigDecimal totalAmount = BigDecimal.valueOf(49_99L + i * 10_00L, 2);
            orders.put(orderId, new OrderDto(orderId, status, totalAmount, userId, nextStage));
        }

    }

    @Tool(description = "Look up an order by ID for the user supplied by the application context. Does not change the order. Returns the current status, total amount, and next stage when found.")
    public OrderLookupResult getOrder(@ToolParam(description = "Order ID, for example 109") long orderId, ToolContext toolContext) {
        String userId = userIdFrom(toolContext);
        OrderDto order = orders.get(orderId);
        return lookupResult(order, userId);
    }

    @Tool(description = "List all orders for the user supplied by the application context. Use when asked 'what is my order' or 'what are my orders' without a specific order ID. Does not change orders.")
    public List<OrderDto> getMyOrders(ToolContext toolContext) {
        String userId = userIdFrom(toolContext);
        return orders.values().stream()
                .filter(order -> order.userId().equals(userId))
                .sorted(Comparator.comparing(OrderDto::orderId))
                .toList();
    }

    private String userIdFrom(ToolContext context) {
        Object userId = context == null ? null : context.getContext().get("userId");
        if (!(userId instanceof String value) || value.isBlank()) {
            throw new IllegalArgumentException("A non-blank userId is required in the application tool context.");
        }
        return value;
    }

    private OrderLookupResult lookupResult(OrderDto order, String userId) {
        if (order == null || !order.userId().equals(userId)) {
            return new OrderLookupResult("Order not found.", null);
        }
        return new OrderLookupResult("Current order status: " + order.status(), order);
    }

    // Explicit application operation, deliberately not exposed as an AI tool.
    public OrderLookupResult setNextStage(long orderId, String userId) {
        OrderDto updated = orders.computeIfPresent(orderId, (id, order) -> {
            if (!order.userId().equals(userId) || order.nextStage() == null) {
                return order;
            }

            OrderStatusEnum newStatus = order.nextStage();
            OrderStatusEnum newNextStage = switch (newStatus) {
                case CREATED -> PENDING;
                case PENDING -> PAID;
                case PAID -> DELIVERED;
                case DELIVERED -> COMPLETED;
                case COMPLETED -> null;
            };

            return new OrderDto(order.orderId(), newStatus, order.totalAmount(), order.userId(), newNextStage);
        });

        return lookupResult(updated, userId);
    }
}
