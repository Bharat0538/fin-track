package com.fintrack.personal.controller;

import com.fintrack.personal.entity.RecurringPattern;
import com.fintrack.personal.repository.RecurringPatternRepository;
import com.fintrack.personal.service.RecurringSpendDetectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/personal/users/{userId}/recurring-patterns")
@RequiredArgsConstructor
public class RecurringPatternController {

    private final RecurringSpendDetectionService recurringSpendDetectionService;
    private final RecurringPatternRepository recurringPatternRepository;

    @PostMapping("/detect")
    public ResponseEntity<Void> triggerDetection(@PathVariable String userId) {
        recurringSpendDetectionService.detectForUser(userId);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    public ResponseEntity<List<RecurringPattern>> getPatterns(@PathVariable String userId) {
        return ResponseEntity.ok(recurringPatternRepository.findByUserIdAndIsActiveTrue(UUID.fromString(userId)));
    }
}
