package com.xxsx.earth.physics.mixin;

import com.xxsx.earth.physics.PhysicalEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
public abstract class PhysicalVillagerMixin {
    @Inject(method = "updateTrades", at = @At("TAIL"))
    private void earthPhysicalSciences$addProfessionTrades(ServerLevel level, CallbackInfo ci) {
        Villager self = (Villager) (Object) this;
        if (self.getOffers().isEmpty()) {
            PhysicalEvents.addProfessionTrades(self, self.getVillagerData().level());
        }
    }
}

