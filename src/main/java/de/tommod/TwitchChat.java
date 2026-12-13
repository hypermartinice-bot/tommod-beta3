package de.tommod;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import javax.net.ssl.SSLSocketFactory;

/** Liest einen Twitch-Chat anonym mit (ohne Login und ohne Token). */
public class TwitchChat {
    public enum Status { CONNECTING, CONNECTED, RECONNECTING }

    interface Connector {
        Socket connect() throws IOException;
    }

    private final String channel;
    private final BiConsumer<String, String> onMessage; // (Anzeigename, Nachricht)
    private final Connector connector;
    private volatile Status status = Status.CONNECTING;
    private volatile boolean closed;
    private volatile Socket socket;

    public TwitchChat(String channel, BiConsumer<String, String> onMessage) {
        this(channel, onMessage, () -> SSLSocketFactory.getDefault().createSocket("irc.chat.twitch.tv", 6697));
    }

    TwitchChat(String channel, BiConsumer<String, String> onMessage, Connector connector) {
        this.channel = channel;
        this.onMessage = onMessage;
        this.connector = connector;
        Thread thread = new Thread(this::run, "tommod-twitch");
        thread.setDaemon(true);
        thread.start();
    }

    public Status status() {
        return status;
    }

    public void close() {
        closed = true;
        closeSocket();
    }

    private void closeSocket() {
        Socket current = socket;
        if (current != null) {
            try {
                current.close();
            } catch (IOException ignored) {
                // Verbindung ist schon weg
            }
        }
    }

    private void run() {
        while (!closed) {
            try (Socket s = connector.connect()) {
                socket = s;
                if (closed) {
                    return;
                }
                // Twitch pingt etwa alle 5 Minuten; kommt länger nichts, neu verbinden.
                s.setSoTimeout(6 * 60 * 1000);
                read(s);
            } catch (IOException ignored) {
                // unten wird neu verbunden
            }
            if (!closed) {
                status = Status.RECONNECTING;
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private void read(Socket s) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        OutputStream out = s.getOutputStream();
        send(out, "CAP REQ :twitch.tv/tags");
        send(out, "NICK justinfan" + ThreadLocalRandom.current().nextInt(10000, 99999));
        send(out, "JOIN #" + channel);

        String line;
        while (!closed && (line = in.readLine()) != null) {
            if (line.startsWith("PING")) {
                send(out, "PONG" + line.substring(4));
                continue;
            }
            String tags = "";
            if (line.startsWith("@")) {
                int space = line.indexOf(' ');
                if (space < 0) {
                    continue;
                }
                tags = line.substring(1, space);
                line = line.substring(space + 1);
            }
            String[] parts = line.split(" ", 4);
            if (parts.length < 2) {
                continue;
            }
            if (parts[1].equals("366") || parts[1].equals("ROOMSTATE")) {
                status = Status.CONNECTED;
            } else if (parts[1].equals("RECONNECT")) {
                return;
            } else if (parts[1].equals("PRIVMSG") && parts.length == 4 && parts[0].contains("!")) {
                String login = parts[0].substring(1, parts[0].indexOf('!'));
                onMessage.accept(displayName(tags, login), parts[3].substring(parts[3].startsWith(":") ? 1 : 0));
            }
        }
    }

    private static String displayName(String tags, String login) {
        for (String tag : tags.split(";")) {
            if (tag.startsWith("display-name=") && tag.length() > 13) {
                String name = tag.substring(13);
                // Nur übernehmen, wenn es derselbe Name in anderer Schreibweise ist.
                if (name.equalsIgnoreCase(login)) {
                    return name;
                }
            }
        }
        return login;
    }

    private static void send(OutputStream out, String line) throws IOException {
        out.write((line + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.flush();
    }
}
