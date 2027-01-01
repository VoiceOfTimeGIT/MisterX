package io.github.voiceoftimegit.misterx.mixin;

import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
abstract class NightFog {
    @Inject(method="setupFog",at=@At("RETURN"))
    private void misterx$mist(CallbackInfoReturnable<FogData> result) {
        var l=net.minecraft.client.Minecraft.getInstance().level;
        if (l==null || l.dimension()!=net.minecraft.world.level.Level.OVERWORLD) return;
        long t=l.getOverworldClockTime();
        if (t<84000 || t>=95500) return;
        var fog=result.getReturnValue();
        float a=Math.min(1,Math.min(t-84000,95500-t)/350f);
        fog.environmentalEnd+=a*(Math.min(30,fog.environmentalEnd)-fog.environmentalEnd);
        fog.environmentalStart=Math.min(fog.environmentalStart,fog.environmentalEnd*.35f);
        fog.skyEnd=Math.min(fog.skyEnd,fog.environmentalEnd);
        fog.color=new org.joml.Vector4f(fog.color).lerp(new org.joml.Vector4f(.32f,.048f,.056f,1),a*.88f);
    }
}
