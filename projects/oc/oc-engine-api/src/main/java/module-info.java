module oc.projects.oc.engine.api {
    requires oc.projects.oc.collection.library;
    requires static lombok;
    requires org.jetbrains.annotations;
    requires oc.projects.oc.googology;

    // Every package the API ships: M2a only exported instruction, which made the other 47
    // files invisible to consumers outside the module. The full export list is the fix.
    exports io.github.sob1234509876.oc.engine.api;
    exports io.github.sob1234509876.oc.engine.api.ancestor;
    exports io.github.sob1234509876.oc.engine.api.i18n;
    exports io.github.sob1234509876.oc.engine.api.gt;
    exports io.github.sob1234509876.oc.engine.api.gt.logistic;
    exports io.github.sob1234509876.oc.engine.api.gt.production;
    exports io.github.sob1234509876.oc.engine.api.gt.turret;
    exports io.github.sob1234509876.oc.engine.api.instruction;
    exports io.github.sob1234509876.oc.engine.api.order;
    exports io.github.sob1234509876.oc.engine.api.render;
    exports io.github.sob1234509876.oc.engine.api.task;
    exports io.github.sob1234509876.oc.engine.api.gt.misc;
    exports io.github.sob1234509876.oc.engine.api.gt.team;
    exports io.github.sob1234509876.oc.engine.api.common.container;
    exports io.github.sob1234509876.oc.engine.api.common.field;
}
