package com.khz.featureflagpoc.service.checkout;

import org.springframework.stereotype.Component;

@Component("newCheckout")
class NewCheckout implements Checkout {

    @Override
    public String process(String user) {
        return "new checkout (v2) completed for " + user;
    }
}
