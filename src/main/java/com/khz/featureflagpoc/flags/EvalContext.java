package com.khz.featureflagpoc.flags;

import com.khz.featureflagpoc.model.User;
import java.util.Map;

public record EvalContext(String userId, Map<String, String> attributes) {

    public EvalContext {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
    }

    public static EvalContext anonymous() {
        return new EvalContext(null, Map.of());
    }

    public static EvalContext fromUser(User user) {
        if (user == null) {
            return anonymous();
        }
        return new EvalContext(user.id(), Map.of(
                "plan",    user.plan().name().toLowerCase(),
                "country", user.country()
        ));
    }
}
