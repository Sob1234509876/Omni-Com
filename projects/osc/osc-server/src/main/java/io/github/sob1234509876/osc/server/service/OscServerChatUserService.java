package io.github.sob1234509876.osc.server.service;

import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osc.api.social.OscApiChatUser;
import io.github.sob1234509876.osc.api.social.OscApiChatUserDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// The JWT filter only authenticates, so the OSC chat-user extension is resolved here:
// lazily registered on first sight of an OSA identity, then fetched from the database.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OscServerChatUserService {

    @NonNull
    private OscApiChatUserDao chatUserDao;

    public @NonNull OscApiChatUser currentChatUser(@NonNull OsaApiUser me) {
        var id = Long.parseLong(me.getUsername());

        var res = chatUserDao.findById(id);

        if (res.isEmpty()) {
            var newUser = new OscApiChatUser();

            newUser.setId(id);
            return chatUserDao.save(newUser);
        }

        return res.get();
    }

}
