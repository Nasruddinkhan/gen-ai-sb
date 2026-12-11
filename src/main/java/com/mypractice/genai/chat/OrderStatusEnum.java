package com.mypractice.genai.chat;


public enum OrderStatusEnum {
    CREATED,
    PENDING,
    PAID,
    DELIVERED,
    COMPLETED;

    public String getStatus() {
        return name();
    }
}
