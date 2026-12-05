module oc.projects.oc.plugin.test {

    // The engine carries the plugin seam (OcEnginePlugin/OcEnginePlugins), the content API
    // types and the numeral vocabulary the content definitions use.
    requires oc.projects.oc.engine;
    requires oc.projects.oc.googology;
    // The content graph touches Occ observable lists (item tags, tile tags, component
    // lists), so the collection library is a plain dependency of this module.
    requires oc.projects.oc.collection.library;
    // The render implementations annotate their nullable payload parameters.
    requires org.jetbrains.annotations;
    requires static lombok;
}
