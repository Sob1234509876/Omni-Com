package io.github.sob1234509876.osftp.dao.ftp;

import io.github.sob1234509876.osftp.api.OsftpLibraryProperty;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.springframework.lang.Nullable;

import java.io.*;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.locks.ReentrantLock;

// Extremely inefficient
// Thread safe by serialisation: one FTPClient is one control connection, and a control connection carries
// exactly one command/reply pair at a time. Every public method holds the lock for its whole body, so
// requests arriving together (the avatar, the bio and the background of one profile page) take turns
// instead of reading each other's replies.
@Slf4j
@Getter
@ToString
@NoArgsConstructor
@RequiredArgsConstructor
public class FtpTemplate implements FtpOperations {

    private static final Timer HEARTBEAT = new Timer(true);

    @NonNull
    private FTPClient client;

    @NonNull
    private OsftpLibraryProperty config;

    // volatile only for the heartbeat's unlocked probe, which uses it to skip the lock while disconnected;
    // every write, and every decision that matters, is made while holding the lock
    private volatile boolean connected;

    // Guards client and connected. Reentrant on purpose: the byte[] overloads call through to the stream
    // overloads and getFile lists through listFiles, all on the calling thread.
    @ToString.Exclude
    @Getter(AccessLevel.NONE)
    private final ReentrantLock lock = new ReentrantLock();

    private final TimerTask heartbeatTask = new TimerTask() {
        @Override
        public void run() {

            if (!connected)
                return;

            // A request owns the connection right now: drop this beat instead of queueing behind the
            // request, a NOOP landing inside the request that comes next is what corrupts the reply stream
            if (!lock.tryLock())
                return;

            try {
                // Re-checked under the lock: the request that has just released it may have reset the connection
                if (!connected)
                    return;

                client.noop();
                log.info("Beep");
            } catch (@NonNull Throwable t) {
                // The connection is already broken, so QUIT would only sit out the read timeout: close outright
                forceDisconnect();
                log.warn("Heartbeat failed", t);
            } finally {
                lock.unlock();
            }
        }
    };

    {
        log.info("Constructed {}", this);
    }

    // Make sure to make directories before invoking some methods, it is best to invoke this method at the start of FTP
    // service bean initializing phase (I guess, because it is quite inefficient, O(n) operation, not O(1)).
    @SneakyThrows
    @Override
    public void makeDirectories(@NonNull String path) {
        lock.lock();
        try {
            connect();
            client.changeWorkingDirectory("/");
            for (var s : new FtpPath(path).getDir()) {
                client.makeDirectory(s);
                client.changeWorkingDirectory(s);
            }
        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @SneakyThrows
    @Override
    public void createFile(@NonNull String path) {
        lock.lock();
        try {
            connect();
            client.changeWorkingDirectory("/");

            client.storeFile(path, InputStream.nullInputStream());
        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @SneakyThrows
    @Override
    public byte @NonNull [] readFile(@NonNull String path) {
        lock.lock();
        try {
            connect();
            var buffer = new ByteArrayOutputStream();
            readFile(path, buffer);
            return buffer.toByteArray();
        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @SneakyThrows
    @Override
    public void readFile(@NonNull String path, @NonNull OutputStream os) {
        lock.lock();
        try {
            connect();
            client.changeWorkingDirectory("/");

            client.retrieveFile(path, os);
        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @SneakyThrows
    @Override
    public @NonNull FTPFile @NonNull [] listFiles(@NonNull String path) {
        lock.lock();
        try {
            connect();
            client.changeWorkingDirectory("/");
            return client.listFiles(path);
        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @SneakyThrows
    @Override
    public void writeFile(@NonNull String path, byte @NonNull [] data) {
        lock.lock();
        try {
            connect();
            writeFile(path, new ByteArrayInputStream(data));
        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @SneakyThrows
    @Override
    public void writeFile(@NonNull String path, @NonNull InputStream is) {
        lock.lock();
        try {
            connect();
            client.changeWorkingDirectory("/");

            client.storeFile(path, is);

        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @SneakyThrows
    @Override
    public void appendFile(@NonNull String path, byte @NonNull [] data) {
        lock.lock();
        try {
            connect();
            appendFile(path, new ByteArrayInputStream(data));
        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @SneakyThrows
    @Override
    public void appendFile(@NonNull String path, @NonNull InputStream is) {
        lock.lock();
        try {
            connect();
            client.changeWorkingDirectory("/");

            client.appendFile(path, is);
        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @SneakyThrows
    @Override
    public void deleteFile(@NonNull String path) {
        lock.lock();
        try {
            connect();
            client.changeWorkingDirectory("/");
            client.deleteFile(path);
        } catch (@NonNull Throwable t) {
            disconnect();
            throw new RuntimeException(t);
        } finally {
            lock.unlock();
        }
    }

    @Nullable
    @Override
    public FTPFile getFile(@NonNull String path) {
        lock.lock();
        try {
            var fp = new FtpPath(path);
            var dir = fp.getDir();
            if (dir.isEmpty())
                return null;
            var name = dir.get(dir.size() - 1);
            fp.toParent();
            for (var f : listFiles(fp.toString()))
                if (f.getName().equals(name))
                    return f;
            return null;
        } finally {
            lock.unlock();
        }
    }

    // Waits for the lock like every other method: an operation in flight keeps the connection until it
    // returns, so cancel and QUIT never land in the middle of its command/reply exchange
    @Override
    public void destroy() throws Exception {
        lock.lock();
        try {
            heartbeatTask.cancel();
            disconnect();
        } finally {
            lock.unlock();
        }
    }

    // The lock covers connect(): the heartbeat is armed here too, and its first beat fires immediately
    @Override
    public void afterPropertiesSet() throws Exception {
        lock.lock();
        try {
            client.setDefaultTimeout(config.getTimeout());
            connect();
            HEARTBEAT.scheduleAtFixedRate(heartbeatTask, 0, config.getHeartbeat());
        } finally {
            lock.unlock();
        }
    }

    // Callers hold the lock, so the connected check and the reconnect are one atomic step: after a reset
    // the first caller to get the lock reconnects and the rest find connected already set
    private void connect() throws IOException {

        if (connected)
            return;

        try {
            client.connect(config.getHost(), config.getPort());
            client.login(config.getUsername(), config.getPassword());

            client.setFileType(FTP.BINARY_FILE_TYPE);

            if (config.isPassiveMode())
                client.enterLocalPassiveMode();

            client.sendNoOp();
        } catch (@NonNull Throwable t) {
            // The socket exists from the moment connect() returned. Left open it is silently replaced by
            // the next attempt inside the client, leaking a session the server keeps until its idle timeout
            forceDisconnect();
            throw t;
        }

        connected = true;
    }

    // QUIT is a courtesy and best effort: the connection is usually already dead here, and a rejected QUIT
    // must neither escape from the catch block that called this (it would replace the original failure)
    // nor leave connected up with the dead session still open
    private void disconnect() {
        if (!connected)
            return;

        try {
            client.logout();
        } catch (@NonNull Throwable t) {
            log.debug("FTP logout failed", t);
        } finally {
            forceDisconnect();
        }
    }

    // Closes the control connection without a QUIT and never throws, so it is safe inside catch blocks
    private void forceDisconnect() {
        connected = false;
        try {
            client.disconnect();
        } catch (@NonNull IOException ignored) {

        }
    }
}
