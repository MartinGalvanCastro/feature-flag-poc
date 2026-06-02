package com.khz.featureflagpoc.controller;

import com.khz.featureflagpoc.service.CheckoutService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CheckoutController {

    private final CheckoutService service;

    @GetMapping("/checkout")
    public Map<String, String> checkout(@RequestHeader("x-user-id") String userId) {
        return Map.of("result", service.process(userId));
    }
}
