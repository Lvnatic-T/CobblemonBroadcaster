package me.novoro.cobblemonbroadcaster.mixin.safari;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import me.novoro.cobblemonbroadcaster.events.SafariEvent;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "maxigregrze.cobblesafari.block.misc.HauntedMonitorBlock", remap = false)
public abstract class HauntedMonitorBlockMixin {

    @Unique
    private static final ThreadLocal<ServerPlayerEntity> broadcaster$user = new ThreadLocal<>();

    // spawnRotom doesn't receive the player who used the monitor
    @WrapMethod(method = {"method_55766", "onUse"}, remap = false, require = 0)
    private ActionResult broadcaster$onUse(BlockState state, World world, BlockPos pos, PlayerEntity player,
                                           BlockHitResult hit, Operation<ActionResult> original) {
        if (!(player instanceof ServerPlayerEntity user)) return original.call(state, world, pos, player, hit);

        ServerPlayerEntity previous = broadcaster$user.get();
        broadcaster$user.set(user);
        try {
            return original.call(state, world, pos, player, hit);
        } finally {
            if (previous == null) broadcaster$user.remove();
            else broadcaster$user.set(previous);
        }
    }

    @Inject(method = "spawnRotom", at = @At("TAIL"), remap = false, require = 0)
    private static void broadcaster$onRotom(CallbackInfo ci, @Local PokemonEntity rotom) {
        ServerPlayerEntity player = broadcaster$user.get();
        if (player != null && rotom.getWorld() instanceof ServerWorld world && world.getEntity(rotom.getUuid()) == rotom) {
            SafariEvent.handleSpawn(rotom, player);
        }
    }
}
