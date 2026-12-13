package de.tommod;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class TomModClient implements ClientModInitializer {
    /** Start-Taste des Spawner-Macros, anfangs nicht belegt. */
    static KeyMapping spawnerKey;
    static final SpawnerMacro SPAWNER = new SpawnerMacro();
    /** Taste des Sellmacros, auf deutschen Tastaturen die Z-Taste. */
    static KeyMapping sellKey;
    static final SellMacro SELL = new SellMacro();
    private final VouchTags vouchTags = new VouchTags();
    private boolean openRequested;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("tommod", "main"));
        spawnerKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.tommod.spawner", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));
        // GLFW benennt Tasten nach der US-Tastatur: dessen "Y" liegt da, wo bei uns "Z" steht.
        sellKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.tommod.sell", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, category));

        Vouches.load();
        SELL.load();

        // Bei offenem Menü kommen Tasten und Anzeige nicht normal an, deshalb hier extra.
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof AbstractContainerScreen)) {
                return;
            }
            ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
                if (client.player != null && SellMacro.isSellMenu(current) && sellKey.matches(event)) {
                    SELL.toggle(client);
                    return false;
                }
                return true;
            });
            ScreenEvents.afterRender(screen).register((current, graphics, mouseX, mouseY, delta) ->
                    SELL.renderBadge(graphics, sellKey));
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("tommod", "overlay"),
                (graphics, tickCounter) -> {
                    WheelHud.render(graphics);
                    SELL.renderBadge(graphics, sellKey);
                });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Erst öffnen, wenn sich der Chat nach dem Command geschlossen hat.
            if (openRequested && client.screen == null) {
                openRequested = false;
                client.setScreen(new TomMenu());
            }
            SPAWNER.tick(client, spawnerKey);
            SELL.tick(client, sellKey, SPAWNER);
            GiveawayManager.tick(client);
            vouchTags.tick(client);
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            registerOpen(dispatcher, "TomMod");
            registerOpen(dispatcher, "tommod");
            dispatcher.register(ClientCommandManager.literal("giveaway")
                    .then(ClientCommandManager.literal("end").executes(context -> {
                        boolean ended = GiveawayManager.end();
                        context.getSource().sendFeedback(Component.literal(
                                ended ? "§aGiveaway beendet." : "§cEs läuft gerade kein Giveaway."));
                        return 1;
                    })));
        });
    }

    private void registerOpen(CommandDispatcher<FabricClientCommandSource> dispatcher, String name) {
        dispatcher.register(ClientCommandManager.literal(name).executes(context -> {
            openRequested = true;
            return 1;
        }));
    }
}
