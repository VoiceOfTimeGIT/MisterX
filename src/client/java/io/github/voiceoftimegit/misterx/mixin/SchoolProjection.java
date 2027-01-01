package io.github.voiceoftimegit.misterx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.voiceoftimegit.misterx.Schoolboy;
import io.github.voiceoftimegit.misterx.Trinity;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DisplayRenderer.BlockDisplayRenderer.class)
abstract class SchoolProjection {
    @Unique private static final java.util.Map<BlockDisplayEntityRenderState,Trinity.Frame> misterx$frames=Collections.synchronizedMap(new WeakHashMap<>());
    @Unique private static final Set<BlockDisplayEntityRenderState> misterx$actors=
        Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/Display$BlockDisplay;Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;F)V",at=@At("TAIL"))
    private void misterx$extract(Display.BlockDisplay entity,BlockDisplayEntityRenderState state,float tick,CallbackInfo ci) {
        if(entity instanceof Trinity.Anchor a) misterx$frames.put(state,a.frame); else misterx$frames.remove(state);
        if (entity instanceof Schoolboy.Anchor) misterx$actors.add(state);
        else misterx$actors.remove(state);
    }

    @Inject(method="submitInner(Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IF)V",at=@At("HEAD"),cancellable=true)
    private void misterx$draw(BlockDisplayEntityRenderState state,PoseStack pose,SubmitNodeCollector nodes,int light,float tick,CallbackInfo ci) {
        var frame=misterx$frames.get(state);
        if(frame!=null) { frame.draw(pose,nodes,state.ageInTicks); ci.cancel(); return; }
        if (!misterx$actors.contains(state)) return;
        Schoolboy.draw(pose,nodes,state.ageInTicks);
        ci.cancel();
    }
}
