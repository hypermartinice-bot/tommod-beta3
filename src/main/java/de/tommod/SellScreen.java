package de.tommod;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Auswahl aller Items und Taste für das Sellmacro. */
class SellScreen extends BlueScreen {
    private static final int COLUMNS = 12;
    private static final int ROWS = 5;
    private static final int CELL = 18;

    private final List<Item> matches = new ArrayList<>();
    private String query = "";
    private int page;
    private boolean waiting;
    private String hovered = "";

    SellScreen(Screen parent) {
        super("Sellmacro", parent);
    }

    @Override
    protected int windowHeight() {
        return 228;
    }

    @Override
    protected void init() {
        super.init();
        int left = width / 2 - 108;
        int top = windowTop();
        EditBox search = new EditBox(font, left, top + 24, 216, 20, Component.literal("Item suchen"));
        search.setHint(Component.literal("§9Item suchen..."));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            page = 0;
            filter();
        });
        addRenderableWidget(search);
        button(left, top + 154, 30, () -> "<", Draw.BLUE, () -> turn(-1));
        button(left + 34, top + 154, 148, () -> "Alle abwählen", Draw.RED, TomModClient.SELL::clearSelection);
        button(left + 186, top + 154, 30, () -> ">", Draw.BLUE, () -> turn(1));
        button(left, top + 178, 124, this::keyLabel, Draw.CYAN, () -> {
            waiting = true;
            setFocused(null);
        });
        EditBox wait = new EditBox(font, left + 180, top + 178, 36, 20, Component.literal("Pause in Sekunden"));
        wait.setMaxLength(4);
        wait.setValue(Integer.toString(TomModClient.SELL.waitSeconds()));
        wait.setResponder(value -> {
            try {
                int seconds = Integer.parseInt(value.trim());
                if (seconds >= 5 && seconds <= 3600) {
                    TomModClient.SELL.setWaitSeconds(seconds);
                }
            } catch (NumberFormatException ignored) {
                // erst speichern, wenn eine Zahl drinsteht
            }
        });
        addRenderableWidget(wait);
        button(left, top + 202, 216, () -> "Zurück", 0xFF1C3B8A, this::onClose);
        filter();
    }

    private void filter() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        matches.clear();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            if (q.isEmpty() || name(item).toLowerCase(Locale.ROOT).contains(q)
                    || BuiltInRegistries.ITEM.getKey(item).getPath().contains(q)) {
                matches.add(item);
            }
        }
        // Ausgewählte zuerst, damit man sie wiederfindet.
        matches.sort((a, b) -> Boolean.compare(TomModClient.SELL.isSelected(b), TomModClient.SELL.isSelected(a)));
    }

    private static String name(Item item) {
        return new ItemStack(item).getHoverName().getString();
    }

    private int pages() {
        return Math.max(1, (matches.size() + COLUMNS * ROWS - 1) / (COLUMNS * ROWS));
    }

    private void turn(int direction) {
        page = Math.floorMod(page + direction, pages());
    }

    private Item itemAt(double mouseX, double mouseY) {
        int column = (int) Math.floor((mouseX - (width / 2 - 108)) / CELL);
        int row = (int) Math.floor((mouseY - (windowTop() + 48)) / CELL);
        if (column < 0 || column >= COLUMNS || row < 0 || row >= ROWS) {
            return null;
        }
        int index = page * COLUMNS * ROWS + row * COLUMNS + column;
        return index < matches.size() ? matches.get(index) : null;
    }

    private String keyLabel() {
        if (waiting) {
            return "> Taste drücken <";
        }
        KeyMapping key = TomModClient.sellKey;
        return "Start-Taste: " + (key.isUnbound() ? "keine" : key.getTranslatedKeyMessage().getString().toUpperCase());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!waiting) {
            return super.keyPressed(event);
        }
        waiting = false;
        if (!event.isEscape()) {
            TomModClient.sellKey.setKey(InputConstants.getKey(event));
            KeyMapping.resetMapping();
            minecraft.options.save();
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Item item = event.button() == 0 ? itemAt(event.x(), event.y()) : null;
        if (item != null) {
            TomModClient.SELL.toggleItem(item);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            turn(scrollY > 0 ? -1 : 1);
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Item item = itemAt(mouseX, mouseY);
        hovered = item == null ? "" : name(item);
        super.render(g, mouseX, mouseY, delta);
    }

    @Override
    protected void drawContent(GuiGraphics g) {
        int left = width / 2 - 108;
        int top = windowTop();
        for (int i = 0; i < COLUMNS * ROWS; i++) {
            int index = page * COLUMNS * ROWS + i;
            if (index >= matches.size()) {
                break;
            }
            Item item = matches.get(index);
            int x = left + i % COLUMNS * CELL;
            int y = top + 48 + i / COLUMNS * CELL;
            boolean chosen = TomModClient.SELL.isSelected(item);
            Draw.card(g, x, y, CELL - 1, CELL - 1, chosen ? 0xFF12502F : Draw.CARD, chosen ? Draw.GREEN : 0xFF1C3B8A);
            g.renderItem(new ItemStack(item), x + 1, y + 1);
        }
        String info = hovered.isEmpty()
                ? TomModClient.SELL.selectedCount() + " ausgewählt · Seite " + (page + 1) + "/" + pages()
                : hovered;
        g.drawString(font, "Pause (s)", left + 128, top + 184, Draw.GRAY, true);
        g.drawCenteredString(font, info, width / 2, top + 141, hovered.isEmpty() ? Draw.GRAY : Draw.WHITE);
    }
}
