package de.tommod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

final class Server {
    private Server() {
    }

    static boolean onHugoSmp(Minecraft client) {
        ServerData server = client.getCurrentServer();
        return client.level != null && server != null && HugoSmp.isHugoHost(server.ip);
    }
}
