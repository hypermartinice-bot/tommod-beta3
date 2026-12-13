package de.tommod;

import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

class GiveawayScreen extends BlueScreen {
    // Eingaben bleiben bis zum Neustart des Spiels erhalten.
    private static String lastChannel = "";
    private static String lastKeyword = "!join";
    private static String lastMinutes = "5";

    private String error = "";
    private boolean running;

    GiveawayScreen(Screen parent) {
        super("GIVEAWAY!", parent);
    }

    @Override
    protected void init() {
        super.init();
        running = GiveawayManager.isActive();
        int left = width / 2 - 100;
        int top = windowTop();
        if (running) {
            button(left, top + 90, 200, () -> "⟳ Reroll (neu auslosen)", Draw.CYAN, this::reroll);
            button(left, top + 116, 200, () -> "Giveaway beenden", Draw.RED, () -> {
                GiveawayManager.end();
                error = "";
                rebuildWidgets();
            });
        } else {
            field(top + 36, lastChannel, 25, value -> lastChannel = value);
            field(top + 72, lastKeyword, 100, value -> lastKeyword = value);
            field(top + 108, lastMinutes, 4, value -> lastMinutes = value);
            button(left, top + 140, 200, () -> "Giveaway starten", Draw.BLUE, this::start);
        }
        button(left, top + 182, 200, () -> "Zurück", 0xFF1C3B8A, this::onClose);
    }

    private void field(int y, String value, int maxLength, Consumer<String> save) {
        EditBox box = new EditBox(font, width / 2 - 100, y, 200, 20, Component.literal("Eingabe"));
        box.setMaxLength(maxLength);
        box.setValue(value);
        box.setResponder(save);
        addRenderableWidget(box);
    }

    private void reroll() {
        if (GiveawayManager.reroll()) {
            minecraft.setScreen(null); // damit man das Rad sieht
        } else {
            error = "Reroll geht erst nach der Auslosung und wenn noch jemand übrig ist.";
        }
    }

    private void start() {
        String name = lastChannel.trim().toLowerCase(Locale.ROOT);
        String word = lastKeyword.trim();
        int time;
        try {
            time = Integer.parseInt(lastMinutes.trim());
        } catch (NumberFormatException e) {
            time = 0;
        }

        if (!name.matches("[a-z0-9_]{3,25}")) {
            error = "Bitte einen gültigen Twitch-Namen eingeben.";
        } else if (word.isEmpty()) {
            error = "Bitte eine Teilnahme-Nachricht eingeben.";
        } else if (time < 1 || time > 1440) {
            error = "Timer: 1 bis 1440 Minuten.";
        } else if (minecraft.player == null) {
            error = "Du musst in einer Welt oder auf einem Server sein.";
        } else {
            GiveawayManager.start(name, word, time * 60);
            minecraft.setScreen(null);
        }
    }

    @Override
    protected void drawContent(GuiGraphics g) {
        int left = width / 2 - 100;
        int top = windowTop();
        Giveaway giveaway = GiveawayManager.current();
        if (running && giveaway != null) {
            g.drawCenteredString(font, "Teilnehmer: " + giveaway.participantCount(), width / 2, top + 40, Draw.WHITE);
            String winner = giveaway.winnerName();
            boolean spinning = giveaway.phase(System.currentTimeMillis()) == Giveaway.Phase.SPINNING;
            g.drawCenteredString(font, spinning ? "Auslosung läuft..." : winner == null ? "Noch kein Gewinner" : "Gewinner: " + winner,
                    width / 2, top + 58, Draw.CYAN);
        } else {
            g.drawString(font, "Dein Twitch-Name", left, top + 26, Draw.GRAY, true);
            g.drawString(font, "Nachricht zum Mitmachen", left, top + 62, Draw.GRAY, true);
            g.drawString(font, "Timer (Minuten)", left, top + 98, Draw.GRAY, true);
        }
        int y = top + (running ? 144 : 164);
        for (var line : font.split(Component.literal(error), 220)) {
            g.drawString(font, line, width / 2 - font.width(line) / 2, y, Draw.RED, true);
            y += 9;
        }
    }
}
