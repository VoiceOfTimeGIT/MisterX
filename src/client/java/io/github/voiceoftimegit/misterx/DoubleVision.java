package io.github.voiceoftimegit.misterx;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;

// Negative IDs and a separate profile keep projections out of real player state.
final class DoubleVision {
    private record Pose(Vec3 position,float yaw,float pitch,boolean crouch) {}
    private final Deque<Pose> history=new ArrayDeque<>();
    private RemotePlayer copy;
    private final Watcher eyes=new Watcher();
    private Vec3 origin,anchor;
    private int age,turn;
    private float facing;
    private boolean finale;
    void start(Minecraft mc,Vec3 pos,boolean carrier) {
        clear();
        var self=mc.player;
        var source=carrier?self:mc.level.players().stream().filter(p->p!=self).findFirst().orElse(self);
        var remote=carrier || source!=self?null:mc.player.connection.getOnlinePlayers().stream()
            .filter(info->!info.getProfile().id().equals(self.getUUID())).findFirst().orElse(null);
        var skin=remote==null?source.getSkin():remote.getSkin();
        String name=carrier?"НАСТУПНИЙ НОСІЙ":source.getGameProfile().name();
        if (remote!=null) name=remote.getProfile().name();
        if (source!=self || remote!=null) mc.gui.hud.getChat().addClientSystemMessage(Component.literal("<"+name+(mc.level.getOverworldClockTime()>=72000?"> Іди за мною. Я дещо знайшов. Віддай мені сироватку.":"> Відчини.")));
        copy=new RemotePlayer(mc.level,new GameProfile(UUID.randomUUID(),name)) {
            @Override public PlayerSkin getSkin() { return skin; }
            @Override public void tick() { setOldPosAndRot(); }
        };
        int id=-29000;
        while (mc.level.getEntity(id)!=null) id--;
        copy.setId(id);
        copy.setPos(pos);
        for (var slot:EquipmentSlot.values()) if (slot.getType()==EquipmentSlot.Type.HAND || slot.getType()==EquipmentSlot.Type.HUMANOID_ARMOR)
            copy.setItemSlot(slot,source.getItemBySlot(slot).copy());
        origin=self.position();
        anchor=pos;
        facing=self.getYRot()+180;
        copy.yBodyRot=copy.yHeadRot=copy.yHeadRotO=copy.yBodyRotO=facing;
        copy.setYRot(facing);
        copy.setOldPosAndRot();
        mc.level.addEntity(copy);
        finale=carrier;
        age=turn=0;
    }
    boolean tick(Minecraft mc) {
        if (copy==null) return false;
        var p=mc.player;
        age++;
        if (copy.level()!=mc.level || age>380) { clear(); return false; }
        if (finale) {
            copy.setXRot(Math.max(0,50-age));
            if (age>65) copy.setPos(anchor.lerp(p.position(),Math.min(1,(age-65)/14.0)));
            if (age==47) eyes.whiteEyes(mc,copy.position(),facing);
            if (age>=47) eyes.move(copy.position());
            if (age>=79) { clear(); return true; }
        } else {
            history.add(new Pose(p.position(),p.getYRot(),p.getXRot(),p.isShiftKeyDown()));
            if (history.size()>20 && turn==0) {
                var pose=history.remove();
                copy.setPos(anchor.subtract(pose.position.subtract(origin).multiply(1,-1,1)));
                copy.setXRot(pose.pitch);
                copy.setShiftKeyDown(pose.crouch);
                copy.yHeadRot=pose.yaw+180;
            }
            if (turn>0 || copy.distanceTo(p)<3) {
                copy.yHeadRot=facing+Math.min(180,++turn*18);
                if (turn>=18) { clear(); return true; }
            }
        }
        return false;
    }
    void clear() {
        eyes.clear();
        history.clear();
        if (copy!=null && copy.level() instanceof ClientLevel level && level.getEntity(copy.getId())==copy)
            level.removeEntity(copy.getId(),Entity.RemovalReason.DISCARDED);
        copy=null;
    }
}
