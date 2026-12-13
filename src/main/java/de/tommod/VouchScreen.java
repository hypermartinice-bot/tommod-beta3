package de.tommod;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

class VouchScreen extends BlueScreen {
    private String name = "";
    private String status = "";

    VouchScreen(Screen parent) {
        super("Vouches", parent);
    }

    @Override
    protected void init() {
        super.init();
        int left = width / 2 - 100;
        int top = windowTop();
        EditBox box = new EditBox(font, left, top + 40, 200, 20, Component.literal("Spielername"));
        box.setMaxLength(17);
        box.setValue(name);
        box.setResponder(value -> {
            name = value;
            status = "";
        });
        addRenderableWidget(box);
        setInitialFocus(box);
        button(left, top + 68, 98, () -> "§a👍 Daumen hoch", Draw.GREEN, () -> rate(Vouches.Type.UP));
        button(left + 102, top + 68, 98, () -> "§c👎 Daumen runter", Draw.RED, () -> rate(Vouches.Type.DOWN));
        button(left, top + 94, 200, () -> "§4⚠ Scammer", Draw.RED, () -> rate(Vouches.Type.SCAMMER));
        button(left, top + 120, 200, () -> "Bewertung löschen", 0xFF1C3B8A, () -> rate(null));
        button(left, top + 182, 200, () -> "Zurück", 0xFF1C3B8A, this::onClose);
    }

    private void rate(Vouches.Type type) {
        String player = name.trim();
        if (!Vouches.isValidName(player)) {
            status = "§cBitte einen Spielernamen eingeben.";
            return;
        }
        Vouches.set(player, type);
        status = type == null ? "Bewertung von " + player + " gelöscht." : "§aGespeichert für " + player;
    }

    @Override
    protected void drawContent(GuiGraphics g) {
        int top = windowTop();
        g.drawString(font, "Spielername", width / 2 - 100, top + 29, Draw.GRAY, true);
        Vouches.Type current = Vouches.get(name.trim());
        g.drawCenteredString(font, current == null ? "§7Noch keine Bewertung" : current.tag, width / 2, top + 148, Draw.WHITE);
        g.drawCenteredString(font, status, width / 2, top + 164, Draw.CYAN);
    }
}
