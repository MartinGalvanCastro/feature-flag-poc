package com.khz.featureflagpoc.flags;

import com.khz.featureflagpoc.model.User;
import com.khz.featureflagpoc.web.CurrentUserHolder;

public final class Flags {

    private static volatile FeatureFlags instance;
    private static volatile CurrentUserHolder userHolder;

    private Flags() {}

    static void initialize(FeatureFlags impl, CurrentUserHolder holder) {
        instance = impl;
        userHolder = holder;
    }

    public static boolean isEnabled(String key) {
        return instance().isEnabled(key, currentContext());
    }

    public static String variant(String key, String defaultValue) {
        return instance().variant(key, defaultValue, currentContext());
    }

    private static FeatureFlags instance() {
        FeatureFlags impl = instance;
        if (impl == null) {
            throw new IllegalStateException(
                    "Flags accessed before Spring initialised the FeatureFlags bean");
        }
        return impl;
    }

    private static EvalContext currentContext() {
        CurrentUserHolder holder = userHolder;
        User user = holder == null ? null : safeCurrentUser(holder);
        return EvalContext.fromUser(user);
    }

    private static User safeCurrentUser(CurrentUserHolder holder) {
        try {
            return holder.get();
        } catch (Exception e) {
            return null;
        }
    }
}
