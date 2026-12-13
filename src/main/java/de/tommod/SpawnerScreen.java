package de.tommod;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Start-Taste und Abstand für das Spawner-Macro. */
class SpawnerScreen extends BlueScreen {
    private boolean waiting;
    private boolean valid = true;

    SpawnerScreen(Screen parent) {
        super("Spawner-Macro", parent);
    }

    @Override
    protected void init() {
        super.init();
        int left = width / 2 - 100;
        int top = windowTop();
        button(left, top + 46, 200, this::keyLabel, Draw.BLUE, () -> {
            waiting = true;
            setFocused(null);
        });
        EditBox minutes = new EditBox(font, left, top + 92, 200, 20, Component.literal("Minuten"));
        minutes.setMaxLength(4);
        minutes.setValue(Integer.toString(TomModClient.SPAWNER.minutes()));
        minutes.setResponder(this::applyMinutes);
        addRenderableWidget(minutes);
        button(left, top + 182, 200, () -> "Zurück", 0xFF1C3B8A, this::onClose);
    }

    private void applyMinutes(String text) {
        int value;
        try {
            value = Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            value = 0;
        }
        valid = value >= 1 && value <= 1440;
        if (valid) {
            TomModClient.SPAWNER.setMinutes(value);
        }
    }

    private String keyLabel() {
        if (waiting) {
            return "> Drück jetzt eine Taste <";
        }
        KeyMapping key = TomModClient.spawnerKey;
        return "Start-Taste: " + (key.isUnbound() ? "noch keine" : key.getTranslatedKeyMessage().getString());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!waiting) {
            return super.keyPressed(event);
        }
        waiting = false;
        if (!event.isEscape()) {
            TomModClient.spawnerKey.setKey(InputConstants.getKey(event));
            KeyMapping.resetMapping();
            minecraft.options.save(); // bleibt nach dem Neustart gespeichert
        }
        return true;
    }

    @Override
    protected void drawContent(GuiGraphics g) {
        int top = windowTop();
        g.drawCenteredString(font, "Leert Spawner automatisch", width / 2, top + 28, Draw.GRAY);
        g.drawCenteredString(font, valid ? "Alle wie viele Minuten?" : "§cBitte 1 bis 1440 eingeben",
                width / 2, top + 80, Draw.WHITE);
        g.drawCenteredString(font, "Menü schließen, Spawner anschauen,", width / 2, top + 124, Draw.GRAY);
        g.drawCenteredString(font, "Start-Taste drücken", width / 2, top + 135, Draw.GRAY);
        boolean on = TomModClient.SPAWNER.isActive();
        g.drawCenteredString(font, on ? "● Status: AN" : "● Status: AUS", width / 2, top + 156, on ? Draw.GREEN : Draw.RED);
    }
}
