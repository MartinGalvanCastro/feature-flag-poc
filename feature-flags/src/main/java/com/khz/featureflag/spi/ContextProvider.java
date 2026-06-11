package com.khz.featureflag.spi;

/**
 * Inversion seam between the library and its host application.
 *
 * <p>The static {@link com.khz.featureflag.Flags} facade evaluates flags against the
 * <em>ambient</em> context (e.g. the current request's user). Rather than depend on any
 * application-specific request/user mechanism, the library asks a {@code ContextProvider}.
 * The host application supplies an implementation (typically request-scoped); when none is
 * provided, the auto-configuration falls back to an anonymous provider.
 */
@FunctionalInterface
public interface ContextProvider {

    EvalContext currentContext();
}
