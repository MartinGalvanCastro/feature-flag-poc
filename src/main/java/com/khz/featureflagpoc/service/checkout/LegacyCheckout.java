package com.khz.featureflagpoc.service.checkout;

import org.springframework.stereotype.Component;

@Component("legacyCheckout")
class LegacyCheckout implements Checkout {

    @Override
    public String process(String user) {
        return "legacy checkout completed for " + user;
    }
}
