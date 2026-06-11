package com.khz.featureflagpoc.service;

import com.khz.featureflagpoc.service.checkout.Checkout;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// Pattern: strategy + router. This service depends on the Checkout interface
// and has no knowledge of feature flags. Variant selection lives in CheckoutRouter.
@Service
@RequiredArgsConstructor
public class CheckoutService {

    private final Checkout checkout;

    public String process(String user) {
        return checkout.process(user);
    }
}
