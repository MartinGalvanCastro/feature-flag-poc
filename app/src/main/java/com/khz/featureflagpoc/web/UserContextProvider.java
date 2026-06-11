package com.khz.featureflagpoc.web;

import com.khz.featureflag.spi.ContextProvider;
import com.khz.featureflag.spi.EvalContext;
import com.khz.featureflagpoc.model.User;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Application-side implementation of the library's {@link ContextProvider} SPI.
 *
 * <p>This is the inversion point: the feature-flag library knows nothing about our
 * {@code User} model: it only asks for an {@link EvalContext}. Here we translate the
 * request-scoped current user into targeting attributes (plan, country). Because this is a
 * Spring {@code @Component}, the library's auto-configuration sees it via
 * {@code @ConditionalOnMissingBean} and skips its anonymous fallback.
 */
@Component
@RequiredArgsConstructor
public class UserContextProvider implements ContextProvider {

    private final CurrentUserHolder holder;

    @Override
    public EvalContext currentContext() {
        return fromUser(holder.get());
    }

    /** Shared mapping used both for the ambient context and explicit Pattern-3 lookups. */
    public static EvalContext fromUser(User user) {
        if (user == null) {
            return EvalContext.anonymous();
        }
        return EvalContext.of(user.id(), Map.of(
                "plan",    user.plan().name().toLowerCase(),
                "country", user.country()
        ));
    }
}
