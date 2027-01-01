package com.example.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Liest lastAccess der privaten Vanilla-Klasse GameProfileInfo (fuer die stabile Sortierung). */
@Mixin(targets = "net.minecraft.server.players.CachedUserNameToIdResolver$GameProfileInfo")
public interface AccessorUserCacheProfileInfo {
   @Accessor("lastAccess")
   long vexor$lastAccess();
}
