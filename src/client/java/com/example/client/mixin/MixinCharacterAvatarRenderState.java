package com.example.client.mixin;

import net.vexor.client.module.impl.render.character.CharacterHolder;
import net.vexor.client.module.impl.render.character.WornCharacter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Environment(EnvType.CLIENT)
@Mixin(AvatarRenderState.class)
public abstract class MixinCharacterAvatarRenderState implements CharacterHolder {
   @Unique
   private WornCharacter vexor$character;
   @Unique
   private float vexor$seat;

   @Override
   public WornCharacter vexor$character() {
      return this.vexor$character;
   }

   @Override
   public void vexor$setCharacter(WornCharacter character) {
      this.vexor$character = character;
   }

   @Override
   public float vexor$seat() {
      return this.vexor$seat;
   }

   @Override
   public void vexor$setSeat(float knee) {
      this.vexor$seat = knee;
   }
}
