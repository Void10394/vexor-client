package com.example.client.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 26.3: RenderType.create(String, RenderSetup) became package-private. */
@Environment(EnvType.CLIENT)
@Mixin(RenderType.class)
public interface AccessorRenderTypeFactory {
   @Invoker("create")
   static RenderType vexor$create(String name, RenderSetup setup) {
      throw new AssertionError();
   }
}