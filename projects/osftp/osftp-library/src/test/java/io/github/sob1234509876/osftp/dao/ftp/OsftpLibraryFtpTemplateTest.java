package io.github.sob1234509876.osftp.dao.ftp;

import io.github.sob1234509876.osftp.api.OsftpLibraryProperty;
import org.apache.commons.net.ftp.FTPClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.mockito.InOrder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// FtpTemplate thread safety. The first tests drive a mocked FTPClient and assert which thread may talk to
// it and when; the two real client tests run the actual FTPClient against an in-process server, one of
// them with the real heartbeat, which is where the production failure showed (a 250 to CWD read as a
// PASV reply).
class OsftpLibraryFtpTemplateTest {

    // Every wait in this class is bounded far above what a passing run needs: hitting the bound is a failure
    private static final long LIMIT = 20;
    private static final TimeUnit UNIT = TimeUnit.SECONDS;

    private static final int CALLERS = 4;
    private static final int ROUNDS = 8;

    @Test
    @DisplayName("concurrent requests: the second caller sends nothing to the client until the first is done")
    void secondCallerSendsNothingUntilTheFirstIsDone() throws Exception {
        var client = mock(FTPClient.class);
        var template = new FtpTemplate(client, property());
        var first = parkInsideFirstCommand(template, client);

        var second = caller("second", () -> {
            template.deleteFile("/second");
            return null;
        });
        second.thread().start();
        awaitParkedOnTemplateLock(second.thread());

        // The second caller is parked on the lock, so nothing of it reached the client yet: the one
        // connection and the one CWD belong to the first caller, and no file has been deleted
        verify(client, times(1)).connect(anyString(), anyInt());
        verify(client, times(1)).changeWorkingDirectory(anyString());
        verify(client, never()).deleteFile(anyString());

        first.release().countDown();
        await(first.caller());
        await(second);

        // Its turn came afterwards and it ran as a whole
        var order = inOrder(client);
        order.verify(client).deleteFile("/first");
        order.verify(client).changeWorkingDirectory("/");
        order.verify(client).deleteFile("/second");
        verify(client, times(2)).changeWorkingDirectory(anyString());
    }

    @Test
    @DisplayName("heartbeat: a beat is dropped, not queued, while a request holds the connection")
    void heartbeatIsDroppedWhileARequestHoldsTheConnection() throws Exception {
        var client = mock(FTPClient.class);
        var template = new FtpTemplate(client, property());
        var first = parkInsideFirstCommand(template, client);

        template.getHeartbeatTask().run();

        // The request still owns the connection, and the beat left it alone
        verify(client, never()).noop();
        verify(client, times(1)).changeWorkingDirectory(anyString());

        first.release().countDown();
        await(first.caller());
    }

    @Test
    @DisplayName("heartbeat: a beat sends NOOP when no request holds the connection, nothing while disconnected")
    void heartbeatNoopsWhenNoRequestHoldsTheConnection() throws Exception {
        var client = mock(FTPClient.class);
        var template = new FtpTemplate(client, property());

        template.getHeartbeatTask().run();
        verifyNoInteractions(client);

        template.deleteFile("/file");
        template.getHeartbeatTask().run();

        verify(client, times(1)).noop();
    }

    @Test
    @DisplayName("destroy waits for a request in flight: cancel and QUIT never land inside its commands")
    void destroyWaitsForARequestInFlight() throws Exception {
        var client = mock(FTPClient.class);
        var template = new FtpTemplate(client, property());
        var first = parkInsideFirstCommand(template, client);

        var destroying = caller("destroying", () -> {
            template.destroy();
            return null;
        });
        destroying.thread().start();
        awaitParkedOnTemplateLock(destroying.thread());

        verify(client, never()).logout();
        verify(client, never()).disconnect();

        first.release().countDown();
        await(first.caller());
        await(destroying);

        var order = inOrder(client);
        order.verify(client).deleteFile("/first");
        order.verify(client).logout();
        order.verify(client).disconnect();
    }

