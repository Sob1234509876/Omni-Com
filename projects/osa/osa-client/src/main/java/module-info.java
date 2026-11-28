/**
 * The Java client library of the Omni Spring Authorization Server (osa family): a
 * stateful {@code OsaTemplate} over spring-web's RestClient that talks the server's
 * form/multipart-only contract and carries the JWT between requests.
 */
module osl.projects.osa.client {
    requires transitive osl.projects.osa.api;
    requires spring.web;
    requires spring.core;
    requires spring.beans;
    requires spring.context;
    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires org.jetbrains.annotations;
    requires org.slf4j;
    requires static lombok;

    exports io.github.sob1234509876.osa.client;
    exports io.github.sob1234509876.osa.client.api;
    exports io.github.sob1234509876.osa.client.component;
    exports io.github.sob1234509876.osa.client.configuration;
    exports io.github.sob1234509876.osa.client.exception;
    exports io.github.sob1234509876.osa.client.internal;
}
