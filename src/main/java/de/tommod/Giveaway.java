package de.tommod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Teilnehmer, Timer, Auslosung und Gewinner-Chat, unabhängig von Minecraft. */
public class Giveaway {
    static final long SPIN_MILLIS = 6_000;
    static final long CHAT_MILLIS = 60_000;
    private static final int MAX_NAMES_SHOWN = 8;
    private static final int MAX_WHEEL = 12;
    private static final int MAX_CHAT_LINES = 6;

    public enum Phase { COLLECTING, NOBODY, SPINNING, WINNER, DONE }

    private final String keyword;
    private final long durationMillis;
    private final Random random;
    private final Map<String, String> participants = new LinkedHashMap<>();
    private final Set<String> drawn = new HashSet<>();
    private final List<String> chat = new ArrayList<>();
    private List<String> wheel = List.of();
    private String winner; // Login in Kleinbuchstaben
    private int winnerSlot;
    private long drawStart;
    private long deadline = -1; // läuft erst, sobald der Chat verbunden ist

    public Giveaway(String keyword, int seconds) {
        this(keyword, seconds, new Random());
    }

    Giveaway(String keyword, int seconds, Random random) {
        this.keyword = keyword.trim();
        this.durationMillis = seconds * 1000L;
        this.random = random;
    }

    public synchronized void startTimer(long now) {
        if (deadline < 0) {
            deadline = now + durationMillis;
        }
    }

    public synchronized boolean isOver(long now) {
        return deadline >= 0 && now >= deadline;
    }

    public synchronized void onMessage(String name, String message, long now) {
        // Manche Chat-Programme hängen unsichtbare Zeichen an doppelte Nachrichten an.
        String text = message.replaceAll("[\\p{Cf}\\x{E0000}]", "").trim();
        String login = name.toLowerCase(Locale.ROOT);
        if (deadline >= 0 && !isOver(now) && text.equalsIgnoreCase(keyword)) {
            participants.putIfAbsent(login, name);
        } else if (phase(now) == Phase.WINNER && login.equals(winner)) {
            chat.add(text.replace("§", ""));
            if (chat.size() > MAX_CHAT_LINES) {
                chat.remove(0);
            }
        }
    }

    public synchronized Phase phase(long now) {
        if (!isOver(now)) {
            return Phase.COLLECTING;
        }
        if (winner == null) {
            return Phase.NOBODY;
        }
        long since = now - drawStart;
        if (since < SPIN_MILLIS) {
            return Phase.SPINNING;
        }
        return since < SPIN_MILLIS + CHAT_MILLIS ? Phase.WINNER : Phase.DONE;
    }

    /** Lost nach Ablauf des Timers genau einmal automatisch aus. */
    public synchronized void drawIfDue(long now) {
        if (isOver(now) && winner == null && !participants.isEmpty()) {
            draw(now);
        }
    }

    /** Der bisherige Gewinner fliegt raus und es wird neu gedreht. */
    public synchronized boolean reroll(long now) {
        return canReroll() && draw(now);
    }

    public synchronized boolean canReroll() {
        return winner != null && participants.size() > drawn.size();
    }

    private boolean draw(long now) {
        List<String> candidates = new ArrayList<>(participants.keySet());
        candidates.removeAll(drawn);
        if (candidates.isEmpty()) {
            return false;
        }
        winner = candidates.get(random.nextInt(candidates.size()));
        drawn.add(winner);

        // Aufs Rad passen höchstens 12 Namen, der Gewinner ist immer dabei.
        List<String> others = new ArrayList<>(candidates);
        others.remove(winner);
        Collections.shuffle(others, random);
        List<String> slots = new ArrayList<>(others.subList(0, Math.min(others.size(), MAX_WHEEL - 1)));
        winnerSlot = random.nextInt(slots.size() + 1);
        slots.add(winnerSlot, winner);
        wheel = slots.stream().map(participants::get).toList();

        drawStart = now;
        chat.clear();
        return true;
    }

    /** Drehung des Rads in Grad, im Uhrzeigersinn. Der Zeiger sitzt oben. */
    public synchronized double wheelRotation(long now) {
        if (wheel.isEmpty()) {
            return 0;
        }
        double t = Math.max(0, Math.min(1, (now - drawStart) / (double) SPIN_MILLIS));
        double eased = 1 - Math.pow(1 - t, 3);
        return eased * (360 * 6 - (winnerSlot + 0.5) * 360.0 / wheel.size());
    }

    public synchronized List<String> wheel() {
        return wheel;
    }

    public synchronized String winnerName() {
        return winner == null ? null : participants.get(winner);
    }

    public synchronized List<String> winnerChat() {
        return new ArrayList<>(chat);
    }

    public synchronized long chatSecondsLeft(long now) {
        return Math.max(0, (drawStart + SPIN_MILLIS + CHAT_MILLIS - now + 999) / 1000);
    }

    public synchronized int participantCount() {
        return participants.size();
    }

    public synchronized List<String> hologramLines(long now, boolean connected) {
        String rule = "§1§m            §r §b✦ §1§m            ";
        List<String> lines = new ArrayList<>();
        lines.add(rule);
        lines.add("§9§lGIVE§b§lAWAY");

        Phase phase = phase(now);
        if (phase == Phase.COLLECTING) {
            lines.add("§7Schreib §b§l" + keyword.replace("§", "") + " §7im Twitch-Chat");
            if (deadline < 0) {
                lines.add("§9Verbinde mit Twitch...");
            } else {
                long left = (deadline - now + 999) / 1000;
                int filled = (int) Math.ceil(12.0 * (deadline - now) / durationMillis);
                filled = Math.max(0, Math.min(12, filled));
                lines.add("§9" + "▌".repeat(filled) + "§8" + "▌".repeat(12 - filled)
                        + String.format("  §f%02d:%02d", left / 60, left % 60)
                        + (connected ? "" : " §c(Verbindung weg)"));
            }
            lines.add("§3Teilnehmer §f§l" + participants.size());
            List<String> names = new ArrayList<>(participants.values());
            int from = Math.max(0, names.size() - MAX_NAMES_SHOWN);
            if (from > 0) {
                lines.add("§8+" + from + " weitere");
            }
            for (String name : names.subList(from, names.size())) {
                lines.add("§9» §f" + name);
            }
        } else if (phase == Phase.NOBODY) {
            lines.add("§7Keine Teilnehmer");
        } else if (phase == Phase.SPINNING) {
            lines.add("§b§lAuslosung läuft...");
            lines.add("§3Teilnehmer §f§l" + participants.size());
        } else {
            lines.add("§7Gewinner");
            lines.add("§b§l★ " + winnerName() + " ★");
        }
        lines.add(rule);
        return lines;
    }
}
