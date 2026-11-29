module oc.projects.oc.googology {

    // Compile-time only: Lombok generates the boilerplate on the annotation processor path and is never
    // packaged, so the generated classes reference no Lombok type at runtime. The static keyword matches
    // the compileOnly dependency and the oc-collection-library module does the same.
    requires static lombok;

    // The nullable side of the module's nullability convention (CODE STYLE section 4): JetBrains
    // org.jetbrains.annotations.Nullable travels on the exported signatures, so the annotations module is
    // wired as an api dependency and required here exactly like oc-collection-library does it.
    requires org.jetbrains.annotations;

    exports io.github.sob1234509876.oc.googology;
    exports io.github.sob1234509876.oc.googology.abstractordinal;
    exports io.github.sob1234509876.oc.googology.bms;
    exports io.github.sob1234509876.oc.googology.cardinalregister;
    exports io.github.sob1234509876.oc.googology.inaccessible;
}
