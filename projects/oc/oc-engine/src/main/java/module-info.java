module oc.projects.oc.engine {

    // The API contract travels to every consumer, so transitive: oc-server constructs tasks and
    // instructions with API types without declaring the api module itself.
    requires transitive oc.projects.oc.engine.api;
    requires oc.projects.oc.collection.library;
    requires oc.projects.oc.googology;

    // The plugin facade's install() takes a ConfigurableApplicationContext, so the Spring context
    // types travel to every consumer of the facade (transitive), matching the api dependency in
    // the build script. spring-context 6.2.x ships as an automatic module (Automatic-Module-Name
    // in the manifest, no module-info descriptor), so the requirement names spring.context — the
    // same convention the osa-client module uses.
    requires transitive spring.context;

    // Compile-time only: Lombok generates the boilerplate on the annotation processor path and is
    // never packaged, so the generated classes reference no Lombok type at runtime.
    requires static lombok;
    requires org.jetbrains.annotations;

    // The root implementation package holds the engine, the map/dimension/chunk POJOs, the
    // instance factory oc-server uses to materialise types into the world and the plugin seam
    // (OcEnginePlugin/OcEnginePlugins) content jars are built on.
    exports io.github.sob1234509876.oc.engine;
    exports io.github.sob1234509876.oc.engine.gt;
    exports io.github.sob1234509876.oc.engine.gt.logistic;
    exports io.github.sob1234509876.oc.engine.gt.production;
    exports io.github.sob1234509876.oc.engine.gt.team;
    exports io.github.sob1234509876.oc.engine.gt.turret;
    exports io.github.sob1234509876.oc.engine.instruction;
    exports io.github.sob1234509876.oc.engine.order;
    exports io.github.sob1234509876.oc.engine.render;
    exports io.github.sob1234509876.oc.engine.sim;
    exports io.github.sob1234509876.oc.engine.task;
}
