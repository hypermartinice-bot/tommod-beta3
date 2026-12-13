package de.tommod;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Unterseite mit eigenem Fenster und eigenen Buttons. */
abstract class BlueScreen extends Screen {
    private record Btn(int x, int y, int w, Supplier<String> label, int accent, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + 20;
        }
    }

    private final Screen parent;
    private final List<Btn> buttons = new ArrayList<>();

    BlueScreen(String title, Screen parent) {
        super(Component.literal(title));
        this.parent = parent;
    }

    @Override
    protected void init() {
        buttons.clear();
    }

    protected void button(int x, int y, int w, Supplier<String> label, int accent, Runnable action) {
        buttons.add(new Btn(x, y, w, label, accent, action));
    }

    /** Text im Fenster, wird über den Buttons gezeichnet. */
    protected abstract void drawContent(GuiGraphics g);

    protected int windowHeight() {
        return 220;
    }

    protected int windowTop() {
        return Math.max(6, (height - windowHeight()) / 2);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Draw.window(g, width / 2 - 120, windowTop(), 240, windowHeight());
        g.drawCenteredString(font, "§l" + title.getString(), width / 2, windowTop() + 9, Draw.CYAN);
        for (Btn b : buttons) {
            boolean hover = b.contains(mouseX, mouseY);
            Draw.card(g, b.x(), b.y(), b.w(), 20, hover ? Draw.CARD_HOVER : Draw.CARD, hover ? Draw.WHITE : b.accent());
            g.drawCenteredString(font, b.label().get(), b.x() + b.w() / 2, b.y() + 6, Draw.WHITE);
        }
        super.render(g, mouseX, mouseY, delta); // Eingabefelder
        drawContent(g);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (Btn b : List.copyOf(buttons)) {
                if (b.contains(event.x(), event.y())) {
                    b.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
