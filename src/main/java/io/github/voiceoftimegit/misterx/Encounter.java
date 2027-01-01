package io.github.voiceoftimegit.misterx;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

// The server calculates consequences. Clients only render their own projections.
final class Encounter {
    boolean chasing;
    private Vec3 pursuer,eyes;
    private int remaining,gaze;

    static Vec3 base(BlockPos pos,BlockPos door) {
        var rel=pos.subtract(door);
        int floor=rel.getY()>=6?6:rel.getY()<0?-6:0;
        int x=rel.getX(), z=rel.getZ();
        var point=Math.abs(x)>4?door.offset(x<0?-4:4,floor,4+8*Math.min(2,z/8))
            :door.offset(0,floor,z>10?3:14);
        return Vec3.atBottomCenterOf(point);
    }

    void observe(ServerPlayer p,BlockPos door) {
        eyes=base(p.blockPosition(),door).add(0,2.24,0);
        remaining=220;
        gaze=0;
    }

    void tick(MinecraftServer server,ServerPlayer p,BlockPos door,long time) {
        if (remaining>0 && time>=40000 && time<42000) {
            remaining--;
            var eye=p.getEyePosition();
            boolean looking=p.getViewVector(1).dot(eyes.subtract(eye).normalize())>.995 &&
                p.level().clip(new ClipContext(eye,eyes,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                    .getType()==HitResult.Type.MISS;
            if (!looking && gaze>0) remaining=0;
            if (looking && ++gaze>=40) {
                ThirdDay.change(server,p,15);
                remaining=0;
                for (int dx:new int[]{7,-7,6,-6}) {
                    var point=door.offset(dx,0,4);
                    if (p.position().distanceTo(Vec3.atBottomCenterOf(point))<5) continue;
                    if (p.level().isEmptyBlock(point) && p.level().isEmptyBlock(point.above())
                        && p.level().getBlockState(point.below()).isSolid()) {
                        p.teleportTo(point.getX()+.5,point.getY(),point.getZ()+.5);
                        Link.send(p,new Link.Event("displaced",door));
                        break;
                    }
                }
            }
        }
        if (!chasing || time<43000 || time>=45000) { pursuer=null; return; }
        if (pursuer==null) pursuer=p.position().subtract(Vec3.directionFromRotation(0,p.getYRot()).scale(9));
        var delta=p.position().subtract(pursuer);
        if (delta.length()>=1.15) {
            pursuer=pursuer.add(delta.normalize().scale(.088));
            return;
        }
        chasing=false;
        var key=Archive.id("second_day");
        var data=server.getCommandStorage().get(key);
        data.putBoolean(Campaign.personal(server,p,"caught"),true);
        server.getCommandStorage().set(key,data);
        if (!p.isCreative() && p.getHealth()>1) p.setHealth(Math.max(1,p.getHealth()-3));
        Link.send(p,new Link.Event("caught",door));
    }
}
