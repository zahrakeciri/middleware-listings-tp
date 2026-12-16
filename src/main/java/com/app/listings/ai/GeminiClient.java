package com.app.listings.ai;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Calls the Gemini model. Every failure becomes a GeminiUnavailableException. */
@Component
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final String model;
    private final int timeoutMs;

    public GeminiClient(@Value("${listings.ai.model:gemini-flash-latest}") String model,
                        @Value("${listings.ai.timeout-ms:10000}") int timeoutMs) {
        this.model = model;
        this.timeoutMs = timeoutMs;
    }

    public String describe(String prompt) {
        String key = System.getenv("GEMINI_API_KEY");
        if (key == null || key.isBlank()) {
            throw new GeminiUnavailableException("GEMINI_API_KEY is not set");
        }
        HttpOptions options = HttpOptions.builder()
                .timeout(timeoutMs)
                .retryOptions(HttpRetryOptions.builder().attempts(1).build())
                .build();
        try (Client client = Client.builder().apiKey(key).httpOptions(options).build()) {
            String text = client.models.generateContent(model, prompt, null).text();
            if (text == null || text.isBlank()) {
                throw new GeminiUnavailableException("The model returned no text");
            }
            return text.strip();
        } catch (GeminiUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("Gemini call failed: {}", e.getMessage());
            throw new GeminiUnavailableException("The model could not be reached");
        }
    }
}
