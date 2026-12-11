package io.github.sob1234509876.osa.api;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.Nullable;

// Both fields are nullable (null = clear), so @RequiredArgsConstructor would collide with
// @NoArgsConstructor -- the pair-only style stops at @Data @NoArgsConstructor here.
@Data
@NoArgsConstructor
public class OsaApiDetailsUpdate {

    @Nullable
    private String gender;

    @Nullable
    private String birthday;

}
