package io.github.sob1234509876.oc.client;

import io.github.sob1234509876.oc.client.component.OcLibraryPropertyComponent;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

// Stub layer for the template tests: binds spring-test's MockRestServiceServer to a
// plain RestClient.Builder wired like OcClientConfiguration (baseUrl from the property), so
// every test drives the real form encoding and the real error contract against scripted
// responses. The property stays at its defaults (baseUri http://localhost:8082), which pins
// the default configuration too.
final class MockServerRestClientBuilder {

    private final OcLibraryPropertyComponent property = new OcLibraryPropertyComponent();

    private final RestClient.Builder builder = RestClient.builder().baseUrl(property.getBaseUri());

    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    OcTemplate template() {
        return new OcTemplate(builder.build(), property);
    }

    MockRestServiceServer server() {
        return server;
    }

}
