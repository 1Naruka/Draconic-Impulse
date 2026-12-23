package com.draconicimpulse.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import net.minecraftforge.fml.loading.FMLLoader;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;

public class DraconicMixinPlugin implements IMixinConfigPlugin {
    private boolean ironsLoaded;
    private boolean epicFightLoaded;
    private boolean ceIafLoaded;
    private boolean legacyIafLoaded;

    @Override
    public void onLoad(String mixinPackage) {
        var mods = FMLLoader.getLoadingModList();
        this.ironsLoaded = mods.getModFileById("irons_spellbooks") != null;
        this.epicFightLoaded = mods.getModFileById("epicfight") != null;
        this.ceIafLoaded = hasClassResource("com/iafenvoy/iceandfire/IceAndFire.class");
        this.legacyIafLoaded = !this.ceIafLoaded
                && hasClassResource("com/github/alexthe666/iceandfire/IceAndFire.class");
    }

    private static boolean hasClassResource(String resourcePath) {
        try (InputStream in = MixinService.getService().getResourceAsStream(resourcePath)) {
            if (in != null) {
                return true;
            }
        } catch (IOException ignored) {
        }
        ClassLoader cl = DraconicMixinPlugin.class.getClassLoader();
        return cl != null && cl.getResource(resourcePath) != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.startsWith("com.draconicimpulse.mixin.compat.irons.")) {
            return this.ironsLoaded;
        }
        if (mixinClassName.equals("com.draconicimpulse.mixin.compat.iafce.CeEpicFightMixin")) {
            return this.ceIafLoaded && this.epicFightLoaded;
        }
        if (mixinClassName.startsWith("com.draconicimpulse.mixin.compat.iafce.")) {
            return this.ceIafLoaded;
        }
        if (mixinClassName.startsWith("com.draconicimpulse.mixin.compat.iaf.")) {
            return this.legacyIafLoaded;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
