package com.xani4ka.totem.mixin;

import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(GameOptions.class)
public interface GameOptionsAccessor {
    @Accessor("resourcePacks")
    List<String> xani4kaTotem$getResourcePacks();

    @Accessor("incompatibleResourcePacks")
    List<String> xani4kaTotem$getIncompatibleResourcePacks();
}
