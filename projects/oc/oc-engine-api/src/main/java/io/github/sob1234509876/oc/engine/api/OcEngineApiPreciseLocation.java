package io.github.sob1234509876.oc.engine.api;

import lombok.NonNull;

public interface OcEngineApiPreciseLocation {

    @NonNull
    OcEngineApiDimension getDimension();

    double getX();

    double getY();

}
