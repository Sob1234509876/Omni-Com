module oc.projects.oc.plugin.test {

    // The engine carries the plugin seam (OcEnginePlugin/OcEnginePlugins), the
    // content API types and the numeral vocabulary the content definitions use.
    requires oc.projects.oc.engine;
    requires oc.projects.oc.googology;
    requires static lombok;
}
