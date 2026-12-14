package com.kragnoth.hallmarked.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.kragnoth.hallmarked.gamble.MountebankTrades;
import com.kragnoth.hallmarked.registry.HMRegistries;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;

/**
 * 26.1.2: VillagerTradesEvent is gone (trades are data: villager_trade / trade_set). The Mountebank's offers are
 * still built from the parcel data, here, when the villager reaches a level (see MountebankTrades.offersFor).
 */
@Mixin(Villager.class)
public abstract class VillagerTradesMixin {
    @Inject(method = "updateTrades", at = @At("HEAD"), cancellable = true)
    private void hallmarked$mountebankTrades(ServerLevel level, CallbackInfo ci) {
        Villager self = (Villager) (Object) this;
        VillagerData data = self.getVillagerData();
        if (!data.profession().is(HMRegistries.MOUNTEBANK.getKey())) return;
        self.getOffers().addAll(MountebankTrades.offersFor(data.level(), self.getRandom()));
        ci.cancel();
    }
}
