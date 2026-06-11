package com.khz.featureflagpoc.service;

import com.khz.featureflagpoc.flags.AppFlag;
import com.khz.featureflagpoc.service.checkout.Checkout;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

// Single place in the codebase that knows about the new-checkout flag.
// Consumers depend on the Checkout interface and never see FeatureFlags.
@Primary
@Component
public class CheckoutRouter implements Checkout {

    private final Checkout legacy;
    private final Checkout newCheckout;

    public CheckoutRouter(
            @Qualifier("legacyCheckout") Checkout legacy,
            @Qualifier("newCheckout") Checkout newCheckout) {
        this.legacy = legacy;
        this.newCheckout = newCheckout;
    }

    @Override
    public String process(String user) {
        Checkout target = AppFlag.NEW_CHECKOUT.isActive() ? newCheckout : legacy;
        return target.process(user);
    }
}
