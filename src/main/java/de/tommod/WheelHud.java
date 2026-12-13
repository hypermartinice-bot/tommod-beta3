package de.tommod;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Glücksrad und Gewinner-Anzeige auf dem Bildschirm. */
final class WheelHud {
    private WheelHud() {
    }

    static void render(GuiGraphics g) {
        Giveaway giveaway = GiveawayManager.current();
        Minecraft client = Minecraft.getInstance();
        if (giveaway == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Giveaway.Phase phase = giveaway.phase(now);
        if (phase == Giveaway.Phase.SPINNING) {
            wheel(g, client.font, giveaway, now);
        } else if (phase == Giveaway.Phase.WINNER) {
            winner(g, client.font, giveaway, now);
        }
    }

    private static void wheel(GuiGraphics g, Font font, Giveaway giveaway, long now) {
        List<String> names = giveaway.wheel();
        int n = names.size();
        double size = 360.0 / n;
        double rotation = giveaway.wheelRotation(now);
        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2;
        int r = Math.max(50, Math.min(100, g.guiHeight() / 3));

        Draw.window(g, cx - r - 14, cy - r - 30, 2 * r + 28, 2 * r + 44);
        g.drawCenteredString(font, "§lAUSLOSUNG", cx, cy - r - 24, Draw.CYAN);

        // Zeilenweise füllen, gleiche Farben zu einem Streifen zusammenfassen.
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt(r * r - dy * dy);
            int start = -half;
            int color = colorAt(start, dy, r, n, size, rotation);
            for (int dx = -half + 1; dx <= half + 1; dx++) {
                int next = dx <= half ? colorAt(dx, dy, r, n, size, rotation) : 0;
                if (next != color) {
                    g.fill(cx + start, cy + dy, cx + dx, cy + dy + 1, color);
                    start = dx;
                    color = next;
                }
            }
        }

        for (int i = 0; i < n; i++) {
            double angle = Math.toRadians((i + 0.5) * size + rotation);
            int x = cx + (int) Math.round(Math.sin(angle) * r * 0.64);
            int y = cy - (int) Math.round(Math.cos(angle) * r * 0.64);
            g.drawCenteredString(font, font.plainSubstrByWidth(names.get(i), 52), x, y - 4, Draw.WHITE);
        }

        Draw.rounded(g, cx - 7, cy - 7, 14, 14, Draw.CYAN);
        // Zeiger oben
        for (int i = 0; i < 8; i++) {
            g.fill(cx - 7 + i, cy - r - 6 + i * 2, cx + 8 - i, cy - r - 4 + i * 2, Draw.WHITE);
        }
    }

    private static int colorAt(int dx, int dy, int r, int n, double size, double rotation) {
        if (dx * dx + dy * dy > (r - 3) * (r - 3)) {
            return Draw.CYAN; // Außenring
        }
        double screen = Math.toDegrees(Math.atan2(dx, -dy)); // 0 = oben, im Uhrzeigersinn
        double onWheel = ((screen - rotation) % 360 + 360) % 360;
        int slot = Math.min(n - 1, (int) (onWheel / size));
        if (n % 2 == 1 && slot == n - 1) {
            return 0xFF0E7490; // damit nicht zwei gleiche Farben nebeneinander liegen
        }
        return slot % 2 == 0 ? 0xFF1D4ED8 : 0xFF0B1224;
    }

    private static void winner(GuiGraphics g, Font font, Giveaway giveaway, long now) {
        String name = giveaway.winnerName();
        int w = 170;
        int x = g.guiWidth() - w - 8;
        int y = 20; // darüber steht die Sellmacro-Anzeige
        List<String> chat = giveaway.winnerChat();
        int lines = 0;
        for (String message : chat) {
            lines += Math.min(2, font.split(Component.literal(message), w - 16).size());
        }
        Draw.window(g, x, y, w, 126 + Math.max(1, lines) * 10);

        g.drawCenteredString(font, "§l★ GEWINNER ★", x + w / 2, y + 7, Draw.CYAN);
        int px = x + w / 2 - 32;
        Draw.card(g, px - 2, y + 18, 68, 68, Draw.CARD, Draw.BLUE);
        Identifier avatar = Avatars.get(name);
        if (avatar != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, avatar, px, y + 20, 0, 0,
                    Avatars.SIZE, Avatars.SIZE, Avatars.SIZE, Avatars.SIZE);
        } else {
            g.drawCenteredString(font, "§l" + name.substring(0, 1).toUpperCase(), x + w / 2, y + 48, Draw.WHITE);
        }
        g.drawCenteredString(font, "§l" + name, x + w / 2, y + 91, Draw.WHITE);
        g.drawString(font, "Chat (" + giveaway.chatSecondsLeft(now) + "s)", x + 8, y + 106, Draw.BLUE, true);

        int lineY = y + 118;
        if (chat.isEmpty()) {
            g.drawString(font, "Warte auf Nachricht...", x + 8, lineY, Draw.GRAY, true);
        }
        for (String message : chat) {
            var split = font.split(Component.literal(message), w - 16);
            for (int i = 0; i < Math.min(2, split.size()); i++) {
                g.drawString(font, split.get(i), x + 8, lineY, Draw.WHITE, true);
                lineY += 10;
            }
        }
    }
}
