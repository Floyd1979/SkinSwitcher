package com.divinitysreach.skinswitcher;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Talks to the Minecraft Services skin endpoints using the game's own session token. */
public final class SkinApi {

    private static final String BASE = "https://api.minecraftservices.com/minecraft/profile/skins";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    private SkinApi() {}

    public static CompletableFuture<HttpResponse<String>> upload(String token, Path png, boolean slim) throws IOException {
        byte[] file = Files.readAllBytes(png);
        String boundary = "----SkinSwitcher" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        write(body, "--" + boundary + "\r\n"
            + "Content-Disposition: form-data; name=\"variant\"\r\n\r\n"
            + (slim ? "slim" : "classic") + "\r\n");
        write(body, "--" + boundary + "\r\n"
            + "Content-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\n"
            + "Content-Type: image/png\r\n\r\n");
        body.write(file);
        write(body, "\r\n--" + boundary + "--\r\n");

        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE))
            .timeout(Duration.ofSeconds(30))
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
            .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
            .build();
        return HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString());
    }

    public static CompletableFuture<HttpResponse<String>> reset(String token) {
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/active"))
            .timeout(Duration.ofSeconds(30))
            .header("Authorization", "Bearer " + token)
            .DELETE()
            .build();
        return HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString());
    }

    /** Returns null if the file is a valid 64x64 or 64x32 PNG, otherwise a reason. */
    public static String validate(Path png) {
        try {
            byte[] h = new byte[24];
            try (var in = Files.newInputStream(png)) {
                if (in.readNBytes(h, 0, 24) < 24) return "file too small";
            }
            if ((h[0] & 0xFF) != 0x89 || h[1] != 'P' || h[2] != 'N' || h[3] != 'G') return "not a PNG";
            int w = readInt(h, 16), ht = readInt(h, 20);
            if (w != 64 || (ht != 64 && ht != 32)) return "must be 64x64 or 64x32 (is " + w + "x" + ht + ")";
            return null;
        } catch (IOException e) {
            return "can't read file";
        }
    }

    private static int readInt(byte[] b, int o) {
        return ((b[o] & 0xFF) << 24) | ((b[o + 1] & 0xFF) << 16) | ((b[o + 2] & 0xFF) << 8) | (b[o + 3] & 0xFF);
    }

    private static void write(ByteArrayOutputStream out, String s) {
        out.writeBytes(s.getBytes(StandardCharsets.UTF_8));
    }
}
