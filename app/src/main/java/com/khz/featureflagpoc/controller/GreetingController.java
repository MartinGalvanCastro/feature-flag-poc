package com.khz.featureflagpoc.controller;

import com.khz.featureflagpoc.service.GreetingService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class GreetingController {

    private final GreetingService service;

    @GetMapping("/greeting")
    public Map<String, String> greeting(@RequestHeader("x-user-id") String userId) {
        return Map.of("message", service.greet(userId));
    }
}
