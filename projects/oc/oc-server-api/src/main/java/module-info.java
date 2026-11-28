module oc.projects.oc.server.api {
    requires spring.data.commons;
    requires static lombok;
    requires org.jetbrains.annotations;

    exports io.github.sob1234509876.oc.server.api.player;
    exports io.github.sob1234509876.oc.server.api.world;
    exports io.github.sob1234509876.oc.server.api.entity;
    exports io.github.sob1234509876.oc.server.api.command;
    exports io.github.sob1234509876.oc.server.api.instruction;
}
