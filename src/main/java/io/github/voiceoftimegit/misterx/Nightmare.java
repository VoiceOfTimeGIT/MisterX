package io.github.voiceoftimegit.misterx;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.phys.Vec3;

/** One set of targets and attack timings for the entire arena. */
final class Nightmare {
    static final class Target extends Pig {
        final UUID victim;
        boolean gripping;
        Target(ServerLevel l,BlockPos pos,UUID victim) {
            super(EntityTypes.PIG,l);
            this.victim=victim;
            setSilent(true); setNoAi(true); setNoGravity(true);
            getAttribute(Attributes.SCALE).setBaseValue(victim==null?2.6:1.45);
            addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,-1,0,false,false,false));
            setInvisible(true);
            setPos(Vec3.atBottomCenterOf(pos));
        }
        @Override public boolean shouldBeSaved() { return false; }
        @Override public boolean isPushable() { return false; }
        @Override public void push(net.minecraft.world.entity.Entity other) {}
    }
    private final List<Target> targets=new ArrayList<>();
    private final List<BlockPos> cracks=new ArrayList<>();
    private final List<Integer> deck=new ArrayList<>();
    private int last=-1;

    int draw() {
        if(deck.isEmpty()) {
            deck.addAll(List.of(0,1,2));
            do Collections.shuffle(deck); while(deck.getFirst()==last);
        }
        return last=deck.removeFirst();
    }
    void clear() {
        for(var target:targets) target.discard();
        targets.clear();
        cracks.clear();
    }
    void reset() { clear(); deck.clear(); last=-1; }

    boolean breakTarget(Target t,ServerPlayer p,boolean arrow) {
        if(!targets.contains(t) || t.isRemoved()) return false;
        if(t.victim==null ? !arrow : !t.gripping || t.victim.equals(p.getUUID())) return false;
        p.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME,t.getX(),t.getY()+.8,t.getZ(),22,.4,.4,.4,.04);
        t.discard();
        return true;
    }
    private void spawn(ServerLevel l,BlockPos pos,UUID victim) {
        var t=new Target(l,pos,victim);
        if(l.addFreshEntity(t)) targets.add(t);
    }
    private static void cue(List<ServerPlayer> party,String name,BlockPos pos) {
        var event=new Link.Event("5/"+name,pos);
        for(var p:party) Link.send(p,event);
    }
    private static boolean looking(ServerPlayer p,Vec3 at,double threshold) {
        return p.getViewVector(1).dot(at.subtract(p.getEyePosition()).normalize())>threshold;
    }
    private static void hit(ServerPlayer p,IronGolem boss,float amount) {
        p.hurtServer(p.level(),p.level().damageSources().mobAttack(boss),amount);
    }
    void hands(ServerLevel l,List<ServerPlayer> party,ServerPlayer target,BlockPos center,IronGolem boss,CompoundTag d,int age) {
        if(age==0) spawn(l,target.blockPosition().atY(center.getY()),target.getUUID());
        if(age>=100) { clear(); return; }
        for(var t:targets) {
            if(t.isRemoved()) continue;
            var p=party.stream().filter(q->q.getUUID().equals(t.victim)).findFirst().orElse(null);
            if(p==null || (age>=40 && t.distanceToSqr(p)>4)) { t.discard(); continue; }
            if(age%4==0) cue(party,"hand/"+age,t.blockPosition());
            if(age<40) continue;
            t.gripping=true;
            if(age==40) cue(party,"caught",t.blockPosition());
            if(p.distanceToSqr(t)>.015) p.teleportTo(t.getX(),t.getY(),t.getZ());
            p.setDeltaMovement(Vec3.ZERO);
            if(age%20==0) {
                float before=p.getHealth();
                hit(p,boss,3);
                float drain=Math.max(0,before-p.getHealth());
                d.putFloat("hp",Math.min(d.getIntOr("max",600),d.getFloatOr("hp",0)+drain*.5f));
            }
        }
    }
    void eyes(ServerLevel l,List<ServerPlayer> party,BlockPos center,IronGolem boss,int age) {
        if(age==0) for(int x:new int[]{-7,7}) for(int z:new int[]{-7,7})
            spawn(l,center.offset(x,3,z),null);
        if(age>=96) { clear(); return; }
        for(var t:targets) {
            if(t.isRemoved()) continue;
            if(age%4==0) cue(party,"eye/"+age,t.blockPosition());
        }
        if(age==80) for(var p:party) {
            for(var t:targets) if(!t.isRemoved() && looking(p,t.position().add(0,1.15,0),.9)) {
                hit(p,boss,8);
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,55,0,false,false));
                p.addEffect(new MobEffectInstance(MobEffects.NAUSEA,100,0,false,false));
                cue(List.of(p),"blind",p.blockPosition());
                break;
            }
        }
    }
    void fissures(ServerLevel l,List<ServerPlayer> party,BlockPos center,IronGolem boss,int age,float scale) {
        if(age==110) cue(party,"spent",center);
        if(age>=110) return;
        int tick=age%36;
        if(tick==0 && age<108) {
            cracks.clear();
            for(var p:party) cracks.add(p.blockPosition().atY(center.getY()));
            for(int i=0;i<10;i++) {
                double angle=l.getRandom().nextDouble()*Math.PI*2,r=14*Math.sqrt(l.getRandom().nextDouble());
                cracks.add(center.offset((int)(r*Math.sin(angle)),0,(int)(r*Math.cos(angle))));
            }
        }
        if(tick<30 && tick%5==0) for(var q:cracks) cue(party,"rift/"+tick,q);
        if(tick==30) {
            for(var q:cracks) l.sendParticles(ParticleTypes.EXPLOSION,q.getX()+.5,q.getY()+.35,q.getZ()+.5,4,.9,.25,.9,0);
            cue(party,"burst",center);
            for(var p:party) if(cracks.stream().anyMatch(q->p.position().distanceToSqr(Vec3.atBottomCenterOf(q))<6.25))
                hit(p,boss,10*scale);
            cracks.clear();
        }
    }

    void trinity(List<ServerPlayer> party,BlockPos center,IronGolem boss,int age,boolean weak) {
        int duration=weak?140:300;
        int tick=age%75;
        float scale=weak?.5f:1;
        double spread=Math.min(1,Math.min(age,duration-age)/16.);
        var origin=boss.blockPosition();
        for(int side:new int[]{-1,1}) {
            var end=center.offset(side*7,0,0);
            var at=BlockPos.containing(Vec3.atBottomCenterOf(origin).lerp(Vec3.atBottomCenterOf(end),spread));
            if(age%3==0) cue(party,(side<0?"mother":"father")+(weak?"X/":"/")+tick,at);
        }
        if(tick==0) cue(party,"together",center);
        for(var p:party) {
            if(tick==40 && p.distanceToSqr(Vec3.atBottomCenterOf(center.offset(-7,0,0)))<49) hit(p,boss,8*scale);
            if(tick==52 && looking(p,Vec3.atBottomCenterOf(center.offset(7,0,0)).add(0,4,0),.55)) hit(p,boss,7*scale);
            double range=p.distanceTo(boss);
            if((tick==24||tick==38||tick==52)&&range<5) hit(p,boss,4*scale);
            if(tick>=40&&Math.abs(range-(tick-40)*.65)<.55&&p.onGround()) hit(p,boss,8*scale);
        }
    }
}
