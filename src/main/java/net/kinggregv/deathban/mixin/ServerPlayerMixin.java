package net.kinggregv.deathban.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.kinggregv.deathban.DeathBan;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	/** The death message is read first: by the end of die() the game has forgotten what killed the player. */
	@Inject(method = "die", at = @At("HEAD"))
	private void deathban$howTheyDied(DamageSource source, CallbackInfo ci, @Share("how") LocalRef<Component> how) {
		how.set(((ServerPlayer) (Object) this).getCombatTracker().getDeathMessage());
	}

	/** At the end, so items drop, statistics count and the death message is sent as usual. */
	@Inject(method = "die", at = @At("TAIL"))
	private void deathban$ban(DamageSource source, CallbackInfo ci, @Share("how") LocalRef<Component> how) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		DeathBan.died(self.level().getServer(), self, how.get());
	}
}
