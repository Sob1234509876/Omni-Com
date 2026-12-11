package io.github.sob1234509876.osa.api;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OsaApiPasswordUpdate {

    @NonNull
    private String oldPassword;

    @NonNull
    private String newPassword;

}
