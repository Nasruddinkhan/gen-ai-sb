package com.mypractice.genai.chat.dto;

public record OrderLookupResult(
        String message,
        OrderDto order
) {
}