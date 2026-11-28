package io.github.sob1234509876.oc.client.configuration;

import io.github.sob1234509876.oc.client.OcTemplate;
import io.github.sob1234509876.oc.client.api.OcLibraryProperty;
import io.github.sob1234509876.oc.client.component.OcLibraryPropertyComponent;
import io.github.sob1234509876.oc.client.eventbus.OcTemplateEventBus;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

/**
 * Wiring of the OC client beans, osftp-library style: every bean is guarded by
 * {@code @ConditionalOnMissingBean} so host applications can override the {@link RestClient}
 * (e.g. with shared interceptors or a proxy setup), the {@link OcTemplate} itself, or the
 * event bus. Import this configuration from the host application; the property component
 * comes along with it.
 */
@Slf4j
@Data
@NoArgsConstructor
@Configuration
@Import(OcLibraryPropertyComponent.class)
public class OcClientConfiguration {

    {
        log.info("Constructed {}", this);
    }

    @ConditionalOnMissingBean(RestClient.class)
    @Bean
    @NonNull
    public RestClient defaultRestClient(@NonNull OcLibraryProperty ocLibraryProperty) {
        return RestClient.builder()
                .baseUrl(ocLibraryProperty.getBaseUri())
                .build();
    }

    @ConditionalOnMissingBean(OcTemplate.class)
    @Bean
    @NonNull
    public OcTemplate defaultOcTemplate(@NonNull RestClient restClient, @NonNull OcLibraryProperty ocLibraryProperty) {
        return new OcTemplate(restClient, ocLibraryProperty);
    }

    @ConditionalOnMissingBean(OcTemplateEventBus.class)
    @Bean
    @NonNull
    public OcTemplateEventBus defaultOcTemplateEventBus(@NonNull OcLibraryProperty ocLibraryProperty) {
        return new OcTemplateEventBus(ocLibraryProperty);
    }

}