    @Test
    @DisplayName("after a failure the connection is reset, and concurrent callers reconnect it exactly once")
    void concurrentCallersReconnectExactlyOnceAfterAFailure() throws Exception {
        var client = mock(FTPClient.class);
        var template = new FtpTemplate(client, property());

        // The connection dies under the first request: the request fails and the session is torn down
        doThrow(new IOException("Connection reset")).when(client).changeWorkingDirectory(anyString());
        assertThrows(RuntimeException.class, () -> template.deleteFile("/file"));
        verify(client).logout();
        verify(client).disconnect();

        // The server is back
        doReturn(true).when(client).changeWorkingDirectory(anyString());
        var jobs = new ArrayList<Callable<Void>>();
        for (var i = 0; i < CALLERS; i++) {
            var path = "/file-" + i;
            jobs.add(() -> {
                template.deleteFile(path);
                return null;
            });
        }
        runTogether(jobs);

        // One initial connect plus one reconnect: whoever gets the lock first reconnects, the rest reuse it
        verify(client, times(2)).connect(anyString(), anyInt());
        verify(client, times(2)).login(any(), any());
        verify(client, times(CALLERS)).deleteFile(anyString());
    }

    @Test
    @DisplayName("a QUIT rejected by the dead connection neither replaces the failure nor keeps the session")
    void rejectedQuitNeitherMasksTheFailureNorKeepsTheSession() throws Exception {
        var client = mock(FTPClient.class);
        var template = new FtpTemplate(client, property());
        template.deleteFile("/file");

        // The connection dies, and QUIT cannot be delivered on it either
        doThrow(new IOException("Connection reset")).when(client).changeWorkingDirectory(anyString());
        doThrow(new IOException("Connection is not open")).when(client).logout();

        var failure = assertThrows(RuntimeException.class, () -> template.deleteFile("/file"));
        assertEquals("Connection reset", failure.getCause().getMessage());
        verify(client).disconnect();

        // So the next caller reconnects instead of reusing the dead session
        doReturn(true).when(client).changeWorkingDirectory(anyString());
        doReturn(true).when(client).logout();
        template.deleteFile("/file");
        verify(client, times(2)).connect(anyString(), anyInt());
    }

    @Test
    @DisplayName("a connect that fails halfway does not leave the socket it already opened behind")
    void failedConnectClosesTheSocketItOpened() throws Exception {
        var client = mock(FTPClient.class);
        var template = new FtpTemplate(client, property());
        doThrow(new IOException("Connection reset")).when(client).login(any(), any());

        assertThrows(RuntimeException.class, () -> template.deleteFile("/file"));
        verify(client).disconnect();
        verify(client, never()).logout();
    }

    @Test
    @Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    @DisplayName("real client, real heartbeat: concurrent requests never read each other's replies")
    void concurrentRequestsStayInStepOnARealServer() throws Exception {
        try (var server = new OsftpLibraryFakeFtpServer(2)) {
            var template = new FtpTemplate(new FTPClient(), property("127.0.0.1", server.port(), 5));
            template.afterPropertiesSet();
            try {
                template.makeDirectories("/profile");

                var jobs = new ArrayList<Callable<Void>>();
                for (var i = 0; i < CALLERS; i++) {
                    var path = "/profile/resource-" + i;
                    var payload = ("payload " + i).getBytes(StandardCharsets.UTF_8);
                    jobs.add(() -> {
                        for (var round = 0; round < ROUNDS; round++) {
                            template.writeFile(path, payload);
                            assertNotNull(template.getFile(path));
                            assertArrayEquals(payload, template.readFile(path));
                            template.deleteFile(path);
                            assertNull(template.getFile(path));
                        }
                        return null;
                    });
                }
                runTogether(jobs);
            } finally {
                template.destroy();
            }
        }
    }

