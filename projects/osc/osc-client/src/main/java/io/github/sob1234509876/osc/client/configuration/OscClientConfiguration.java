package io.github.sob1234509876.osc.client.configuration;

import io.github.sob1234509876.osc.client.OscTemplate;
import io.github.sob1234509876.osc.client.api.OscLibraryProperty;
import io.github.sob1234509876.osc.client.component.OscLibraryPropertyComponent;
import io.github.sob1234509876.osc.client.eventbus.OscTemplateEventBus;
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
 * Wiring of the OSC client beans, osftp-library style: every bean is guarded by
 * {@code @ConditionalOnMissingBean} so host applications can override the {@link RestClient}
 * (e.g. with shared interceptors or a proxy setup), the {@link OscTemplate} itself, or the
 * event bus. Import this configuration from the host application; the property component
 * comes along with it.
 */
@Slf4j
@Data
@NoArgsConstructor
@Configuration
@Import(OscLibraryPropertyComponent.class)
public class OscClientConfiguration {

    {
        log.info("Constructed {}", this);
    }

    @ConditionalOnMissingBean(RestClient.class)
    @Bean
    @NonNull
    public RestClient defaultRestClient(@NonNull OscLibraryProperty oscLibraryProperty) {
        return RestClient.builder()
                .baseUrl(oscLibraryProperty.getBaseUri())
                .build();
    }

    @ConditionalOnMissingBean(OscTemplate.class)
    @Bean
    @NonNull
    public OscTemplate defaultOscTemplate(@NonNull RestClient restClient, @NonNull OscLibraryProperty oscLibraryProperty) {
        return new OscTemplate(restClient, oscLibraryProperty);
    }

    @ConditionalOnMissingBean(OscTemplateEventBus.class)
    @Bean
    @NonNull
    public OscTemplateEventBus defaultOscTemplateEventBus(@NonNull OscLibraryProperty oscLibraryProperty) {
        return new OscTemplateEventBus(oscLibraryProperty);
    }

}
