module oc.projects.oc.client {
    requires transitive oc.projects.oc.server.api;
    requires spring.web;
    requires spring.core;
    requires spring.beans;
    requires spring.context;
    requires spring.websocket;
    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires com.fasterxml.jackson.databind;
    requires org.slf4j;
    requires org.jetbrains.annotations;
    requires static lombok;

    exports io.github.sob1234509876.oc.client;
    exports io.github.sob1234509876.oc.client.api;
    exports io.github.sob1234509876.oc.client.component;
    exports io.github.sob1234509876.oc.client.configuration;
    exports io.github.sob1234509876.oc.client.eventbus;
    exports io.github.sob1234509876.oc.client.exception;
}
