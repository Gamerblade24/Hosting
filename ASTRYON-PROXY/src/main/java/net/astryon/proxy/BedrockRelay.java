package net.astryon.proxy;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Session-based UDP datagram forwarding for Bedrock/RakNet.
 * This forwards packets without translating or interpreting the RakNet protocol.
 */
final class BedrockRelay implements AutoCloseable {
    private static final int MAX_DATAGRAM = 65_507;
    private static final int IDLE_TIMEOUT_MS = 30_000;

    private final InetSocketAddress bind;
    private final InetSocketAddress backend;
    private final ConcurrentHashMap<SocketAddress, Session> sessions = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicBoolean running = new AtomicBoolean();
    private DatagramSocket listener;

    BedrockRelay(String bindHost, int bindPort, String backendHost, int backendPort) throws IOException {
        bind = new InetSocketAddress(InetAddress.getByName(bindHost), bindPort);
        backend = new InetSocketAddress(InetAddress.getByName(backendHost), backendPort);
    }

    void start() throws IOException {
        listener = new DatagramSocket(bind);
        running.set(true);
        System.out.printf("[ASTRYON] Bedrock UDP listening on %s -> %s%n", bind, backend);
        byte[] buffer = new byte[MAX_DATAGRAM];
        while (running.get()) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                listener.receive(packet);
                byte[] payload = Arrays.copyOfRange(packet.getData(), packet.getOffset(),
                        packet.getOffset() + packet.getLength());
                SocketAddress client = packet.getSocketAddress();
                Session session = sessions.compute(client, (key, old) ->
                        old == null || old.closed.get() ? createSession(key) : old);
                if (session != null) session.forward(payload);
            } catch (SocketTimeoutException ignored) {
                // The listener remains available for new client sessions.
            } catch (IOException exception) {
                if (running.get()) System.err.println("[ASTRYON] Bedrock UDP error: " + exception.getMessage());
            }
        }
    }

    private Session createSession(SocketAddress client) {
        try {
            Session session = new Session(client);
            workers.execute(session::receiveLoop);
            return session;
        } catch (IOException exception) {
            System.err.println("[ASTRYON] Could not create Bedrock session: " + exception.getMessage());
            return null;
        }
    }

    private final class Session {
        private final SocketAddress client;
        private final DatagramSocket socket;
        private final AtomicBoolean closed = new AtomicBoolean();

        private Session(SocketAddress client) throws IOException {
            this.client = client;
            socket = new DatagramSocket();
            socket.connect(backend);
            socket.setSoTimeout(IDLE_TIMEOUT_MS);
        }

        private void forward(byte[] payload) {
            if (closed.get()) return;
            try {
                socket.send(new DatagramPacket(payload, payload.length));
            } catch (IOException exception) {
                close();
            }
        }

        private void receiveLoop() {
            byte[] buffer = new byte[MAX_DATAGRAM];
            try {
                while (running.get() && !closed.get()) {
                    DatagramPacket response = new DatagramPacket(buffer, buffer.length);
                    socket.receive(response);
                    DatagramPacket toClient = new DatagramPacket(response.getData(), response.getLength(), client);
                    listener.send(toClient);
                }
            } catch (SocketTimeoutException ignored) {
                // Expire idle RakNet sessions.
            } catch (IOException exception) {
                if (running.get() && !closed.get()) {
                    System.err.println("[ASTRYON] Bedrock session ended: " + exception.getMessage());
                }
            } finally {
                close();
            }
        }

        private void close() {
            if (closed.compareAndSet(false, true)) {
                socket.close();
                sessions.remove(client, this);
            }
        }
    }

    @Override
    public void close() {
        running.set(false);
        if (listener != null) listener.close();
        sessions.values().forEach(Session::close);
        workers.shutdownNow();
    }
}