package de.tommod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Derselbe Ablauf wie in deiner spawner-macro-1.0.0.jar. */
class SpawnerMacro {
    private static final String BUTTON_NAME = "ganze seite droppen";
    private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘʀꜱѕᴛᴜᴠᴡʏᴢ";
    private static final String NORMAL = "abcdefghijklmnoprsstuvwyz";

    private enum State { WARTEN, GUI_OEFFNET, KLICKEN, SCHLIESSEN }

    private boolean active;
    private State state = State.WARTEN;
    private long lastRun;
    private int minutes = loadMinutes();
    private int ticks;

    boolean isActive() {
        return active;
    }

    int minutes() {
        return minutes;
    }

    /** Gilt sofort, auch wenn das Macro gerade läuft, und wird gespeichert. */
    void setMinutes(int value) {
        minutes = value;
        try {
            Files.writeString(configFile(), Integer.toString(value));
        } catch (IOException ignored) {
            // dann gilt der Wert nur bis zum Neustart
        }
    }

    private static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("tommod-spawner.txt");
    }

    private static int loadMinutes() {
        try {
            int value = Integer.parseInt(Files.readString(configFile()).trim());
            return value >= 1 && value <= 1440 ? value : 2;
        } catch (IOException | NumberFormatException e) {
            return 2;
        }
    }

    /** Läuft gerade oder ist fällig, und du schaust den Spawner an. */
    boolean wantsToRun(Minecraft client) {
        if (!active) {
            return false;
        }
        return state != State.WARTEN
                || System.currentTimeMillis() - lastRun >= minutes * 60_000L
                && client.hitResult instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK
                && client.level.getBlockState(hit.getBlockPos()).is(Blocks.SPAWNER);
    }

    void tick(Minecraft client, KeyMapping toggleKey) {
        boolean allowed = Server.onHugoSmp(client);
        if (active && !allowed) {
            active = false;
            state = State.WARTEN;
            message(client, "§cSpawner Macro AUS (nur auf HugoSMP)");
        }
        while (toggleKey.consumeClick()) {
            if (!allowed) {
                message(client, "§cSpawner Macro geht nur auf hugosmp.net");
                continue;
            }
            active = !active;
            state = State.WARTEN;
            lastRun = 0; // beim Einschalten sofort leeren
            message(client, active ? "§aSpawner Macro AN" : "§cSpawner Macro AUS");
        }
        if (client.player == null || client.level == null || client.gameMode == null) {
            active = false;
            state = State.WARTEN;
            return;
        }
        if (!active) {
            return;
        }
        ticks++;
        switch (state) {
            case WARTEN -> openSpawner(client);
            case GUI_OEFFNET -> {
                if (client.screen instanceof AbstractContainerScreen) {
                    next(State.KLICKEN);
                } else if (ticks > 100) {
                    message(client, "§cSpawner-Menü ging nicht auf");
                    next(State.WARTEN);
                }
            }
            case KLICKEN -> {
                if (ticks < 10) {
                    return;
                }
                if (!(client.screen instanceof AbstractContainerScreen<?> screen)) {
                    next(State.WARTEN);
                    return;
                }
                if (clickButton(client, screen)) {
                    next(State.SCHLIESSEN);
                } else if (ticks > 60) {
                    message(client, "§cKnopf \"Ganze Seite droppen\" nicht gefunden");
                    next(State.SCHLIESSEN);
                }
            }
            case SCHLIESSEN -> {
                if (ticks < 10) {
                    return;
                }
                if (client.screen instanceof AbstractContainerScreen) {
                    client.player.closeContainer();
                }
                next(State.WARTEN);
            }
        }
    }

    private void openSpawner(Minecraft client) {
        if (System.currentTimeMillis() - lastRun < minutes * 60_000L) {
            return;
        }
        if (client.screen != null && !(client.screen instanceof PauseScreen)) {
            return;
        }
        if (!(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK
                || !client.level.getBlockState(hit.getBlockPos()).is(Blocks.SPAWNER)) {
            if (ticks % 40 == 0) {
                message(client, "§eSchau den Spawner an!");
            }
            return;
        }
        lastRun = System.currentTimeMillis();
        client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
        client.player.swing(InteractionHand.MAIN_HAND);
        next(State.GUI_OEFFNET);
    }

    private boolean clickButton(Minecraft client, AbstractContainerScreen<?> screen) {
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container == client.player.getInventory() || !slot.hasItem()) {
                continue;
            }
            if (normalize(slot.getItem().getHoverName().getString()).contains(BUTTON_NAME)) {
                client.gameMode.handleInventoryMouseClick(
                        screen.getMenu().containerId, slot.index, 0, ClickType.PICKUP, client.player);
                return true;
            }
        }
        return false;
    }

    static String normalize(String text) {
        StringBuilder result = new StringBuilder();
        for (char c : ChatFormatting.stripFormatting(text).toCharArray()) {
            int i = SMALL_CAPS.indexOf(c);
            result.append(i >= 0 ? NORMAL.charAt(i) : Character.toLowerCase(c));
        }
        return result.toString();
    }

    private void next(State newState) {
        state = newState;
        ticks = 0;
    }

    private void message(Minecraft client, String text) {
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal(text), true);
        }
    }
}
