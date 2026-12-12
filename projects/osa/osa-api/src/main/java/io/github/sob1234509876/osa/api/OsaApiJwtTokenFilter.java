package io.github.sob1234509876.osa.api;

// The JWT token filter every server of this family runs in front of its security chain: the
// OSA, OC and OSC filters all implement it. Its job is identification, not behaviour: a context
// that hosts several servers at once (oc-plugin-test's single-process launch) treats all three
// as the same responsibility and keeps exactly one of them, and the servers' security
// configurations recognize each other's filter only through this type. Deliberately a bare
// marker: it extends no servlet type, because the api module carries no servlet dependency, and
// it declares no method, because the three filters share the responsibility but not the
// verification (OSA signs and verifies locally, OC and OSC verify through OSA's JWKS endpoint).
public interface OsaApiJwtTokenFilter {
}
