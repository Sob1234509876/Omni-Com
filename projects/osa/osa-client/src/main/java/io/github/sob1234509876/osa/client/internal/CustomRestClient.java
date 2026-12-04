package io.github.sob1234509876.osa.client.internal;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.RestClient;

// The CustomFtpClient role of this library: the overridable default for the
// @ConditionalOnMissingBean(RestClient.class) bean. FTPClient is a concrete class, so
// CustomFtpClient simply extends it; RestClient is an interface whose default
// implementation is hidden inside spring-web, so the closest natural analog is a shell
// that delegates every call to one instance and gives subclasses a single place to
// intercept individual methods.

/**
 * The {@code CustomFtpClient} role of this library: the overridable default for the
 * {@code @ConditionalOnMissingBean(RestClient.class)} bean. {@code FTPClient} is a
 * concrete class, so {@code CustomFtpClient} simply extends it; {@code RestClient} is an
 * interface whose default implementation is hidden inside spring-web, so the closest
 * natural analog is a shell that delegates every call to one instance and gives
 * subclasses a single place to intercept individual methods.
 */
@RequiredArgsConstructor
public class CustomRestClient implements RestClient {

    /**
     * Client that receives every forwarded call; the generated constructor takes it (a shell around
     * a client the caller built -- baseUrl, request factory, converters), the hand-written no-arg
     * form wraps a fresh default client, {@code RestClient.create()}.
     */
    @NonNull
    private final RestClient delegate;

    /**
     * A shell around a fresh default client, {@code RestClient.create()}.
     */
    public CustomRestClient() {
        this(RestClient.create());
    }

    /** @see RestClient#method(HttpMethod) */
    @Override
    public RequestBodyUriSpec method(HttpMethod method) {
        return delegate.method(method);
    }

    /** @see RestClient#get() */
    @Override
    public RequestHeadersUriSpec<?> get() {
        return delegate.get();
    }

    /** @see RestClient#head() */
    @Override
    public RequestHeadersUriSpec<?> head() {
        return delegate.head();
    }

    /** @see RestClient#post() */
    @Override
    public RequestBodyUriSpec post() {
        return delegate.post();
    }

    /** @see RestClient#put() */
    @Override
    public RequestBodyUriSpec put() {
        return delegate.put();
    }

    /** @see RestClient#patch() */
    @Override
    public RequestBodyUriSpec patch() {
        return delegate.patch();
    }

    /** @see RestClient#delete() */
    @Override
    public RequestHeadersUriSpec<?> delete() {
        return delegate.delete();
    }

    /** @see RestClient#options() */
    @Override
    public RequestHeadersUriSpec<?> options() {
        return delegate.options();
    }

    /**
     * mutate() intentionally escapes the wrapper: the builder produces a plain
     * RestClient again, and re-wrapping an unknown client here would surprise the
     * caller who asked to mutate the underlying instance.
     *
     * @see RestClient#mutate()
     */
    @Override
    public Builder mutate() {
        return delegate.mutate();
    }
}
