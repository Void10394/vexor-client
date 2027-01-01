package com.example.client.mixin;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin(ByteBufferBuilder.class)
public interface AccessorByteBufferBuilder {
   @Accessor("pointer")
   long vexor$pointer();

   @Accessor("generation")
   int vexor$generation();
}