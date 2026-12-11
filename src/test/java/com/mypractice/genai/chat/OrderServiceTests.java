package com.mypractice.genai.chat;

import com.mypractice.genai.chat.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class OrderServiceTests {
    private final OrderService service = new OrderService();
    private ToolContext context(String user) {
        return new ToolContext(Map.of("userId", user));
    }

    @Test
    void listsOnlyRequestedUsersOrdersInOrder() {
        var orders = service.getMyOrders(context("user-1"));
        assertThat(orders).extracting(order -> order.orderId()).containsExactly(101L, 105L, 109L, 113L, 117L);
        assertThat(orders).allMatch(order -> order.userId().equals("user-1"));
        assertThat(service.getMyOrders(context("unknown"))).isEmpty();
    }

    @Test
    void repeatedLookupsNeverAdvanceStatus() {
        var first = service.getOrder(101, context("user-1"));
        assertThat(first.order().status()).isEqualTo(OrderStatusEnum.CREATED);
        assertThat(service.getOrder(101, context("user-1"))).isEqualTo(first);
        assertThat(service.getMyOrders(context("user-1")).getFirst()).isEqualTo(first.order());
    }

    @Test
    void wrongUserAndMissingOrdersReturnNoDetailsAndCannotChangeStatus() {
        assertThat(service.getOrder(101, context("user-2")).order()).isNull();
        assertThat(service.getOrder(999, context("user-1")).order()).isNull();
        assertThat(service.setNextStage(101, "user-2").order()).isNull();
        assertThat(service.getOrder(101, context("user-1")).order().status()).isEqualTo(OrderStatusEnum.CREATED);
    }

    @Test
    void explicitTransitionEndsWithNullNextStage() {
        var completed = service.setNextStage(113, "user-1").order();
        assertThat(completed.status()).isEqualTo(OrderStatusEnum.COMPLETED);
        assertThat(completed.nextStage()).isNull();
        assertThat(service.setNextStage(113, "user-1").order()).isEqualTo(completed);
    }

    @Test
    void rejectsMissingToolIdentity() {
        assertThatThrownBy(() -> service.getMyOrders(new ToolContext(Map.of())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.getOrder(101, context(" ")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
