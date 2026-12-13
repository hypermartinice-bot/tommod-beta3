package de.tommod;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Lädt Twitch-Profilbilder über unavatar.io (ohne Login, begrenzt auf wenige Abrufe pro Tag). */
final class Avatars {
    static final int SIZE = 64;
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(8))
            .build();
    // Wert null heißt: wird geladen oder gibt es nicht.
    private static final Map<String, Identifier> LOADED = new HashMap<>();

    private Avatars() {
    }

    static Identifier get(String name) {
        return LOADED.get(name.toLowerCase(Locale.ROOT));
    }

    static void load(String name) {
        String login = name.toLowerCase(Locale.ROOT);
        if (LOADED.containsKey(login) || !login.matches("[a-z0-9_]{1,25}")) {
            return;
        }
        LOADED.put(login, null);
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://unavatar.io/twitch/" + login + "?fallback=false"))
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "TomMod")
                .build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).thenAccept(response -> {
            if (response.statusCode() != 200) {
                return;
            }
            try {
                BufferedImage source = ImageIO.read(new ByteArrayInputStream(response.body()));
                if (source == null) {
                    return;
                }
                BufferedImage scaled = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = scaled.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(source, 0, 0, SIZE, SIZE, null);
                g.dispose();
                Minecraft.getInstance().execute(() -> register(login, scaled));
            } catch (Exception ignored) {
                // dann wird nur der Anfangsbuchstabe angezeigt
            }
        });
    }

    private static void register(String login, BufferedImage picture) {
        if (!LOADED.containsKey(login)) {
            return; // Giveaway wurde inzwischen beendet
        }
        NativeImage image = new NativeImage(SIZE, SIZE, false);
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                image.setPixel(x, y, picture.getRGB(x, y));
            }
        }
        Identifier id = Identifier.fromNamespaceAndPath("tommod", "avatar/" + login);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "tommod avatar", image));
        LOADED.put(login, id);
    }

    static void clear() {
        for (Identifier id : LOADED.values()) {
            if (id != null) {
                Minecraft.getInstance().getTextureManager().release(id);
            }
        }
        LOADED.clear();
    }
}
