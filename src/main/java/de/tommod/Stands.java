package de.tommod;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

/** Unsichtbare Rüstungsständer als Textzeilen, nur in deinem eigenen Spiel. */
final class Stands {
    // Ein Namensschild wird so weit über den Füßen des Rüstungsständers gezeichnet.
    static final double NAME_OFFSET = 2.475;
    private static int nextId = -787000;

    private Stands() {
    }

    static ArmorStand spawn(ClientLevel level, double x, double textY, double z) {
        ArmorStand stand = new ArmorStand(level, x, textY - NAME_OFFSET, z) {
            @Override
            public boolean isPickable() {
                return false; // nicht anklickbar, damit nichts an den Server geschickt wird
            }
        };
        stand.setId(nextId--);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.setCustomName(Component.literal(""));
        stand.setCustomNameVisible(true);
        level.addEntity(stand);
        return stand;
    }

    static void discard(ClientLevel level, ArmorStand stand) {
        if (level != null && !stand.isRemoved()) {
            level.removeEntity(stand.getId(), Entity.RemovalReason.DISCARDED);
        }
    }
}
