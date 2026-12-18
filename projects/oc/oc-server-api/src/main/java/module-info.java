module oc.projects.oc.server.api {
    requires spring.data.commons;
    // Real requires (not `requires static`): @JsonValue/@JsonCreator are RUNTIME-retention
    // annotations read reflectively by the ObjectMapper on the deserializing side; a static
    // requires would hide them from that reflection at run time.
    requires com.fasterxml.jackson.annotation;
    requires static lombok;
    requires org.jetbrains.annotations;

    exports io.github.sob1234509876.oc.server.api.player;
    exports io.github.sob1234509876.oc.server.api.world;
    exports io.github.sob1234509876.oc.server.api.entity;
    exports io.github.sob1234509876.oc.server.api.command;
    exports io.github.sob1234509876.oc.server.api.instruction;
    exports io.github.sob1234509876.oc.server.api.registry;
}
