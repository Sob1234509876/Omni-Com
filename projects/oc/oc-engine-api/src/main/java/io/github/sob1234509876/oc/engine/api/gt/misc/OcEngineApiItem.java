package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasIcon;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiTagContainer;

public interface OcEngineApiItem extends OcEngineApiTypeAncestor,
        OcEngineApiHasIcon,
        OcEngineApiTagContainer<OcEngineApiItemTag> {
}
