package com.fintrack.analytics.controller;

import com.fintrack.analytics.dto.BudgetDriftResponse;
import com.fintrack.auth.security.CustomUserDetails;
import com.fintrack.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import org.springframework.beans.factory.annotation.Value;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/analytics/budgets")
@RequiredArgsConstructor
public class BudgetAnalyticsController {

    private final RestTemplate restTemplate;

    @Value("${fintrack.api.base-url:http://localhost:8080}")
    private String baseUrl;

    @GetMapping("/{id}/drift")
    public ResponseEntity<ApiResponse<BudgetDriftResponse>> getBudgetDrift(
            @PathVariable UUID id,
            Authentication authentication) {

        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();

        // Fetch basic budget info
        String budgetUrl = baseUrl + "/api/v1/budgets/" + id;
        ResponseEntity<Map<String, Object>> budgetResponse;
        try {
            budgetResponse = restTemplate.exchange(
                    budgetUrl,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<Map<String, Object>>() {}
            );
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }

        Map<String, Object> budgetWrapper = budgetResponse.getBody();
        if (budgetWrapper == null || budgetWrapper.get("data") == null) {
            return ResponseEntity.notFound().build();
        }
        
        Map<String, Object> budgetData = (Map<String, Object>) budgetWrapper.get("data");
        String budgetName = (String) budgetData.get("name");
        LocalDate startDate = LocalDate.parse((String) budgetData.get("startDate"));
        LocalDate endDate = LocalDate.parse((String) budgetData.get("endDate"));

        // Fetch drift info from the new internal endpoint in budget module
        String driftUrl = baseUrl + "/api/v1/budgets/internal/" + id + "/daily-actuals";
        ResponseEntity<List<Map<String, Object>>> driftResponse = restTemplate.exchange(
                driftUrl,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<Map<String, Object>>>() {}
        );
        
        List<Map<String, Object>> rawActuals = driftResponse.getBody();
        if (rawActuals == null) rawActuals = new ArrayList<>();

        // Group by Date to consolidate all categories
        Map<LocalDate, List<Map<String, Object>>> byDate = rawActuals.stream()
                .collect(Collectors.groupingBy(a -> LocalDate.parse((String) a.get("date"))));

        List<BudgetDriftResponse.DataPoint> dataPoints = new ArrayList<>();
        
        LocalDate currentDate = startDate;
        while (!currentDate.isAfter(endDate) && !currentDate.isAfter(LocalDate.now())) {
            List<Map<String, Object>> actualsOnDate = byDate.get(currentDate);
            
            BigDecimal plannedSum = BigDecimal.ZERO;
            BigDecimal actualSum = BigDecimal.ZERO;
            
            if (actualsOnDate != null) {
                for (Map<String, Object> actual : actualsOnDate) {
                    plannedSum = plannedSum.add(new BigDecimal(String.valueOf(actual.get("runningPlanned"))));
                    actualSum = actualSum.add(new BigDecimal(String.valueOf(actual.get("cumulativeActual"))));
                }
            } else if (!dataPoints.isEmpty()) {
                // carry forward previous day's cumulative
                BudgetDriftResponse.DataPoint prev = dataPoints.get(dataPoints.size() - 1);
                plannedSum = prev.getCumulativePlanned(); // Might need to prorate here ideally, but using stored value
                actualSum = prev.getCumulativeActual();
            }

            dataPoints.add(BudgetDriftResponse.DataPoint.builder()
                    .date(currentDate)
                    .cumulativePlanned(plannedSum)
                    .cumulativeActual(actualSum)
                    .variance(plannedSum.subtract(actualSum))
                    .build());
            
            currentDate = currentDate.plusDays(1);
        }

        BudgetDriftResponse response = BudgetDriftResponse.builder()
                .budgetId(id)
                .budgetName(budgetName)
                .startDate(startDate)
                .endDate(endDate)
                .dataPoints(dataPoints)
                .build();

        return ResponseEntity.ok(ApiResponse.success(response, "Budget drift retrieved successfully"));
    }
}
