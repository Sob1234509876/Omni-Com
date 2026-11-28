package io.github.sob1234509876.osa.client;

import io.github.sob1234509876.osa.client.component.OsaLibraryPropertyComponent;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

// Stub layer for the template tests: binds spring-test's MockRestServiceServer to a
// plain RestClient.Builder, so every test drives the real form/multipart encoding and
// the real error contract against scripted responses. The property stays at its defaults
// (baseUri http://localhost:8080), which pins the default configuration too.
final class MockServerRestClientBuilder {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final OsaLibraryPropertyComponent property = new OsaLibraryPropertyComponent();

    OsaTemplate template() {
        return new OsaTemplate(builder.build(), property);
    }

    MockRestServiceServer server() {
        return server;
    }
}
