package io.github.voiceoftimegit.misterx;

import com.mojang.math.Transformation;
import io.github.voiceoftimegit.misterx.mixin.BlockAccess;
import io.github.voiceoftimegit.misterx.mixin.DisplayAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

// Client-only displays have no AI, name plate or server-side collision.
final class Watcher {
    private final List<Display.BlockDisplay> parts = new ArrayList<>();
    private Vec3 feet;
    private int remaining;
    private int gaze;

    private boolean preview;
    private boolean scripted;

    void start(boolean preview) {
        clear();
        this.preview = preview;
        remaining = preview ? 200 : 600;
    }

    private boolean visible(Minecraft mc, Vec3 point) {
        return mc.level.clip(new ClipContext(mc.player.getEyePosition(), point,
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS;
    }

    void tick(Minecraft mc) {
        if (remaining <= 0) return;
        if (--remaining == 0) {
            if (preview && parts.isEmpty()) {
                mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Немає вільного місця для силуету. Спробуй на відкритій місцевості."));
            }
            clear();
            return;
        }
        if (parts.isEmpty()) {
            if (remaining % 10 == 9) search(mc);
            return;
        }
        if (scripted) return;
        Vec3 target = feet.add(0, 1.45, 0);
        Vec3 direction = target.subtract(mc.player.getEyePosition());
        if (parts.getFirst().level() != mc.level || direction.length() < 4 || direction.length() > 65) {
            clear();
            return;
        }
        boolean looking = mc.player.getViewVector(1).dot(direction.normalize()) > .9986 && visible(mc, target);
        gaze = looking ? gaze + 1 : 0;
        if (!preview && gaze >= 40) clear();
    }

    private void search(Minecraft mc) {
        var player = mc.player;
        for (int i = 0; i < 16; i++) {
            float offset = (i % 2 == 0 ? 1 : -1) * (preview ? i : 6 + i);
            Vec3 point = player.position().add(Vec3.directionFromRotation(0, player.getYRot()+offset)
                .scale(preview ? 10 + i % 4 : 18 + player.getRandom().nextInt(7)));
            BlockPos column = BlockPos.containing(point);
            if (!mc.level.hasChunkAt(column)) continue;
            int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            BlockPos base = new BlockPos(column.getX(), y, column.getZ());
            Vec3 center = Vec3.atBottomCenterOf(base);
            if (Math.abs(y-player.getY()) > 5 || !mc.level.getBlockState(base.below()).isSolid()
                    || !mc.level.isEmptyBlock(base) || !mc.level.isEmptyBlock(base.above())
                    || !mc.level.isEmptyBlock(base.above(2))
                    || !visible(mc, center.add(0, 1.45, 0)) || !visible(mc, center.add(0, .65, 0))) continue;
            appear(mc, center, preview ? 200 : 600);
            return;
        }
    }

    void appear(Minecraft mc, Vec3 center, int duration) {
        clear();
        var player = mc.player;
        feet = center;
        remaining = duration;
        float yaw = (float) Math.toDegrees(Math.atan2(center.x-player.getX(), player.getZ()-center.z));
        part(mc.level, yaw, 0, 1.88f, .54f, .54f, .5f);
        part(mc.level, yaw, 0, .92f, .54f, .97f, .3f);
        for (int side : new int[] {-1, 1}) {
            part(mc.level, yaw, side*.36f, .66f, .19f, 1.2f, .25f);
            part(mc.level, yaw, side*.15f, 0, .24f, .93f, .26f);
        }
    }

    void project(Minecraft mc, Vec3 at, int ticks, int role) {
        if (role==4) { boy(mc,at,ticks); return; }
        appear(mc,at,ticks);
        scripted = true;
        if (role==3) {
            float angle=parts.getFirst().getYRot();
            clear(); feet=at; remaining=ticks; scripted=true;
            part(mc.level,angle,0,.24f,.46f,.74f,.32f);
            part(mc.level,angle,0,.93f,.51f,.51f,.51f);
            for (int side:new int[]{-1,1}) part(mc.level,angle,.15f*side,0,.22f,.26f,.64f);
            return;
        }
        float yaw = parts.getFirst().getYRot();
        if (role == 1) {
            part(mc.level,yaw,0,1.9f,.24f,.98f,.24f);
            part(mc.level,yaw,0,2.8f,.55f,.54f,.53f);
            part(mc.level,yaw,0,.25f,.91f,.78f,.45f);
            part(mc.level,yaw,.18f,1.83f,.58f,.54f,.54f);
        } else if (role == 2) {
            part(mc.level,yaw,0,2.35f,.54f,.33f,.5f);
            for (int side : new int[]{-1,1}) {
                part(mc.level,yaw,side*.12f,2.22f,.08f,.065f,.53f);
                ((BlockAccess) parts.getLast()).misterx$block(Blocks.SEA_LANTERN.defaultBlockState());
            }
        }
    }

    void whiteEyes(Minecraft mc,Vec3 point,float yaw) {
        clear();
        feet=point;
        for (int side:new int[]{-1,1}) {
            part(mc.level,yaw,side*.125f,1.60f,.12f,.06f,.59f);
            ((BlockAccess)parts.getLast()).misterx$block(Blocks.SEA_LANTERN.defaultBlockState());
        }
    }

    void move(Vec3 point) {
        feet = point;
        for (var part : parts) part.setPos(point);
    }

    private void part(ClientLevel level, float yaw, float x, float y, float w, float h, float d) {
        var block = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
        int id = -10000;
        while (level.getEntity(id) != null) id--;
        block.setId(id);
        block.setPos(feet);
        block.setYRot(yaw);
        block.setOldPosAndRot();
        ((BlockAccess) block).misterx$block(Blocks.CONCRETE.black().defaultBlockState());
        ((DisplayAccess) block).misterx$transform(new Transformation(
            new Vector3f(x-w/2, y, -d/2), null, new Vector3f(w, h, d), null));
        level.addEntity(block);
        parts.add(block);
    }

    void clear() {
        for (var part : parts) {
            if (part.level() instanceof ClientLevel level && level.getEntity(part.getId()) == part) {
                level.removeEntity(part.getId(), Entity.RemovalReason.DISCARDED);
            }
        }
        parts.clear();
        scripted = false;
        remaining = gaze = 0;
    }
    private void boy(Minecraft mc,Vec3 at,int ticks) {
        clear();
        feet=at; remaining=ticks; scripted=true;
        float yaw=(float)Math.toDegrees(Math.atan2(at.x-mc.player.getX(),mc.player.getZ()-at.z));
        var face=Blocks.DYED_TERRACOTTA.white();
        var jacket=Blocks.STAINED_GLASS.blue();
        for (int side:new int[]{-1,1}) {
            color(mc,yaw,side*.105f,0,.19f,.55f,.22f,Blocks.CONCRETE.gray());
            color(mc,yaw,side*.29f,.51f,.15f,.6f,.22f,jacket);
            color(mc,yaw,side*.29f,.4f,.15f,.12f,.21f,face);
        }
        color(mc,yaw,0,.52f,.42f,.59f,.24f,jacket);
        color(mc,yaw,0,.59f,.13f,.53f,.25f,Blocks.CONCRETE.white());
        color(mc,yaw,0,1.1f,.45f,.43f,.44f,face);
        color(mc,yaw,0,1.46f,.48f,.13f,.49f,Blocks.CONCRETE.brown());
        for (int side:new int[]{-1,1}) color(mc,yaw,side*.103f,1.29f,.065f,.055f,.46f,Blocks.CONCRETE.black());
        for (var part:parts) part.setGlowingTag(true);
    }
    private void color(Minecraft mc,float yaw,float x,float y,float w,float h,float d,net.minecraft.world.level.block.Block block) {
        part(mc.level,yaw,x,y,w,h,d);
        ((BlockAccess)parts.getLast()).misterx$block(block.defaultBlockState());
    }
}
