package com.example.client.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 26.3 (Time Changer): write access to a client world clock. */
@Environment(EnvType.CLIENT)
@Mixin(ClientClockManager.ClientClockInstance.class)
public interface AccessorClientClockInstance {
   @Accessor("totalTicks")
   void vexor$setTotalTicks(long ticks);

   @Accessor("partialTick")
   void vexor$setPartialTick(float partialTick);
}