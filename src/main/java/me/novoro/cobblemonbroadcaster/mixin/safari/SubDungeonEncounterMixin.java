package me.novoro.cobblemonbroadcaster.mixin.safari;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.llamalad7.mixinextras.sugar.Local;
import me.novoro.cobblemonbroadcaster.events.SafariEvent;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.UUID;

@Pseudo
@Mixin(targets = "maxigregrze.cobblesafari.dungeon.sub.SubDungeonEncounter", remap = false)
public abstract class SubDungeonEncounterMixin {

    @Inject(method = "resolve", at = @At("RETURN"), remap = false, require = 0)
    private static void broadcaster$onEncounter(CallbackInfoReturnable<UUID> cir, @Local(argsOnly = true) ServerWorld world,
                                                @Local(argsOnly = true) ServerPlayerEntity player) {
        UUID id = cir.getReturnValue();
        if (id != null && world.getEntity(id) instanceof PokemonEntity pokemon
                && pokemon.getCommandTags().contains("cobblesafari_sub_encounter")) {
            SafariEvent.handleSpawn(pokemon, player);
        }
    }
}