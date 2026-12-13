package de.tommod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/** Mehrzeiliges Hologramm vor dem Spieler. */
class Hologram {
    private static final double LINE_HEIGHT = 0.27;

    private final List<ArmorStand> stands = new ArrayList<>();
    private ClientLevel level;
    private Vec3 anchor; // unterste Zeile

    void update(Minecraft client, List<String> lines) {
        if (client.level == null || client.player == null) {
            return;
        }
        if (client.level != level) {
            // Neue Welt oder Dimension: Hologramm neu vor dem Spieler aufstellen.
            stands.clear();
            level = client.level;
            Vec3 look = client.player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
            anchor = client.player.position().add(flat.x * 4, 0.6, flat.z * 4);
        }
        // Bei anderer Zeilenzahl oder entfernten Ständern alles neu aufbauen.
        if (stands.size() != lines.size() || stands.stream().anyMatch(Entity::isRemoved)) {
            removeStands();
            for (int i = 0; i < lines.size(); i++) {
                // Von unten nach oben wachsen, damit nichts im Boden verschwindet.
                double y = anchor.y + (lines.size() - 1 - i) * LINE_HEIGHT;
                stands.add(Stands.spawn(level, anchor.x, y, anchor.z));
            }
        }
        for (int i = 0; i < lines.size(); i++) {
            stands.get(i).setCustomName(Component.literal(lines.get(i)));
        }
    }

    private void removeStands() {
        stands.forEach(stand -> Stands.discard(level, stand));
        stands.clear();
    }

    void remove() {
        removeStands();
        level = null;
    }
}
