package de.tommod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Öffnet /sell, legt die ausgewählten Items hinein und drückt auf den Haken,
 * sobald das Verkaufsmenü voll ist.
 */
class SellMacro {
    private static final String MENU_TITLE = "items verkaufen";
    private static final String BUTTON_NAME = "verkaufen";
    private static final int DEFAULT_WAIT_SECONDS = 5;
    private static final int OPEN_DELAY = 10;
    private static final int CLICK_DELAY = 3;

    private final Set<String> selected = new TreeSet<>();
    private boolean active;
    private int closedTicks;
    private int openTicks;
    private int cooldown;
    private int justSold;
    private int waitSeconds = DEFAULT_WAIT_SECONDS;

    boolean isActive() {
        return active;
    }

    // ---- Auswahl ----

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("tommod-sell.txt");
    }

    private static Path waitFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("tommod-sell-wait.txt");
    }

    int waitSeconds() {
        return waitSeconds;
    }

    /** Pause, bis das Menü nach dem Schließen wieder geöffnet wird. */
    void setWaitSeconds(int seconds) {
        waitSeconds = seconds;
        try {
            Files.writeString(waitFile(), Integer.toString(seconds));
        } catch (IOException ignored) {
            // dann gilt der Wert nur bis zum Neustart
        }
    }

    private int waitTicks() {
        return waitSeconds * 20;
    }

    void load() {
        try {
            int seconds = Integer.parseInt(Files.readString(waitFile()).trim());
            if (seconds >= 5 && seconds <= 3600) {
                waitSeconds = seconds;
            }
        } catch (IOException | NumberFormatException ignored) {
            // Standard bleibt 5 Sekunden
        }
        try {
            selected.addAll(Files.readAllLines(file(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // noch nichts ausgewählt
        }
    }

    private void save() {
        try {
            Files.write(file(), selected, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // dann gilt die Auswahl nur bis zum Neustart
        }
    }

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    boolean isSelected(Item item) {
        return selected.contains(id(item));
    }

    int selectedCount() {
        return selected.size();
    }

    void toggleItem(Item item) {
        if (!selected.remove(id(item))) {
            selected.add(id(item));
        }
        save();
    }

    void clearSelection() {
        selected.clear();
        save();
    }

    // ---- Ablauf ----

    static boolean isSellMenu(Screen screen) {
        return screen instanceof AbstractContainerScreen
                && SpawnerMacro.normalize(screen.getTitle().getString()).contains(MENU_TITLE);
    }

    void toggle(Minecraft client) {
        if (active) {
            active = false;
            if (isSellMenu(client.screen)) {
                client.player.closeContainer();
            }
            message(client, "§cSellmacro AUS");
        } else if (!Server.onHugoSmp(client)) {
            message(client, "§cSellmacro geht nur auf hugosmp.net");
        } else if (selected.isEmpty()) {
            message(client, "§eWähle zuerst im Menü Items für das Sellmacro aus");
        } else {
            active = true;
            closedTicks = waitTicks(); // sofort öffnen
            justSold = 0;
            openTicks = 0;
            message(client, "§aSellmacro AN");
        }
    }

    void tick(Minecraft client, KeyMapping key, SpawnerMacro spawner) {
        while (key.consumeClick()) {
            if (client.player != null) {
                toggle(client);
            }
        }
        if (client.player == null || client.level == null || client.gameMode == null) {
            active = false;
            return;
        }
        if (active && !Server.onHugoSmp(client)) {
            active = false;
            message(client, "§cSellmacro AUS (nur auf HugoSMP)");
        }
        if (!active) {
            return;
        }

        // Läuft gleichzeitig das Spawner-Macro, bekommt es kurz Vorrang.
        if (spawner.wantsToRun(client)) {
            if (isSellMenu(client.screen)) {
                client.player.closeContainer();
                closedTicks = waitTicks() - 20; // danach gleich weitermachen
            }
            return;
        }

        if (isSellMenu(client.screen)) {
            closedTicks = 0;
            openTicks++;
            if (justSold > 0) {
                justSold--;
            }
            if (cooldown > 0) {
                cooldown--;
            } else if (openTicks >= OPEN_DELAY) {
                step(client, ((AbstractContainerScreen<?>) client.screen).getMenu());
            }
        } else {
            openTicks = 0;
            if (justSold > 0) {
                // Der Server hat das Menü nach dem Verkaufen geschlossen: gleich von vorne.
                justSold = 0;
                closedTicks = waitTicks() - 20;
            }
            closedTicks = Math.min(closedTicks + 1, waitTicks());
            // Chat, Inventar usw. nicht stören, erst danach öffnen.
            if (closedTicks >= waitTicks() && client.screen == null) {
                closedTicks = 0;
                client.player.connection.sendCommand("sell");
            }
        }
    }

    private void step(Minecraft client, AbstractContainerMenu menu) {
        Slot sellButton = null;
        boolean hasEmptySlot = false;
        for (Slot slot : menu.slots) {
            if (slot.container == client.player.getInventory()) {
                continue;
            }
            if (!slot.hasItem()) {
                hasEmptySlot = true;
            } else if (SpawnerMacro.normalize(slot.getItem().getHoverName().getString()).contains(BUTTON_NAME)) {
                sellButton = slot;
            }
        }

        for (Slot slot : menu.slots) {
            if (slot.container == client.player.getInventory() && slot.hasItem()
                    && isSelected(slot.getItem().getItem())
                    && (hasEmptySlot || fitsIntoStack(client, menu, sellButton, slot.getItem()))) {
                click(client, menu, slot, ClickType.QUICK_MOVE);
                cooldown = CLICK_DELAY;
                return;
            }
        }

        if (!hasEmptySlot) {
            if (sellButton != null) {
                click(client, menu, sellButton, ClickType.PICKUP);
                justSold = 60;
            } else {
                message(client, "§cHaken \"Verkaufen\" nicht gefunden");
            }
            cooldown = 20;
        }
    }

    private boolean fitsIntoStack(Minecraft client, AbstractContainerMenu menu, Slot button, ItemStack stack) {
        for (Slot slot : menu.slots) {
            if (slot == button || slot.container == client.player.getInventory()) {
                continue;
            }
            ItemStack there = slot.getItem();
            if (ItemStack.isSameItemSameComponents(there, stack) && there.getCount() < there.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    private void click(Minecraft client, AbstractContainerMenu menu, Slot slot, ClickType type) {
        client.gameMode.handleInventoryMouseClick(menu.containerId, slot.index, 0, type, client.player);
    }

    /** Anzeige oben rechts. */
    void renderBadge(GuiGraphics g, KeyMapping key) {
        if (!active) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        String keyName = key.isUnbound() ? "Menü" : key.getTranslatedKeyMessage().getString().toUpperCase();
        String text = "Sellmacro aktiviert (" + keyName + " zum Beenden)";
        if (!isSellMenu(client.screen)) {
            int left = Math.max(0, (waitTicks() - closedTicks + 19) / 20);
            text += String.format(" · /sell in %d:%02d", left / 60, left % 60);
        }
        int w = client.font.width(text) + 18;
        int x = g.guiWidth() - w - 4;
        Draw.card(g, x, 3, w, 14, Draw.BACKGROUND, Draw.BLUE);
        Draw.dot(g, x + 5, 8, Draw.GREEN);
        g.drawString(client.font, text, x + 14, 6, Draw.WHITE, true);
    }

    private void message(Minecraft client, String text) {
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal(text), true);
        }
    }
}
