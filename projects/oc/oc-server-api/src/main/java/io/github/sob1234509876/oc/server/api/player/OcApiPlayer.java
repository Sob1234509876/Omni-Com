package io.github.sob1234509876.oc.server.api.player;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

// A player of the game, keyed by the OSA user id. The OSA user is the identity source: the id
// is copied from the JWT subject and never minted here, so this class is only the game-side
// extension of that user, never a standalone identity.
@Data
@NoArgsConstructor
public class OcApiPlayer implements UserDetails {

    public static final String ID_FIELD = "id";
    public static final String JOIN_TIME_FIELD = "joinTime";
    public static final String CURRENT_DIMENSION_ID_FIELD = "currentDimensionId";

    // The OSA user id of the player.
    @Id
    private long id;
    private long joinTime;
    @Nullable
    private Long currentDimensionId;

    // The UserDetails contract exists so the merged security chain can flow this player as a
    // principal alongside OSA users. The username carries the OSA user id string (OSA logs in
    // by id, so the id is the lookup key on both sides); the rest is satisfied inertly -- the
    // password lives only on the OSA user and this extension holds no game-side roles.
    @Override
    public @NonNull String getUsername() {
        return String.valueOf(id);
    }

    @Override
    public @Nullable String getPassword() {
        return null;
    }

    @Override
    public @NonNull Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

}
