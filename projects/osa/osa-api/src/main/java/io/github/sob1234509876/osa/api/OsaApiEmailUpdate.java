package io.github.sob1234509876.osa.api;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OsaApiEmailUpdate {

    @NonNull
    private String oldPassword;

    @Nullable
    private String email;

}
