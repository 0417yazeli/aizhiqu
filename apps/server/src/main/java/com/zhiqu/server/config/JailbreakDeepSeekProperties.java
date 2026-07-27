package com.zhiqu.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jailbreak.deepseek")
public record JailbreakDeepSeekProperties(String baseUrl, String apiKey, String model) {
    public boolean configured() { return apiKey != null && !apiKey.isBlank(); }
    public String resolvedBaseUrl() { return baseUrl == null || baseUrl.isBlank() ? "https://api.deepseek.com" : baseUrl.replaceAll("/+$", ""); }
    public String resolvedModel() { return model == null || model.isBlank() ? "deepseek-chat" : model; }
}
