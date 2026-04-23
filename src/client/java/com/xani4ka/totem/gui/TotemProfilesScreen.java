package com.xani4ka.totem.gui;

import com.xani4ka.totem.TotemProfile;
import com.xani4ka.totem.TotemProfileService;
import com.xani4ka.totem.Xani4kaTotemClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

public final class TotemProfilesScreen extends Screen {
    private final Screen parent;
    private final TotemProfileService service;

    private List<TotemProfile> profiles = List.of();
    private int selectedIndex;
    private TextFieldWidget nameField;
    private TextFieldWidget descriptionField;

    public TotemProfilesScreen(Screen parent) {
        super(Text.literal("Xani4ka Totem"));
        this.parent = parent;
        this.service = Xani4kaTotemClient.getProfileService();
    }

    @Override
    protected void init() {
        reloadProfiles();

        int centerX = this.width / 2;
        int top = 42;
        int buttonWidth = 150;
        int smallWidth = 72;

        this.nameField = new TextFieldWidget(this.textRenderer, centerX - 152, top + 76, 304, 20, Text.literal("Profile name"));
        this.nameField.setMaxLength(64);
        this.nameField.setText(getSelectedProfile().name());
        this.addSelectableChild(this.nameField);

        this.descriptionField = new TextFieldWidget(this.textRenderer, centerX - 152, top + 104, 304, 20, Text.literal("Description"));
        this.descriptionField.setMaxLength(120);
        this.descriptionField.setText(getSelectedProfile().description());
        this.addSelectableChild(this.descriptionField);

        addDrawableChild(ButtonWidget.builder(Text.literal("< Prev"), button -> selectRelative(-1))
            .dimensions(centerX - 152, top, smallWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Next >"), button -> selectRelative(1))
            .dimensions(centerX + 80, top, smallWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Activate"), button -> {
                service.applyProfile(getSelectedProfile().id());
                reloadAndRefreshFields();
            })
            .dimensions(centerX - 152, top + 136, buttonWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Open Profile Folder"), button -> service.openProfileFolder(getSelectedProfile()))
            .dimensions(centerX + 2, top + 136, buttonWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Create Empty"), button -> {
                service.createProfile("New profile");
                reloadAndRefreshFields();
            })
            .dimensions(centerX - 152, top + 160, buttonWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Duplicate"), button -> {
                service.duplicateProfile(getSelectedProfile().id());
                reloadAndRefreshFields();
            })
            .dimensions(centerX + 2, top + 160, buttonWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Save Name/Desc"), button -> {
                TotemProfile selected = getSelectedProfile();
                service.renameProfile(selected.id(), nameField.getText(), descriptionField.getText());
                reloadAndRefreshFields();
            })
            .dimensions(centerX - 152, top + 184, buttonWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Delete"), button -> {
                service.deleteProfile(getSelectedProfile().id());
                reloadAndRefreshFields();
            })
            .dimensions(centerX + 2, top + 184, buttonWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Open Profiles Folder"), button -> service.openProfilesFolder())
            .dimensions(centerX - 152, top + 208, buttonWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Open Active Pack"), button -> service.openActivePackFolder())
            .dimensions(centerX + 2, top + 208, buttonWidth, 20)
            .build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> close())
            .dimensions(centerX - 60, this.height - 28, 120, 20)
            .build());
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);

        TotemProfile selected = getSelectedProfile();
        TotemProfile active = service.getActiveProfile();
        int centerX = this.width / 2;
        int top = 42;

        context.drawCenteredTextWithShadow(this.textRenderer, this.title, centerX, 16, 0xFFFFFF);
        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.literal("Active: " + active.name()).formatted(Formatting.GOLD),
            centerX,
            28,
            0xFFFFFF
        );

        context.drawCenteredTextWithShadow(
            this.textRenderer,
            Text.literal("Selected " + (selectedIndex + 1) + "/" + profiles.size() + ": " + selected.name()).formatted(Formatting.AQUA),
            centerX,
            top + 28,
            0xFFFFFF
        );

        context.drawTextWithShadow(this.textRenderer, Text.literal("Texture: " + statusText(selected.hasTexture())), centerX - 152, top + 52, 0xFFFFFF);
        context.drawTextWithShadow(this.textRenderer, Text.literal("Sound: " + statusText(selected.hasSound())), centerX + 16, top + 52, 0xFFFFFF);
        context.drawTextWithShadow(this.textRenderer, Text.literal("ID: " + selected.id()).formatted(Formatting.GRAY), centerX - 152, top + 240, 0xFFFFFF);
        context.drawTextWithShadow(this.textRenderer, Text.literal("Files: drop `totem.png` and `use_totem.ogg`").formatted(Formatting.DARK_GRAY), centerX - 152, top + 254, 0xFFFFFF);
    }

    private void selectRelative(int delta) {
        if (profiles.isEmpty()) {
            return;
        }

        selectedIndex = Math.floorMod(selectedIndex + delta, profiles.size());
        service.selectProfile(getSelectedProfile().id());
        updateFieldsFromSelection();
    }

    private void reloadProfiles() {
        profiles = service.listProfiles();
        String selectedId = service.getSelectedProfileId();
        selectedIndex = 0;
        for (int index = 0; index < profiles.size(); index++) {
            if (profiles.get(index).id().equals(selectedId)) {
                selectedIndex = index;
                break;
            }
        }
    }

    private TotemProfile getSelectedProfile() {
        if (profiles.isEmpty()) {
            return service.getActiveProfile();
        }
        return profiles.get(selectedIndex);
    }

    private void reloadAndRefreshFields() {
        reloadProfiles();
        updateFieldsFromSelection();
    }

    private void updateFieldsFromSelection() {
        TotemProfile selected = getSelectedProfile();
        if (nameField != null) {
            nameField.setText(selected.name());
        }
        if (descriptionField != null) {
            descriptionField.setText(selected.description());
        }
    }

    private static String statusText(boolean value) {
        return value ? "loaded" : "vanilla";
    }
}
