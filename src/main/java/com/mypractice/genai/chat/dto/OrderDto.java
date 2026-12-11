package com.mypractice.genai.chat.dto;

import com.mypractice.genai.chat.OrderStatusEnum;

import java.math.BigDecimal;

public record OrderDto(
        Long orderId,
        OrderStatusEnum status,
        BigDecimal totalAmount,
        String userId,
        OrderStatusEnum nextStage
) {


}