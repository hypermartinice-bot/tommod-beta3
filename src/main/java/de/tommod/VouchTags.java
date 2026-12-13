package de.tommod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

/** Zeigt die Bewertung über dem Namen der Spieler an. */
final class VouchTags {
    private final Map<UUID, ArmorStand> tags = new HashMap<>();
    private ClientLevel level;

    void tick(Minecraft client) {
        if (client.level != level) {
            tags.clear();
            level = client.level;
        }
        if (level == null) {
            return;
        }
        Set<UUID> seen = new HashSet<>();
        for (Player player : level.players()) {
            Vouches.Type type = Vouches.get(player.getScoreboardName());
            // Wer schleicht oder unsichtbar ist, bekommt nichts, sonst würde man ihn verraten.
            if (type == null || player == client.player || player.isInvisible() || player.isDiscrete()) {
                continue;
            }
            seen.add(player.getUUID());
            double y = player.getY() + player.getBbHeight() + 0.8;
            ArmorStand tag = tags.get(player.getUUID());
            if (tag == null || tag.isRemoved()) {
                tag = Stands.spawn(level, player.getX(), y, player.getZ());
                tags.put(player.getUUID(), tag);
            }
            tag.setPos(player.getX(), y - Stands.NAME_OFFSET, player.getZ());
            tag.setCustomName(Component.literal(type.tag));
        }
        tags.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) {
                return false;
            }
            Stands.discard(level, entry.getValue());
            return true;
        });
    }
}
