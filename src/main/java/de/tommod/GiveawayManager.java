package de.tommod;

import net.minecraft.client.Minecraft;

/** Verbindet Twitch-Chat, Giveaway, Hologramm und Glücksrad. */
public final class GiveawayManager {
    private static final Hologram HOLOGRAM = new Hologram();
    private static Giveaway giveaway;
    private static TwitchChat chat;

    private GiveawayManager() {
    }

    public static boolean isActive() {
        return giveaway != null;
    }

    static Giveaway current() {
        return giveaway;
    }

    public static void start(String channel, String keyword, int seconds) {
        end();
        Giveaway current = new Giveaway(keyword, seconds);
        giveaway = current;
        // Die Verbindung bleibt bis /giveaway end offen, damit der Gewinner-Chat ankommt.
        chat = new TwitchChat(channel,
                (name, message) -> current.onMessage(name, message, System.currentTimeMillis()));
    }

    static boolean reroll() {
        return giveaway != null && giveaway.reroll(System.currentTimeMillis());
    }

    public static boolean end() {
        if (giveaway == null) {
            return false;
        }
        chat.close();
        chat = null;
        giveaway = null;
        HOLOGRAM.remove();
        Avatars.clear();
        return true;
    }

    static void tick(Minecraft client) {
        if (giveaway == null) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean connected = chat.status() == TwitchChat.Status.CONNECTED;
        if (connected) {
            giveaway.startTimer(now);
        }
        giveaway.drawIfDue(now);
        String winner = giveaway.winnerName();
        if (winner != null) {
            Avatars.load(winner); // schon während des Drehens laden
        }
        HOLOGRAM.update(client, giveaway.hologramLines(now, connected));
    }
}
