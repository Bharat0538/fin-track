package com.fintrack.analytics.controller;

import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.RestTemplate;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/analytics/recurring")
@RequiredArgsConstructor
public class RecurringAnalyticsController {

    private final RestTemplate restTemplate;

    @Value("${fintrack.api.base-url:http://localhost:8080}")
    private String baseUrl;

    @GetMapping("/detected")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getDetectedPatterns(
            @RequestParam(defaultValue = "70.0") double minConfidence,
            Authentication authentication) {
        
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        
        // In a microservices environment, we'd use Feign or WebClient. 
        // Here we do a loopback internal REST call to the personal module's hidden endpoint to fetch raw entities, 
        // since Analytics shouldn't strictly depend on Personal's DB schema directly via JPA.
        String url = baseUrl + "/api/v1/personal/users/" + user.getId() + "/recurring-patterns";
        
        ResponseEntity<List<Map<String, Object>>> personalResponse = restTemplate.exchange(
                url,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<Map<String, Object>>>() {}
        );
        
        List<Map<String, Object>> patterns = personalResponse.getBody();
        if (patterns != null) {
            patterns = patterns.stream()
                .filter(p -> {
                    Number conf = (Number) p.get("confidence");
                    return conf != null && conf.doubleValue() >= minConfidence;
                })
                .toList();
        }

        return ResponseEntity.ok(ApiResponse.success(patterns, "Detected recurring patterns retrieved"));
    }
}
