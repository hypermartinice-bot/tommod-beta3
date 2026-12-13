package de.tommod;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Kachel-Menü: oben Titel, Serverstatus und Suchfeld, darunter drei Spalten. */
public class TomMenu extends Screen {
    private static final int GAP = 6;
    private static final int TILE_HEIGHT = 40;
    private static final String[] HEADERS = {"STREAMER", "MACROS", "EXTRAS"};

    private enum Action { GIVEAWAY, SPAWNER, SELL, VOUCHES, NEXT_UPDATE }

    private record Tile(int column, int row, String name, String info, Item icon, Action action, boolean hugoOnly) {
    }

    private static final List<Tile> TILES = List.of(
            new Tile(0, 0, "GIVEAWAY!", "Twitch-Verlosung", Items.CHEST, Action.GIVEAWAY, false),
            new Tile(0, 1, "Auction", "Nächstes Update", Items.GOLD_INGOT, Action.NEXT_UPDATE, true),
            new Tile(0, 2, "Bald", "Nächstes Update", Items.GRAY_DYE, Action.NEXT_UPDATE, false),
            new Tile(1, 0, "Spawner-Macro", "Leert Spawner\nautomatisch", Items.SPAWNER, Action.SPAWNER, true),
            new Tile(1, 1, "Sellmacro", "Verkauft Items\nautomatisch", Items.HOPPER, Action.SELL, true),
            new Tile(1, 2, "Bald", "Nächstes Update", Items.GRAY_DYE, Action.NEXT_UPDATE, false),
            new Tile(2, 0, "Vouches", "Spieler bewerten", Items.NAME_TAG, Action.VOUCHES, false),
            new Tile(2, 1, "Chatverlauf", "Nächstes Update", Items.WRITABLE_BOOK, Action.NEXT_UPDATE, true),
            new Tile(2, 2, "Bald", "Nächstes Update", Items.GRAY_DYE, Action.NEXT_UPDATE, false));

    private EditBox search;
    private String query = "";
    private String hint = "";

    public TomMenu() {
        super(Component.literal("TomMod"));
    }

    private int panelWidth() {
        return Math.min(480, width - 20);
    }

    private int columnWidth() {
        return (panelWidth() - 2 * GAP) / 3;
    }

    private int columnX(int column) {
        return (width - panelWidth()) / 2 + column * (columnWidth() + GAP);
    }

    private int top() {
        return Math.max(16, (height - 204) / 2);
    }

    private int tileY(int row) {
        return top() + 46 + row * (TILE_HEIGHT + 4);
    }

    @Override
    protected void init() {
        search = new EditBox(font, columnX(2), top(), columnWidth(), 20, Component.literal("Suchen"));
        search.setHint(Component.literal("§9Suchen..."));
        search.setValue(query);
        search.setResponder(value -> query = value);
        addRenderableWidget(search);
        setInitialFocus(search);
    }

    private boolean visible(Tile tile) {
        return query.isBlank()
                || tile.name().toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT));
    }

    private boolean inside(Tile tile, double mouseX, double mouseY) {
        int x = columnX(tile.column());
        int y = tileY(tile.row());
        return mouseX >= x && mouseX < x + columnWidth() && mouseY >= y && mouseY < y + TILE_HEIGHT;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Draw.window(g, columnX(0) - 8, top() - 8, panelWidth() + 16, 200);
        g.drawString(font, "§lTOM", columnX(0) + 4, top() + 6, Draw.BLUE, true);
        g.drawString(font, "§lMOD", columnX(0) + 4 + font.width("§lTOM"), top() + 6, Draw.CYAN, true);

        boolean hugo = Server.onHugoSmp(minecraft);
        int badgeX = columnX(1) + columnWidth() / 2 - 36;
        Draw.card(g, badgeX, top() + 2, 72, 16, Draw.CARD, hugo ? Draw.GREEN : Draw.RED);
        Draw.dot(g, badgeX + 7, top() + 8, hugo ? Draw.GREEN : Draw.RED);
        g.drawString(font, "HugoSMP", badgeX + 17, top() + 6, Draw.WHITE, true);

        for (int i = 0; i < HEADERS.length; i++) {
            g.drawString(font, "§l" + HEADERS[i], columnX(i) + 4, top() + 31, Draw.BLUE, true);
            g.fill(columnX(i), top() + 41, columnX(i) + columnWidth(), top() + 42, 0x662F7BFF);
        }

        for (Tile tile : TILES) {
            if (!visible(tile)) {
                continue;
            }
            int x = columnX(tile.column());
            int y = tileY(tile.row());
            boolean locked = tile.hugoOnly() && !hugo;
            boolean usable = !locked && tile.action() != Action.NEXT_UPDATE;
            boolean hover = inside(tile, mouseX, mouseY);
            Draw.card(g, x, y, columnWidth(), TILE_HEIGHT, hover ? Draw.CARD_HOVER : Draw.CARD,
                    hover ? Draw.CYAN : usable ? 0xFF1C3B8A : 0xFF16203A);
            if (usable) {
                g.fill(x + 1, y + 6, x + 3, y + TILE_HEIGHT - 6, Draw.BLUE);
            }
            g.renderItem(new ItemStack(tile.icon()), x + 7, y + 12);
            int textWidth = columnWidth() - 32;
            g.drawString(font, font.plainSubstrByWidth(tile.name(), textWidth), x + 28, y + 7,
                    usable ? Draw.WHITE : Draw.GRAY, true);

            boolean running = tile.action() == Action.SPAWNER && TomModClient.SPAWNER.isActive()
                    || tile.action() == Action.SELL && TomModClient.SELL.isActive()
                    || tile.action() == Action.GIVEAWAY && GiveawayManager.isActive();
            String info = locked ? "Nur auf HugoSMP" : running ? "● Läuft" : tile.info();
            int infoColor = locked ? 0xFFB0525C : running ? Draw.GREEN : Draw.GRAY;
            String[] lines = info.split("\n");
            for (int i = 0; i < lines.length; i++) {
                g.drawString(font, font.plainSubstrByWidth(lines[i], textWidth), x + 28, y + 19 + i * 10, infoColor, true);
            }
        }

        super.render(g, mouseX, mouseY, delta); // Suchfeld
        g.drawCenteredString(font, hint, width / 2, top() + 196, Draw.CYAN);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (Tile tile : TILES) {
                if (!visible(tile) || !inside(tile, event.x(), event.y())) {
                    continue;
                }
                if (tile.hugoOnly() && !Server.onHugoSmp(minecraft)) {
                    hint = tile.name() + " geht nur auf hugosmp.net";
                    return true;
                }
                switch (tile.action()) {
                    case GIVEAWAY -> minecraft.setScreen(new GiveawayScreen(this));
                    case SPAWNER -> minecraft.setScreen(new SpawnerScreen(this));
                    case SELL -> minecraft.setScreen(new SellScreen(this));
                    case VOUCHES -> minecraft.setScreen(new VouchScreen(this));
                    case NEXT_UPDATE -> hint = "In the next update!";
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