    @Test
    @Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    @DisplayName("real client: a connection dropped by the server costs one failed request, the next one reconnects")
    void droppedConnectionCostsOneRequestThenReconnects() throws Exception {
        try (var server = new OsftpLibraryFakeFtpServer(2)) {
            var template = new FtpTemplate(new FTPClient(), property("127.0.0.1", server.port(), 3_600_000));
            template.afterPropertiesSet();
            try {
                var payload = "payload".getBytes(StandardCharsets.UTF_8);
                template.writeFile("/profile/bio", payload);

                server.dropSessions();

                // The request that trips over it fails and resets the session, QUIT and all
                assertThrows(RuntimeException.class, () -> template.readFile("/profile/bio"));
                assertArrayEquals(payload, template.readFile("/profile/bio"));
            } finally {
                template.destroy();
            }
        }
    }

    private static OsftpLibraryProperty property() {
        return property("ftp.example", 21, 3_600_000);
    }

    private static OsftpLibraryProperty property(String host, int port, int heartbeat) {
        var property = mock(OsftpLibraryProperty.class);
        when(property.getHost()).thenReturn(host);
        when(property.getPort()).thenReturn(port);
        when(property.getUsername()).thenReturn("osftp");
        when(property.getPassword()).thenReturn("secret");
        when(property.getTimeout()).thenReturn(5_000);
        when(property.getHeartbeat()).thenReturn(heartbeat);
        when(property.isPassiveMode()).thenReturn(true);
        return property;
    }

    // A caller thread plus its outcome, so a failure inside the caller fails the test with that failure
    private record Caller(Thread thread, FutureTask<Void> task) {
    }

    // A caller parked inside deleteFile while it holds the template lock, and the latch that lets it go on
    private record ParkedCaller(Caller caller, CountDownLatch release) {
    }

    private static Caller caller(String name, Callable<Void> operation) {
        var task = new FutureTask<>(operation);
        return new Caller(new Thread(task, name), task);
    }

    private static void await(Caller caller) throws Exception {
        caller.task().get(LIMIT, UNIT);
    }

    private static ParkedCaller parkInsideFirstCommand(FtpTemplate template, FTPClient client) throws Exception {
        var inside = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var commands = new AtomicInteger();
        // CWD / is the first FTP command of every request, right after connect()
        doAnswer(invocation -> {
            if (commands.incrementAndGet() == 1) {
                inside.countDown();
                if (!release.await(LIMIT, UNIT))
                    throw new IOException("the parked caller was never released");
            }
            return true;
        }).when(client).changeWorkingDirectory(anyString());

        var caller = caller("parked", () -> {
            template.deleteFile("/first");
            return null;
        });
        caller.thread().start();
        assertTrue(inside.await(LIMIT, UNIT), "the caller never reached the client");
        return new ParkedCaller(caller, release);
    }

    // Blocks until the thread is parked on the template's lock. Once a caller is parked there nothing of
    // it can reach the client before the lock holder returns, which is what the client assertions rely on.
    private static void awaitParkedOnTemplateLock(Thread thread) throws InterruptedException {
        var deadline = System.nanoTime() + UNIT.toNanos(LIMIT);
        while (!parkedOnTemplateLock(thread)) {
            assertTrue(System.nanoTime() < deadline,
                    () -> thread.getName() + " never blocked on the template lock: " + Arrays.toString(thread.getStackTrace()));
            Thread.sleep(5);
        }
    }

    private static boolean parkedOnTemplateLock(Thread thread) {
        if (thread.getState() != Thread.State.WAITING)
            return false;
        return Arrays.stream(thread.getStackTrace())
                .anyMatch(frame -> frame.getClassName().equals(ReentrantLock.class.getName()) && frame.getMethodName().equals("lock"));
    }

    // Starts every job on its own thread behind one gate, opens the gate and waits for all of them
    private static void runTogether(List<Callable<Void>> jobs) throws Exception {
        var gate = new CountDownLatch(1);
        var tasks = new ArrayList<FutureTask<Void>>();
        for (var job : jobs) {
            var task = new FutureTask<Void>(() -> {
                gate.await();
                return job.call();
            });
            tasks.add(task);
            new Thread(task).start();
        }
        gate.countDown();
        for (var task : tasks)
            task.get(LIMIT, UNIT);
    }

}
