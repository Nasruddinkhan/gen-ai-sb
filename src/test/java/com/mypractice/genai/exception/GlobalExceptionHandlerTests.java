package com.mypractice.genai.exception;

import com.openai.errors.OpenAIIoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.net.ssl.SSLHandshakeException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTests {

    @Test
    void openAiConnectionFailureReturns502AndLogsNestedCause(CapturedOutput output) throws Exception {
        MockMvcBuilders.standaloneSetup(new FailingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build()
                .perform(post("/test-openai-failure"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.exception").value("OpenAIIoException"))
                .andExpect(jsonPath("$.message").value(
                        "Could not communicate with OpenAI. Check the server logs for the connection failure."));

        assertThat(output.getAll()).contains("path=/test-openai-failure", "status=502",
                "OpenAIIoException", "SSLHandshakeException", "Test certificate failure");
    }

    @RestController
    static class FailingController {
        @PostMapping("/test-openai-failure")
        String fail() {
            throw new OpenAIIoException("Request failed",
                    new SSLHandshakeException("Test certificate failure"));
        }
    }
}
