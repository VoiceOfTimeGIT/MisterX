package io.github.voiceoftimegit.misterx;

import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

final class Finale {
    static final net.minecraft.resources.Identifier KEY=Archive.id("finale");
    private static final String MARK="misterx.trinity";
    private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("MisterX"),
        BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.PROGRESS);
    private final Map<UUID,Integer> hits=new HashMap<>();
    private IronGolem body;
    private int step,cycle,move=-1;
    private final Nightmare attacks=new Nightmare();
    private boolean exhausted() { return move==2 && step>=110; }
    private Vec3 aim=Vec3.ZERO;

    private static BlockPos pos(CompoundTag d,String k) { return BlockPos.of(d.getLongOr(k,0)); }
    private static int phase(CompoundTag d) { return d.getIntOr("phase",0); }
    private static boolean inside(CompoundTag d,ServerPlayer p) {
        return d.contains("arena") && p.isAlive() && !p.isSpectator() && p.level()==p.level().getServer().overworld()
            && p.position().distanceToSqr(Vec3.atBottomCenterOf(pos(d,"arena")))<19*19
            && Math.abs(p.getY()-pos(d,"arena").getY())<12;
    }
    private static void send(ServerPlayer p,String name,BlockPos b) { Link.send(p,new Link.Event("5/"+name,b)); }

    static String goal(MinecraftServer s,ServerPlayer p,long t) {
        var d=s.getCommandStorage().get(KEY);
        if(phase(d)==4) return d.contains("returned")?"":d.contains("serum")?"Розділення":"Тиша";
        if(t<104000 || s.getCommandStorage().get(FourthDay.KEY).contains("lab/"+p.getUUID()))
            return FourthDay.goal(s,p,t);
        if(!inside(d,p)) return t<108000?"Повернись до лікарні • 18:00":"У холі лікарні • ПКМ по темному склу";
        return switch(phase(d)) {
            case 1 -> "МісісМ • уникай печаток\n"+(d.contains("used1")?"Доведи її до 50%":"Білий король • ПКМ");
            case 2 -> "МістерО • відведи погляд\n"+(d.contains("used2")?"Зруйнуй його оболонку":"Чорний король • ПКМ");
            default -> d.contains("serum")?"X-29 діє • звільни хлопця":"Введи X-29 • ПКМ впритул\n"+(d.contains("used3")?"Або переможи зброєю":"Спогад • ПКМ проти спазмів");
        };
    }

    Finale() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{ body=null; attacks.reset(); move=-1; bar.removeAllPlayers(); hits.clear(); step=cycle=0; });
        UseBlockCallback.EVENT.register((player,l,h,hit)->{
            if(!(player instanceof ServerPlayer p)||p.isSpectator()||!p.isAlive()||l.getOverworldClockTime()<108000) return InteractionResult.PASS;
            var s=p.level().getServer();
            var d=s.getCommandStorage().get(KEY);
            var b=hit.getBlockPos();
            var rel=b.subtract(pos(d,"gate"));
            if(l!=s.overworld()||!d.contains("gate")||phase(d)==4||rel.getX()!=0||rel.getZ()!=0||
                rel.getY()<0||rel.getY()>2||!l.getBlockState(b).is(Blocks.TINTED_GLASS)||
                p.getEyePosition().distanceToSqr(Vec3.atCenterOf(b))>36) return InteractionResult.PASS;
            if(!d.contains("arena")) {
                var center=Arena.build(p.level(),b);
                if(center==null) {
                    p.sendSystemMessage(Component.literal("Немає вільного місця для арени."));
                    return InteractionResult.FAIL;
                }
                d.putLong("arena",center.asLong());
                int max=600+200*Math.min(2,(int)p.level().players().stream().filter(q->!q.isSpectator()&&q!=p).count());
                d.putInt("max",max);
                d.putFloat("hp",max);
                d.putInt("phase",1);
            }
            s.getCommandStorage().set(KEY,d);
            FourthDay.warp(p,pos(d,"arena").offset(0,0,-11));
            send(p,"enter"+phase(d),b);
            return InteractionResult.SUCCESS;
        });
        UseItemCallback.EVENT.register((p,l,h)->use(p,h));
        UseEntityCallback.EVENT.register((p,l,h,e,hit)->e==body?use(p,h):InteractionResult.PASS);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e,source,amount)->{
            if(e instanceof Nightmare.Target t) {
                if(source.getEntity() instanceof ServerPlayer p && inside(p.level().getServer().getCommandStorage().get(KEY),p)) {
                    boolean arrow=source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow;
                    if(attacks.breakTarget(t,p,arrow)) Link.all(p.level().getServer(),"5/shatter");
                }
                return false;
            }
            if(!(e instanceof IronGolem)||!e.entityTags().contains(MARK)) return true;
            if(e==body && source.getEntity() instanceof ServerPlayer p && amount>0) {
                var s=p.level().getServer();
                var d=s.getCommandStorage().get(KEY);
                int now=s.getTickCount();
                if(inside(d,p)&&now-hits.getOrDefault(p.getUUID(),-20)>=9 && phase(d)<4) {
                    hits.put(p.getUUID(),now);
                    damage(s,d,Math.min(amount,45)*(d.contains("serum")?2:1)*(exhausted()?1.5f:1));
                    s.getCommandStorage().set(KEY,d);
                }
            }
            return false;
        });
    }

    private InteractionResult use(Player player,InteractionHand hand) {
        if(!(player instanceof ServerPlayer p)||body==null) return InteractionResult.PASS;
        var s=p.level().getServer();
        var d=s.getCommandStorage().get(KEY);
        if(!inside(d,p)) return InteractionResult.PASS;
        int f=phase(d);
        var stack=p.getItemInHand(hand);
        if(f==3 && stack.is(Archive.SERUM) && !d.contains("serum") && p.distanceToSqr(body)<25) {
            stack.shrink(1);
            d.putBoolean("serum",true);
            Link.all(s,"5/serum");
        } else if(f>=1&&f<=3&&stack.is(f==1?Archive.KING:f==2?Archive.BLACK:Archive.MEMORY)&&!d.contains("used"+f)) {
            d.putBoolean("used"+f,true);
            attacks.clear();
            move=-1;
            d.remove("ultimateAge");
            step=-120;
            Link.all(s,"5/break"+f);
        } else return InteractionResult.PASS;
        s.getCommandStorage().set(KEY,d);
        return InteractionResult.SUCCESS;
    }

    private void damage(MinecraftServer s,CompoundTag d,float amount) {
        int f=phase(d),max=d.getIntOr("max",600);
        float hp=d.getFloatOr("hp",max)-amount;
        s.overworld().sendParticles(ParticleTypes.CRIT,body.getX(),body.getY()+3,body.getZ(),20,1,1,1,.16);
        if(hp<=(f==1?max/2:0)) {
            hp=f==1?max/2:f==2?max:0;
            d.putInt("phase",++f);
            attacks.reset(); move=-1; cycle=0; step=-35; d.remove("ultimateAge");
            if(f==4) {
                body.discard(); body=null; bar.removeAllPlayers();
                d.putLong("end",s.overworld().getGameTime());
                Link.all(s,d.contains("serum")?"5/free":"5/silence");
            } else Link.all(s,"5/enter"+f);
        }
        d.putFloat("hp",hp);
    }

    private void tick(MinecraftServer s) {
        var l=s.overworld();
        long t=l.getOverworldClockTime();
        var store=s.getCommandStorage();
        var d=store.get(KEY);
        if(t<96000&&!d.contains("arena")) return;
        var door=Hospital.entrance(s).orElse(null);
        if(door==null) return;
        var old=d.copy();
        for(var p:l.players()) {
            for(int cue:new int[]{99000,102000,106000,108000})
                if(t>=cue&&t<cue+400&&!d.contains(cue+"/"+p.getUUID())) {
                    d.putBoolean(cue+"/"+p.getUUID(),true);
                    send(p,""+cue,door);
                }
            if(t>=108000&&t<120000&&phase(d)!=4&&p.isSleeping()) p.stopSleepInBed(true,true);
        }
        if(t>=108000&&phase(d)!=4&&l.hasChunkAt(door)&&s.getTickCount()%10==0) {
            if(!d.contains("gate")) {
                var gate=Arena.gate(l,door);
                if(gate!=null) d.putLong("gate",gate.asLong());
            }
            if(d.contains("gate")) {
                var b=pos(d,"gate");
                for(int i=0;i<3;i++) if(l.isEmptyBlock(b.above(i)))
                    l.setBlockAndUpdate(b.above(i),Blocks.TINTED_GLASS.defaultBlockState());
                l.sendParticles(ParticleTypes.REVERSE_PORTAL,b.getX()+.5,b.getY()+1.5,b.getZ()+.5,55,.5,1,.6,.05);
            }
        }
        var party=l.players().stream().filter(p->inside(d,p)).toList();
        for(var p:List.copyOf(bar.getPlayers())) if(!party.contains(p)) bar.removePlayer(p);
        var ref=s.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        boolean hold=t>=119960&&t<120000&&!party.isEmpty()&&phase(d)<4;
        if(hold&&!s.clockManager().getInstance(ref).isPaused()) {
            s.clockManager().setPaused(ref,true); d.putBoolean("hold",true);
        } else if(!hold&&d.contains("hold")) {
            s.clockManager().setPaused(ref,false); d.remove("hold");
        }
        if(phase(d)==4) {
            long elapsed=l.getGameTime()-d.getLongOr("end",0);
            if(elapsed>=180) {
                if(!d.contains("returned")) {
                    Link.all(s,"5/left");
                    d.putBoolean("returned",true);
                }
                for(var p:party) FourthDay.warp(p,door.offset(0,0,3));
            }
        } else if(!party.isEmpty()) fight(s,d,party);
        else if(body!=null) { attacks.clear(); move=-1; body.discard(); body=null; step=0; }
        if(!old.equals(d)) store.set(KEY,d);
    }

    private void fight(MinecraftServer s,CompoundTag d,List<ServerPlayer> party) {
        var l=s.overworld();
        var center=Vec3.atBottomCenterOf(pos(d,"arena"));
        if(body==null||body.isRemoved()) {
            var found=l.getEntitiesOfClass(IronGolem.class,new AABB(pos(d,"arena")).inflate(19),e->e.entityTags().contains(MARK));
            if(!found.isEmpty()) body=found.getFirst();
            else {
                body=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);
                body.addTag(MARK);
                body.setNoAi(true); body.setSilent(true); body.setInvisible(true); body.setPersistenceRequired();
                body.getAttribute(Attributes.SCALE).setBaseValue(2.3);
                body.setPos(center); l.addFreshEntity(body);
            }
            attacks.clear(); move=-1; step=0;
        }
        if(!body.isInvisible()) body.addEffect(new net.minecraft.world.effect.MobEffectInstance(
            net.minecraft.world.effect.MobEffects.INVISIBILITY,-1,0,false,false,false));
        if(body.position().distanceToSqr(center)>15*15 || Math.abs(body.getY()-center.y)>1) body.setPos(center);
        int f=phase(d);
        boolean weak=d.contains("serum");
        int max=d.getIntOr("max",600);
        float hp=d.getFloatOr("hp",max);
        bar.setColor(f==1?BossEvent.BossBarColor.PURPLE:f==2?BossEvent.BossBarColor.RED:BossEvent.BossBarColor.BLUE);
        bar.setName(Component.literal((f==1?"I • МісісМ":f==2?"II • МістерО":"III • МістерХ")+"   "+(int)Math.ceil(hp)+" / "+max));
        bar.setProgress(hp/max);
        var target=party.get(Math.floorMod(cycle,party.size()));
        var delta=target.position().subtract(body.position()).multiply(1,0,1);
        var origin=pos(d,"arena");
        if(f==3 && step>=0 && hp<=max*.3f && !d.contains("ultimate")) {
            d.putBoolean("ultimate",true);
            d.putInt("ultimateAge",0);
            attacks.clear();
        }
        if(d.contains("ultimateAge")) {
            move=3;
            step=d.getIntOr("ultimateAge",0);
            if(step>=(weak?140:300)) {
                d.remove("ultimateAge");
                move=-1; step=-20;
            }
        }
        if(step==0 && move!=3) move=attacks.draw();
        if(move==2) {
            switch(f) {
                case 1 -> attacks.hands(l,party,target,origin,body,d,step);
                case 2 -> attacks.eyes(l,party,origin,body,step);
                case 3 -> attacks.fissures(l,party,origin,body,step,weak?.5f:1);
            }
        }
        bar.setDarkenScreen(move==3);
        if(move==3) attacks.trinity(party,origin,body,step,weak);
        if(step<=0||step>65) aim=delta.normalize();
        if(step==0) {
            for(var p:party) send(p,"warn"+f+move,p.blockPosition());
        }
        if(move<2&&step>70&&delta.length()>2.6) {
            var next=body.position().add(aim.scale(.095));
            if(next.distanceTo(center)<14) body.setPos(next);
        }
        if(f==2&&move==1&&step>=40&&step<51) {
            var next=body.position().add(aim.scale(.85));
            if(next.distanceTo(center)<14) body.setPos(next);
        }
        body.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
        for(var p:party) {
            bar.addPlayer(p);
            if(step%2==0) send(p,"b"+f+Math.max(0,move),new BlockPos(body.getId(),step,(int)body.getYRot()));
            double range=p.distanceTo(body);
            boolean hit=false;
            if(f==1 && move==0) hit=step==40 && range<7;
            if(f==1 && move==1) hit=step==40 && range>6;
            if(f==2 && move==0) hit=step==40 && p.getViewVector(1).dot(body.position().add(0,3,0).subtract(p.getEyePosition()).normalize())>.45;
            if(f==2 && move==1) hit=step>=40&&step<51&&range<3.2;
            if(f==3 && move==0) hit=(step==40||step==54||step==68)&&range<6;
            if(f==3 && move==1) hit=step>=40&&step<=70&&Math.abs(range-(step-40)*.65)<.55&&p.onGround();
            if(hit) p.hurtServer(l,l.damageSources().mobAttack(body),(weak?.5f:1)*(f==3&&move==0?5:9));
        }
        if(move==3) d.putInt("ultimateAge",++step);
        else if(++step>=(move==2 && f==3?190:110)) {
            attacks.clear();
            step=0; cycle++;
        }
        if(weak&&s.getTickCount()%20==0&&hp>1) damage(s,d,Math.min(7,hp-1));
    }
}
