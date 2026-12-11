package com.mypractice.genai.chat;

import com.mypractice.genai.chat.service.OrderService;
import com.mypractice.genai.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class OrderChatControllerTests {
    private ChatClient client;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        client = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        mvc = MockMvcBuilders.standaloneSetup(new ChatMemoryController(client,
                        MessageWindowChatMemory.builder().build(), new OrderService()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void orderQuestionRegistersToolsAndKeepsUserIdentityOutOfPromptParameters() throws Exception {
        var request = mock(ChatClient.ChatClientRequestSpec.class, RETURNS_SELF);
        var response = mock(ChatClient.CallResponseSpec.class);
        when(client.prompt()).thenReturn(request);
        when(request.call()).thenReturn(response);
        when(response.content()).thenReturn("You have five orders.");

        mvc.perform(post("/v1/api/chat-memory/chat/orders")
                        .param("user-id", "user-1").param("conversationId", "demo-1")
                        .contentType(MediaType.TEXT_PLAIN).content("What is my order?"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value("demo-1"))
                .andExpect(jsonPath("$.answer").value("You have five orders."));

        verify(request).user("What is my order?");
        verify(request).toolContext(java.util.Map.of("userId", "user-1"));
        verify(request).tools(any(OrderService.class));
        verify(request).advisors(any(MessageChatMemoryAdvisor.class));
    }

    @Test
    void missingOrBlankUserIdReturns400WithoutModelCall() throws Exception {
        mvc.perform(post("/v1/api/chat-memory/chat/orders")
                        .contentType(MediaType.TEXT_PLAIN).content("What is my order?"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/api/chat-memory/chat/orders").param("user-id", " ")
                        .contentType(MediaType.TEXT_PLAIN).content("What is my order?"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(client);
    }

    @Test
    void ordersRequirePlainText() throws Exception {
        mvc.perform(post("/v1/api/chat-memory/chat/orders").param("user-id", "user-1")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
        verifyNoInteractions(client);
    }

    @Test
    void blankBasicConversationReturns400WithoutModelCall() throws Exception {
        mvc.perform(post("/v1/api/chat-memory").param("conversationId", " ")
                        .contentType(MediaType.TEXT_PLAIN).content("Hello"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(client);
    }
}
