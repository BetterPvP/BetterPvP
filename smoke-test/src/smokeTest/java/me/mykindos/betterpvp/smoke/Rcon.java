package me.mykindos.betterpvp.smoke;

import lombok.Value;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Runs console commands over the server's RCON port, for the staff setup a test needs. */
final class Rcon implements AutoCloseable {

    private static final int LOGIN = 3;
    private static final int COMMAND = 2;

    private final Socket socket;
    private final DataInputStream in;
    private final OutputStream out;
    private int requestId;

    Rcon(String host, int port, String password) throws IOException {
        socket = new Socket(host, port);
        socket.setSoTimeout(10_000);
        in = new DataInputStream(socket.getInputStream());
        out = socket.getOutputStream();
        if (send(LOGIN, password).getId() == -1) {
            close();
            throw new IOException("RCON refused the password");
        }
    }

    /** Runs {@code command} without a leading slash and returns what the console answered. */
    String command(String command) throws IOException {
        return send(COMMAND, command).getBody();
    }

    private Reply send(int type, String body) throws IOException {
        final byte[] payload = body.getBytes(StandardCharsets.UTF_8);
        final ByteBuffer packet = ByteBuffer.allocate(14 + payload.length).order(ByteOrder.LITTLE_ENDIAN);
        packet.putInt(10 + payload.length).putInt(++requestId).putInt(type).put(payload).put((byte) 0).put((byte) 0);
        out.write(packet.array());
        out.flush();

        final ByteBuffer header = ByteBuffer.wrap(in.readNBytes(12)).order(ByteOrder.LITTLE_ENDIAN);
        final int length = header.getInt();
        final int id = header.getInt();
        header.getInt();
        final byte[] reply = in.readNBytes(length - 8);
        return new Reply(id, new String(reply, 0, Math.max(0, reply.length - 2), StandardCharsets.UTF_8));
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    @Value
    private static class Reply {
        int id;
        String body;
    }
}
