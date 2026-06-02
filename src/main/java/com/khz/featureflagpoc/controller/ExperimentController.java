package com.khz.featureflagpoc.controller;

import com.khz.featureflagpoc.service.ExperimentService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ExperimentController {

    private final ExperimentService service;

    @GetMapping("/experiment")
    public Map<String, String> experiment(@RequestHeader("x-user-id") String userId) {
        return Map.of("variant", service.assignVariant(userId));
    }
}
