package io.github.sob1234509876.oc.server.api.entity;

// Marker for the by-id instance view: GET /public/oc/entity resolves the shared id space
// across entities and buildings, and the response serializes whichever concrete payload the
// id resolves to (the building payload carries width/height; the client's ingest routes rows
// by that presence). Exists so the read surface can stay typed without coupling the two DTOs
// (the building DTO is also the Mongo document — changing its hierarchy touches persistence).
public interface OcInstanceView {
}
