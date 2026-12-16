package com.app.listings.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;

@Configuration
public class OpenApiConfig {

    @Bean
    public GroupedOpenApi listingsV1() {
        return group("listings-v1", "Listings API V1", "1");
    }

    @Bean
    public GroupedOpenApi listingsV2() {
        return group("listings-v2", "Listings API V2", "2");
    }

    private static GroupedOpenApi group(String name, String title, String version) {
        return GroupedOpenApi.builder()
                .group(name)
                .addOpenApiMethodFilter(method -> belongsTo(method, version))
                .addOpenApiCustomizer(openApi -> openApi.getInfo().title(title).version(version))
                .build();
    }

    private static boolean belongsTo(Method method, String version) {
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
        if (mapping == null || mapping.version().isEmpty()) {
            return true;
        }
        return mapping.version().equals(version);
    }
}