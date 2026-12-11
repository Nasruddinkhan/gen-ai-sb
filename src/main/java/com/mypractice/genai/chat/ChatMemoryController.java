package com.mypractice.genai.chat;

import com.mypractice.genai.chat.service.OrderService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/v1/api/chat-memory")
@Profile("openai")
public class ChatMemoryController {

    private final ChatClient chatClient;
    private final MessageChatMemoryAdvisor memoryAdvisor;
    private final OrderService orderService;
    public ChatMemoryController(ChatClient chatClient, ChatMemory chatMemory, OrderService orderService) {
        this.chatClient = chatClient;
        this.memoryAdvisor = MessageChatMemoryAdvisor.builder(chatMemory).build();
        this.orderService = orderService;
    }

    @PostMapping(consumes = MediaType.TEXT_PLAIN_VALUE)
    public ChatClientResponse getMessage(
            @RequestParam("conversationId") String conversationId,
            @RequestBody String userPrompt) {
        if (conversationId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "conversationId must not be blank.");
        }
        return chatClient.prompt()
                .system("Give a concise, specific answer.")
                .user(userPrompt)
                .advisors(memoryAdvisor)
                .advisors(a ->
                        a.param(ChatMemory.CONVERSATION_ID, "chat:" + conversationId))
                .call()
                .chatClientResponse();
    }

    @PostMapping(path = "/chat/orders",consumes = MediaType.TEXT_PLAIN_VALUE)
    public ChatResponse chat(@RequestParam(name = "user-id", required = false) String userId,
                                   @RequestParam(name = "conversationId", required = false) String conversationId,
                                   @RequestBody String msg) {
        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "user-id is required for this simulated-user demo.");
        }
         conversationId  = conversationId == null || conversationId.isBlank()
                ? UUID.randomUUID().toString()
                : conversationId;
        String memoryKey = "orders:" + userId.length() + ":" + userId + ":" + conversationId;
        String answer = chatClient.prompt()
                .system("""
                        You are an order assistant for a simulated-user learning demo.
                        For "what is my order" or "what are my orders" without an ID,
                        use getMyOrders and summarize the available orders.
                        Use getOrder when a specific order ID is provided or a follow-up
                        clearly refers to an order in this conversation. If ambiguous,
                        ask which order the user means. Always use fresh tool results;
                        never invent orders, ownership, amounts, or statuses.
                        An empty list means no orders were found for this user.
                        Lookups do not change order status. A null next stage means complete.
                        """)
                .user(msg)
                .advisors(memoryAdvisor)
                .tools(orderService)
                .toolContext(Map.of("userId", userId))
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, memoryKey))
                .call()
                .content();

        return new ChatResponse(conversationId, answer);
    }

    public record ChatResponse(String conversationId, String answer) {
    }
}
