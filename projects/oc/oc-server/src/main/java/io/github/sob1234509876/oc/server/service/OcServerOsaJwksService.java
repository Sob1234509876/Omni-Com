package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.jsonwebtoken.security.Jwks;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.security.PublicKey;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Pulls the OSA JWKS document (/.well-known/jwks.json) and keeps the verifying public keys by kid.
// A miss on lookup triggers one refresh before failing, so OSA key rotations are picked up without
// a restart.
@Slf4j
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OcServerOsaJwksService implements InitializingBean {

    @NonNull
    private OcServerPropertyComponent ocServerPropertyComponent;

    @NonNull
    private Map<@NonNull String, @NonNull PublicKey> verifyingKeys = new ConcurrentHashMap<>();

    @Override
    public void afterPropertiesSet() {
        // Best effort, not a hard invariant: when OSA is down (or not yet serving) at boot the
        // server still comes up — every verification misses into getVerifyingKey, which
        // refreshes on demand once OSA answers. This also keeps the single-process dev launch
        // (oc-plugin-test's OcPluginDevServer) bootable: there the JWKS pull would target the
        // same process mid-refresh, where the serving thread cannot reach the not-yet-created
        // beans and the call would hang instead of fail.
        try {
            refresh();
        } catch (@NonNull RuntimeException e) {
            log.warn("OSA JWKS pull failed at startup; keys are fetched on the first "
                    + "verification attempt instead: {}", e.getMessage());
        }
    }

    public void refresh() {
        var uri = ocServerPropertyComponent.getOsaBaseUri() + OcServerPropertyComponent.JWKS_PATH;
        var json = new RestTemplate().getForObject(uri, String.class);

        if (json == null)
            throw new RuntimeException("Empty JWKS response from " + uri);

        var keys = new HashMap<String, PublicKey>();

        for (var jwk : Jwks.setParser().build()
                .parse(json)
                .getKeys()) {
            if (jwk.getId() != null && jwk.toKey() instanceof PublicKey publicKey)
                keys.put(jwk.getId(), publicKey);
        }

        verifyingKeys.clear();
        verifyingKeys.putAll(keys);
        log.info("Loaded {} OSA public key(s) from {}", keys.size(), uri);
    }

    @NonNull
    public PublicKey getVerifyingKey(@NonNull String kid) {
        var key = verifyingKeys.get(kid);

        if (key == null) {
            refresh();
            key = verifyingKeys.get(kid);
        }

        if (key == null)
            throw new RuntimeException("No OSA public key for kid " + kid);

        return key;
    }
}
