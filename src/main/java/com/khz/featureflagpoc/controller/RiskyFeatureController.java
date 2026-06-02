package com.khz.featureflagpoc.controller;

import com.khz.featureflagpoc.service.RiskyFeatureService;
import com.khz.featureflagpoc.service.RiskyFeatureService.RiskyFeatureBrokenException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class RiskyFeatureController {

    private final RiskyFeatureService service;

    @GetMapping("/risky-feature")
    public Map<String, String> risky(@RequestHeader("x-user-id") String userId) {
        return Map.of("result", service.execute(userId));
    }

    @ExceptionHandler(RiskyFeatureBrokenException.class)
    public ResponseEntity<Map<String, String>> handleBroken(RiskyFeatureBrokenException ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", ex.getMessage()));
    }
}
