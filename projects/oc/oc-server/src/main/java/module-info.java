module oc.projects.oc.server {
    requires spring.context;
    requires spring.boot.autoconfigure;
    requires spring.boot;
    requires spring.security.config;
    requires spring.security.web;
    requires static lombok;
    requires org.jetbrains.annotations;

    requires spring.security.core;
    requires spring.data.commons;
    requires spring.data.mongodb;
    requires org.mongodb.driver.sync.client;
    requires spring.web;
    requires spring.core;
    requires spring.beans;
    requires spring.webmvc;
    requires spring.websocket;
    requires transitive oc.projects.oc.server.api;
    requires transitive oc.projects.oc.engine;
    // The JWT filter authenticates into OSA's shared lightweight OsaApiUser principal; the
    // player-side OcServerApiPlayer extension stays in oc-server-api.
    requires osl.projects.osa.api;
    // The order queue face exposes the current order and progress as Occ observable values (the
    // order frame service calls get() on them), so the collection library must be readable here.
    requires oc.projects.oc.collection.library;
    // The engine pulls the exact quantity type (OcGggIntegerNumber) in non transitively, so the
    // server declares it itself: command translation parses amounts into OcGggBigIntegerNumber
    // and the DTO conversion renders quantities as decimal strings.
    requires oc.projects.oc.googology;
    requires osl.projects.osftp.library;
    requires jjwt.api;
    requires org.slf4j;
    requires com.fasterxml.jackson.databind;
    requires org.apache.tomcat.embed.core;

    exports io.github.sob1234509876.oc.server;
    exports io.github.sob1234509876.oc.server.annotation;
    exports io.github.sob1234509876.oc.server.component;
    exports io.github.sob1234509876.oc.server.configuration;
    exports io.github.sob1234509876.oc.server.controller;
    exports io.github.sob1234509876.oc.server.dao.ftp;
    exports io.github.sob1234509876.oc.server.dao.mongo;
    exports io.github.sob1234509876.oc.server.security;
    exports io.github.sob1234509876.oc.server.security.filter;
    exports io.github.sob1234509876.oc.server.service;
}
