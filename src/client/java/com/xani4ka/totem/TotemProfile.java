package com.xani4ka.totem;

import java.nio.file.Path;

public record TotemProfile(
    String id,
    String name,
    String description,
    Path directory,
    boolean hasTexture,
    boolean hasSound,
    boolean builtin
) {
    public Path texturePath() {
        return directory.resolve("totem.png");
    }

    public Path soundPath() {
        return directory.resolve("use_totem.ogg");
    }

    public Path metadataPath() {
        return directory.resolve("profile.json");
    }
}
