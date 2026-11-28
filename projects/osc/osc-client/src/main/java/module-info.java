module osl.projects.osc.client {
    requires transitive osl.projects.osc.api;
    requires spring.web;
    requires spring.core;
    requires spring.beans;
    requires spring.context;
    requires spring.websocket;
    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires com.fasterxml.jackson.databind;
    requires com.fasterxml.jackson.datatype.jsr310;
    requires org.slf4j;
    requires org.jetbrains.annotations;
    requires static lombok;

    exports io.github.sob1234509876.osc.client;
    exports io.github.sob1234509876.osc.client.api;
    exports io.github.sob1234509876.osc.client.component;
    exports io.github.sob1234509876.osc.client.configuration;
    exports io.github.sob1234509876.osc.client.eventbus;
    exports io.github.sob1234509876.osc.client.exception;
}
