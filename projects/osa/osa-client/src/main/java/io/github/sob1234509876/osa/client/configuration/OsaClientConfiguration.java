package io.github.sob1234509876.osa.client.configuration;

import io.github.sob1234509876.osa.client.OsaOperations;
import io.github.sob1234509876.osa.client.OsaTemplate;
import io.github.sob1234509876.osa.client.api.OsaLibraryProperty;
import io.github.sob1234509876.osa.client.component.OsaLibraryPropertyComponent;
import io.github.sob1234509876.osa.client.internal.CustomRestClient;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Wiring for the client library, in the {@code OsftpFtpConfiguration} shape: import the
 * property component, then expose a default {@link RestClient} and a default
 * {@link OsaTemplate} that consumers can replace bean by bean.
 */
@Slf4j
@Data
@NoArgsConstructor
@Configuration
@Import(OsaLibraryPropertyComponent.class)
public class OsaClientConfiguration {

    {
        log.info("Constructed {}", this);
    }

    /**
     * The HTTP stack of {@code OsaTemplate}: honors the property timeout, and sets the
     * baseUrl from the property as a courtesy for consumers that reuse the bean directly
     * (the template itself always assembles absolute URLs).
     *
     * @param property repository properties providing baseUri and timeout
     * @return the default {@code CustomRestClient}
     */
    @ConditionalOnMissingBean(RestClient.class)
    @Bean
    @NonNull
    public RestClient defaultOsaRestClient(@NonNull OsaLibraryProperty property) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(property.getTimeout());
        factory.setReadTimeout(property.getTimeout());
        return new CustomRestClient(RestClient.builder()
                .baseUrl(property.getBaseUri())
                .requestFactory(factory)
                .build());
    }

    /**
     * The default template; both arguments can be replaced by beans of the consumer's
     * own.
     *
     * @param client   HTTP stack to drive the requests with
     * @param property repository properties providing baseUri and timeout
     * @return the default {@code OsaTemplate}
     */
    @ConditionalOnMissingBean(OsaOperations.class)
    @Bean
    @NonNull
    public OsaTemplate defaultOsaTemplate(@NonNull RestClient client, @NonNull OsaLibraryProperty property) {
        return new OsaTemplate(client, property);
    }
}
