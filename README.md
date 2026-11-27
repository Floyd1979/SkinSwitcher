# Skin Switcher

A client-side Fabric mod for Minecraft 26.3 that lets you change your skin from the pause menu.

## Usage

1. Put your skin `.png` files in the `skins` folder inside your game directory (`.minecraft/skins/`). The folder is created the first time you open the screen. You can also drag and drop skin files onto the game window while the Skins screen is open.
2. Press **Esc** in game and click the **Skins** button in the top-left corner.
3. Pick a skin, set the model to **Classic** or **Slim**, and click **Apply Skin**.

Other buttons:

- **Reset to Default** - goes back to the default skin.
- **Open Folder** - opens the skins folder.
- **Refresh** - reloads the list after adding files.

Skins must be 64x64 or 64x32 PNG files.

## How it works

The mod uploads the skin to your Minecraft account through Mojang's skin service, using the session the game is already logged in with. It is the same as changing your skin on minecraft.net, so the new skin shows everywhere, not just on one server. Rejoin a world or server to see the change on your own player.

Servers do not need the mod.

## Requirements

- Minecraft 26.3
- Fabric Loader 0.20.1 or newer
- Fabric API 0.166.2+26.3

## Building

Requires JDK 25.

```
./gradlew build
```

The jar is written to `build/libs/`.

## Author

Floyd79
