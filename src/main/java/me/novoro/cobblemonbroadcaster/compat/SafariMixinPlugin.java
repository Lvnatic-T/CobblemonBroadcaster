package me.novoro.cobblemonbroadcaster.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import java.util.List;
import java.util.Set;

public class SafariMixinPlugin implements IMixinConfigPlugin {

    @Override
    public List<String> getMixins() {
        boolean supported = FabricLoader.getInstance().getModContainer("cobblesafari")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString().equals("0.4.1"))
                .orElse(false);
        return supported ? List.of("HauntedMonitorBlockMixin", "SubDungeonEncounterMixin") : List.of();
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}