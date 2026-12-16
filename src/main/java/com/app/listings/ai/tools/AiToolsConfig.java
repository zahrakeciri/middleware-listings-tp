package com.app.listings.ai.tools;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiToolsConfig {

    @Bean
    public ToolCallbackProvider listingToolProvider(ListingTools listingTools) {
        return MethodToolCallbackProvider.builder().toolObjects(listingTools).build();
    }
}
