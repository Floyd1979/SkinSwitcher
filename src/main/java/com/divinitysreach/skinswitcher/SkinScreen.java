package com.divinitysreach.skinswitcher;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

public class SkinScreen extends Screen {

    private static final int ROW_H = 22;
    private static final int LIST_TOP = 44;
    private static final int LIST_W = 200;

    private static boolean slim = false;

    private final Screen parent;
    private final Path folder;
    private List<Path> skins = new ArrayList<>();
    private Path selected;
    private int page = 0;
    private boolean busy = false;
    private Component status = Component.empty();

    public SkinScreen(Screen parent) {
        super(Component.literal("Skins"));
        this.parent = parent;
        this.folder = net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath().resolve("skins");
    }

    @Override
    protected void init() {
        if (skins.isEmpty()) scan();

        int perPage = perPage();
        int pages = Math.max(1, (skins.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        int left = width / 2 - LIST_W / 2;

        for (int i = 0; i < perPage; i++) {
            int idx = page * perPage + i;
            if (idx >= skins.size()) break;
            Path p = skins.get(idx);
            String name = shorten(p.getFileName().toString().replaceFirst("(?i)\\.png$", ""), 30);
            Component label = p.equals(selected)
                ? Component.literal("> " + name + " <").withStyle(ChatFormatting.YELLOW)
                : Component.literal(name);
            addRenderableWidget(Button.builder(label, b -> { selected = p; rebuildWidgets(); })
                .bounds(left, LIST_TOP + i * ROW_H, LIST_W, 20).build());
        }

        int cx = width / 2;
        int row1 = height - 74, row2 = height - 50, row3 = height - 26;

        addRenderableWidget(Button.builder(Component.literal("Model: " + (slim ? "Slim" : "Classic")), b -> {
            slim = !slim;
            rebuildWidgets();
        }).bounds(cx - 154, row1, 150, 20).build());

        Button apply = addRenderableWidget(Button.builder(Component.literal("Apply Skin"), b -> apply())
            .bounds(cx + 4, row1, 150, 20).build());
        apply.active = selected != null && !busy;

        addRenderableWidget(Button.builder(Component.literal("Open Folder"), b -> openFolder())
            .bounds(cx - 154, row2, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Refresh"), b -> { scan(); rebuildWidgets(); })
            .bounds(cx - 50, row2, 100, 20).build());
        Button reset = addRenderableWidget(Button.builder(Component.literal("Reset to Default"), b -> reset())
            .bounds(cx + 54, row2, 100, 20).build());
        reset.active = !busy;

        Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; rebuildWidgets(); })
            .bounds(cx - 154, row3, 40, 20).build());
        prev.active = page > 0;
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
            .bounds(cx - 100, row3, 200, 20).build());
        Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; rebuildWidgets(); })
            .bounds(cx + 114, row3, 40, 20).build());
        next.active = page < pages - 1;
    }

    private int perPage() {
        return Math.max(1, (height - 74 - 18 - LIST_TOP) / ROW_H);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
        if (skins.isEmpty()) {
            g.centeredText(font, Component.literal("No skins found. Put 64x64 .png files in:").withStyle(ChatFormatting.GRAY),
                width / 2, LIST_TOP + 4, 0xFFFFFFFF);
            g.centeredText(font, Component.literal(folder.toString()).withStyle(ChatFormatting.GRAY),
                width / 2, LIST_TOP + 16, 0xFFFFFFFF);
            g.centeredText(font, Component.literal("(or drag and drop them onto this window)").withStyle(ChatFormatting.DARK_GRAY),
                width / 2, LIST_TOP + 28, 0xFFFFFFFF);
        } else {
            g.centeredText(font, Component.literal("Pick a skin, then Apply").withStyle(ChatFormatting.GRAY),
                width / 2, 26, 0xFFFFFFFF);
        }
        g.centeredText(font, status, width / 2, height - 88, 0xFFFFFFFF);
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        int copied = 0;
        try {
            Files.createDirectories(folder);
            for (Path p : paths) {
                if (!p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) continue;
                Files.copy(p, folder.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                copied++;
            }
        } catch (IOException e) {
            SkinSwitcherClient.LOGGER.warn("Could not copy dropped skins", e);
        }
        setStatus(Component.literal("Added " + copied + " skin(s)").withStyle(ChatFormatting.GREEN));
        scan();
        rebuildWidgets();
    }

    private void scan() {
        List<Path> found = new ArrayList<>();
        try {
            Files.createDirectories(folder);
            try (Stream<Path> s = Files.list(folder)) {
                s.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    .sorted((a, b) -> a.getFileName().toString().compareToIgnoreCase(b.getFileName().toString()))
                    .forEach(found::add);
            }
        } catch (IOException e) {
            SkinSwitcherClient.LOGGER.warn("Could not list skins folder", e);
        }
        skins = found;
        if (selected != null && !skins.contains(selected)) selected = null;
    }

    private void apply() {
        if (selected == null || busy) return;
        String problem = SkinApi.validate(selected);
        if (problem != null) {
            setStatus(Component.literal("Can't use that skin: " + problem).withStyle(ChatFormatting.RED));
            return;
        }
        String name = selected.getFileName().toString();
        try {
            run(SkinApi.upload(token(), selected, slim), "Skin changed to " + name);
        } catch (IOException e) {
            setStatus(Component.literal("Can't read file").withStyle(ChatFormatting.RED));
        }
    }

    private void reset() {
        if (busy) return;
        run(SkinApi.reset(token()), "Skin reset to default");
    }

    private void run(CompletableFuture<HttpResponse<String>> future, String successMsg) {
        busy = true;
        setStatus(Component.literal("Uploading...").withStyle(ChatFormatting.GRAY));
        rebuildWidgets();
        future.whenComplete((res, err) -> minecraft.execute(() -> {
            busy = false;
            if (err != null) {
                SkinSwitcherClient.LOGGER.warn("Skin request failed", err);
                setStatus(Component.literal("Network error, try again").withStyle(ChatFormatting.RED));
            } else if (res.statusCode() / 100 == 2) {
                setStatus(Component.literal(successMsg + ". Rejoin to see it in game.").withStyle(ChatFormatting.GREEN));
            } else if (res.statusCode() == 401) {
                setStatus(Component.literal("Session expired, restart your launcher and try again").withStyle(ChatFormatting.RED));
            } else if (res.statusCode() == 429) {
                setStatus(Component.literal("Too many changes, wait a minute and try again").withStyle(ChatFormatting.RED));
            } else {
                SkinSwitcherClient.LOGGER.warn("Skin request returned {}: {}", res.statusCode(), res.body());
                setStatus(Component.literal("Mojang rejected it (HTTP " + res.statusCode() + ")").withStyle(ChatFormatting.RED));
            }
            rebuildWidgets();
        }));
    }

    private String token() {
        return minecraft.getUser().getAccessToken();
    }

    private void openFolder() {
        try {
            Files.createDirectories(folder);
            String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
            String[] cmd = os.contains("win") ? new String[]{"explorer", folder.toString()}
                : os.contains("mac") ? new String[]{"open", folder.toString()}
                : new String[]{"xdg-open", folder.toString()};
            new ProcessBuilder(cmd).start();
        } catch (IOException e) {
            setStatus(Component.literal("Couldn't open folder: " + folder).withStyle(ChatFormatting.RED));
        }
    }

    private void setStatus(Component c) {
        status = c;
    }

    private static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
