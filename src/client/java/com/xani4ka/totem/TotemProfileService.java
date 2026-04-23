package com.xani4ka.totem;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Util;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class TotemProfileService {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path rootDir = FabricLoader.getInstance().getConfigDir().resolve("xani4ka_totem");
    private final Path profilesDir = rootDir.resolve("profiles");
    private final Path configPath = rootDir.resolve("config.json");
    private final ActivePackManager activePackManager = new ActivePackManager();

    private TotemConfig config = new TotemConfig();

    public void initialize() {
        try {
            Files.createDirectories(profilesDir);
            ensureBuiltinProfile();
            loadConfig();
            if (findProfile(config.activeProfileId).isPresent()) {
                applyProfile(config.activeProfileId);
            } else {
                config.activeProfileId = "vanilla";
                config.selectedProfileId = "vanilla";
                saveConfig();
                activePackManager.applyProfile(getVanillaProfile());
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to initialize Xani4ka Totem", exception);
        }
    }

    public List<TotemProfile> listProfiles() {
        List<TotemProfile> profiles = new ArrayList<>();
        profiles.add(getVanillaProfile());

        try (var stream = Files.list(profilesDir)) {
            stream.filter(Files::isDirectory)
                .filter(path -> !"vanilla".equals(path.getFileName().toString()))
                .map(this::readProfile)
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing(TotemProfile::name, String.CASE_INSENSITIVE_ORDER))
                .forEach(profiles::add);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to list profiles", exception);
        }

        return profiles;
    }

    public Optional<TotemProfile> findProfile(String id) {
        if (id == null || id.isBlank() || "vanilla".equals(id)) {
            return Optional.of(getVanillaProfile());
        }

        return readProfile(profilesDir.resolve(id));
    }

    public TotemProfile getActiveProfile() {
        return findProfile(config.activeProfileId).orElseGet(this::getVanillaProfile);
    }

    public String getSelectedProfileId() {
        return config.selectedProfileId;
    }

    public Path getProfilesDir() {
        return profilesDir;
    }

    public Path getActivePackDir() {
        return activePackManager.getActivePackDir();
    }

    public TotemProfile createProfile(String rawName) {
        String name = rawName == null || rawName.isBlank() ? "New profile" : rawName.trim();
        String id = nextAvailableId(slugify(name));
        Path dir = profilesDir.resolve(id);

        try {
            Files.createDirectories(dir);
            writeProfileMetadata(new ProfileMetadata(id, name, "Drop totem.png and/or use_totem.ogg here", Instant.now().toString()), dir.resolve("profile.json"));
            writeInstructions(dir);
            config.selectedProfileId = id;
            saveConfig();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to create profile", exception);
        }

        return findProfile(id).orElseThrow();
    }

    public TotemProfile duplicateProfile(String id) {
        TotemProfile source = findProfile(id).orElseThrow();
        if (source.builtin()) {
            return createProfile("Custom copy");
        }

        String newId = nextAvailableId(source.id() + "_copy");
        Path newDir = profilesDir.resolve(newId);

        try {
            copyDirectory(source.directory(), newDir);
            ProfileMetadata metadata = readMetadata(newDir.resolve("profile.json")).orElse(new ProfileMetadata(newId, source.name(), source.description(), Instant.now().toString()));
            writeProfileMetadata(new ProfileMetadata(newId, source.name() + " Copy", metadata.description(), Instant.now().toString()), newDir.resolve("profile.json"));
            config.selectedProfileId = newId;
            saveConfig();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to duplicate profile", exception);
        }

        return findProfile(newId).orElseThrow();
    }

    public void renameProfile(String id, String newName, String newDescription) {
        TotemProfile profile = findProfile(id).orElseThrow();
        if (profile.builtin()) {
            return;
        }

        try {
            writeProfileMetadata(
                new ProfileMetadata(
                    profile.id(),
                    newName == null || newName.isBlank() ? profile.name() : newName.trim(),
                    newDescription == null ? "" : newDescription.trim(),
                    Instant.now().toString()
                ),
                profile.metadataPath()
            );
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to save profile metadata", exception);
        }
    }

    public void deleteProfile(String id) {
        TotemProfile profile = findProfile(id).orElseThrow();
        if (profile.builtin()) {
            return;
        }

        try {
            deleteDirectory(profile.directory());
            if (id.equals(config.activeProfileId)) {
                applyProfile("vanilla");
            }
            if (id.equals(config.selectedProfileId)) {
                config.selectedProfileId = "vanilla";
                saveConfig();
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to delete profile", exception);
        }
    }

    public void applyProfile(String id) {
        TotemProfile profile = findProfile(id).orElseGet(this::getVanillaProfile);
        activePackManager.applyProfile(profile);
        config.activeProfileId = profile.id();
        config.selectedProfileId = profile.id();
        saveConfig();
    }

    public void selectProfile(String id) {
        config.selectedProfileId = id;
        saveConfig();
    }

    public void openProfilesFolder() {
        Util.getOperatingSystem().open(profilesDir.toFile());
    }

    public void openProfileFolder(TotemProfile profile) {
        Util.getOperatingSystem().open(profile.directory().toFile());
    }

    public void openActivePackFolder() {
        Util.getOperatingSystem().open(activePackManager.getActivePackDir().toFile());
    }

    private void ensureBuiltinProfile() throws IOException {
        Path vanillaDir = profilesDir.resolve("vanilla");
        Files.createDirectories(vanillaDir);
        if (!Files.exists(vanillaDir.resolve("profile.json"))) {
            writeProfileMetadata(new ProfileMetadata("vanilla", "Vanilla", "Disables the generated pack and uses the default totem.", Instant.now().toString()), vanillaDir.resolve("profile.json"));
            writeInstructions(vanillaDir);
        }
    }

    private void loadConfig() throws IOException {
        if (!Files.exists(configPath)) {
            saveConfig();
            return;
        }

        try (Reader reader = Files.newBufferedReader(configPath, StandardCharsets.UTF_8)) {
            TotemConfig loaded = GSON.fromJson(reader, TotemConfig.class);
            if (loaded != null) {
                config = loaded;
            }
        }
    }

    private void saveConfig() {
        try {
            Files.createDirectories(rootDir);
            try (Writer writer = Files.newBufferedWriter(configPath, StandardCharsets.UTF_8)) {
                GSON.toJson(config, writer);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to save config", exception);
        }
    }

    private Optional<TotemProfile> readProfile(Path directory) {
        if (!Files.isDirectory(directory)) {
            return Optional.empty();
        }

        Path metadataPath = directory.resolve("profile.json");
        ProfileMetadata metadata = readMetadata(metadataPath).orElse(new ProfileMetadata(
            directory.getFileName().toString(),
            directory.getFileName().toString(),
            "",
            Instant.now().toString()
        ));

        return Optional.of(new TotemProfile(
            metadata.id(),
            metadata.name(),
            metadata.description(),
            directory,
            Files.exists(directory.resolve("totem.png")),
            Files.exists(directory.resolve("use_totem.ogg")),
            "vanilla".equals(metadata.id())
        ));
    }

    private Optional<ProfileMetadata> readMetadata(Path metadataPath) {
        if (!Files.exists(metadataPath)) {
            return Optional.empty();
        }

        try (Reader reader = Files.newBufferedReader(metadataPath, StandardCharsets.UTF_8)) {
            return Optional.ofNullable(GSON.fromJson(reader, ProfileMetadata.class));
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read metadata from " + metadataPath, exception);
        }
    }

    private void writeProfileMetadata(ProfileMetadata metadata, Path target) throws IOException {
        try (Writer writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            GSON.toJson(metadata, writer);
        }
    }

    private void writeInstructions(Path dir) throws IOException {
        String text = """
            Xani4ka Totem profile

            Files you can drop here:
            - totem.png       -> overrides minecraft:textures/item/totem_of_undying.png
            - use_totem.ogg   -> overrides minecraft:sounds/item/totem/use_totem.ogg
            - pack.png        -> optional icon shown for the generated active pack

            Workflow:
            1. Put your files here.
            2. Open Mod Menu -> Xani4ka Totem.
            3. Select the profile and press Activate.
            """;
        Files.writeString(dir.resolve("README.txt"), text, StandardCharsets.UTF_8);
    }

    private TotemProfile getVanillaProfile() {
        Path directory = profilesDir.resolve("vanilla");
        return new TotemProfile("vanilla", "Vanilla", "Disables the generated pack and uses the default totem.", directory, false, false, true);
    }

    private String nextAvailableId(String baseId) {
        String safeBaseId = (baseId == null || baseId.isBlank()) ? "profile" : baseId;
        String candidate = safeBaseId;
        int index = 2;
        while (Files.exists(profilesDir.resolve(candidate))) {
            candidate = safeBaseId + "_" + index;
            index++;
        }
        return candidate;
    }

    private static String slugify(String value) {
        return value.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "_")
            .replaceAll("^_+|_+$", "");
    }

    private static void copyDirectory(Path source, Path target) throws IOException {
        try (var stream = Files.walk(source)) {
            for (Path path : stream.toList()) {
                Path relative = source.relativize(path);
                Path targetPath = target.resolve(relative);
                if (Files.isDirectory(path)) {
                    Files.createDirectories(targetPath);
                } else {
                    Files.createDirectories(targetPath.getParent());
                    Files.copy(path, targetPath, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }

        try (var stream = Files.walk(directory)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException exception) {
                    throw new RuntimeException(exception);
                }
            });
        } catch (RuntimeException exception) {
            if (exception.getCause() instanceof IOException ioException) {
                throw ioException;
            }
            throw exception;
        }
    }

    private record ProfileMetadata(String id, String name, String description, String updatedAt) {
    }
}
