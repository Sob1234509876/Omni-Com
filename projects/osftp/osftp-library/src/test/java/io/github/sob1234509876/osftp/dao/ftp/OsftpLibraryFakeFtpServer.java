package io.github.sob1234509876.osftp.dao.ftp;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// A minimal FTP server on an ephemeral loopback port, just enough for FtpTemplate: a flat in-memory file
// tree, passive data connections and a deliberate pause before every control reply. The pause widens the
// gap between a command and its reply, so callers sharing the control connection without synchronisation
// interleave their command/reply pairs on every run instead of only sometimes.
final class OsftpLibraryFakeFtpServer implements AutoCloseable {

    // How long a passive listener waits for the client's data connection before giving up
    private static final int ACCEPT_TIMEOUT = 10_000;

    private final long replyDelayMillis;
    private final ServerSocket control;
    private final ExecutorService pool = Executors.newCachedThreadPool(task -> {
        var thread = new Thread(task, "fake-ftp");
        thread.setDaemon(true);
        return thread;
    });
    private final Set<Socket> sessions = ConcurrentHashMap.newKeySet();
    private final ConcurrentMap<String, byte[]> files = new ConcurrentHashMap<>();

    OsftpLibraryFakeFtpServer(long replyDelayMillis) throws IOException {
        this.replyDelayMillis = replyDelayMillis;
        // Bound to the IPv4 loopback explicitly: the PASV reply advertises 127.0.0.1, and FTPClient refuses a
        // data connection whose peer differs from the address its control connection went to
        control = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        pool.submit(this::accept);
    }

    int port() {
        return control.getLocalPort();
    }

    @Override
    public void close() throws Exception {
        control.close();
        dropSessions();
        pool.shutdownNow();
        pool.awaitTermination(10, TimeUnit.SECONDS);
    }

    // Closes every control connection without a word, the way a restarted or idle-timing-out server does
    void dropSessions() {
        for (var session : sessions)
            try {
                session.close();
            } catch (IOException ignored) {
                // already gone
            }
    }

    private void accept() {
        while (!control.isClosed()) {
            try {
                var session = control.accept();
                sessions.add(session);
                pool.submit(() -> serve(session));
            } catch (IOException e) {
                // the listening socket is closed: the server is shutting down
                return;
            }
        }
    }

    // One control connection, one command/reply pair at a time, exactly what the server expects of a client
    private void serve(Socket session) {
        try (session; var reader = new BufferedReader(new InputStreamReader(session.getInputStream(), StandardCharsets.ISO_8859_1));
             var writer = new BufferedWriter(new OutputStreamWriter(session.getOutputStream(), StandardCharsets.ISO_8859_1))) {
            ServerSocket data = null;
            reply(writer, "220 fake FTP ready");

            String line;
            while ((line = reader.readLine()) != null) {
                var space = line.indexOf(' ');
                var verb = (space < 0 ? line : line.substring(0, space)).toUpperCase(Locale.ROOT);
                var argument = space < 0 ? "" : line.substring(space + 1);

                switch (verb) {
                    case "USER" -> reply(writer, "331 password required");
                    case "PASS" -> reply(writer, "230 logged in");
                    case "TYPE" -> reply(writer, "200 type set");
                    case "SYST" -> reply(writer, "215 UNIX Type: L8");
                    case "NOOP" -> reply(writer, "200 NOOP ok");
                    case "CWD" -> reply(writer, "250 Directory changed to " + argument);
                    case "MKD" -> reply(writer, "257 directory created");
                    case "PASV" -> {
                        // A listener nobody used (the client asked twice without transferring) is dropped
                        if (data != null)
                            data.close();
                        data = new ServerSocket(0, 1, control.getInetAddress());
                        data.setSoTimeout(ACCEPT_TIMEOUT);
                        var port = data.getLocalPort();
                        reply(writer, "227 Entering Passive Mode (127,0,0,1," + (port >> 8) + "," + (port & 0xFF) + ")");
                    }
                    case "LIST" -> download(writer, data, listing(argument));
                    case "RETR" -> {
                        var content = files.get(argument);
                        if (content == null) {
                            data.close();
                            reply(writer, "550 file not found");
                        } else
                            download(writer, data, content);
                    }
                    case "STOR" -> upload(writer, data, argument);
                    case "APPE" -> upload(writer, data, argument);
                    case "DELE" -> {
                        files.remove(argument);
                        reply(writer, "250 file deleted");
                    }
                    case "QUIT" -> {
                        reply(writer, "221 bye");
                        return;
                    }
                    default -> reply(writer, "502 command not implemented: " + verb);
                }
            }
        } catch (IOException e) {
            // the client went away mid-command: there is nobody left to answer
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            sessions.remove(session);
        }
    }

    private void reply(BufferedWriter writer, String line) throws IOException, InterruptedException {
        Thread.sleep(replyDelayMillis);
        writer.write(line);
        writer.write("\r\n");
        writer.flush();
    }

    // One server to client transfer: 150, the payload on the passive socket, then 226
    private void download(BufferedWriter writer, ServerSocket data, byte[] payload) throws IOException, InterruptedException {
        reply(writer, "150 opening data connection");
        try (var peer = data.accept()) {
            peer.getOutputStream().write(payload);
        } finally {
            data.close();
        }
        reply(writer, "226 transfer complete");
    }

    // One client to server transfer: the client closes its side when it is done, which ends the read
    private void upload(BufferedWriter writer, ServerSocket data, String path) throws IOException, InterruptedException {
        reply(writer, "150 ok to send data");
        try (var peer = data.accept(); var input = peer.getInputStream()) {
            files.put(path, input.readAllBytes());
        } finally {
            data.close();
        }
        reply(writer, "226 transfer complete");
    }

    // A UNIX ls -l style listing of the files directly under the directory, the layout FTPClient parses
    private byte[] listing(String directory) {
        var prefix = directory.endsWith("/") ? directory : directory + "/";
        var names = new ArrayList<String>();
        for (var path : files.keySet())
            if (path.startsWith(prefix) && !path.substring(prefix.length()).contains("/"))
                names.add(path.substring(prefix.length()));
        names.sort(null);

        var listing = new StringBuilder();
        for (var name : names)
            listing.append(String.format(Locale.ROOT, "-rw-r--r--    1 owner group %8d Jan 01 00:00 %s\r\n",
                    files.get(prefix + name).length, name));
        return listing.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

}
