package io.github.voiceoftimegit.misterx;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;

final class ThirdDay {
    static final net.minecraft.resources.Identifier KEY=Archive.id("third_day");
    private record Knock(BlockPos door,long start) {}
    private final Map<ServerPlayer,Knock> knocks=new WeakHashMap<>();
    private final Map<ServerPlayer,BlockPos> touched=new WeakHashMap<>();
    private record Gaze(Vec3 direction,long start) {}
    private final Map<ServerPlayer,Gaze> eyes=new WeakHashMap<>();

    ThirdDay() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        UseItemCallback.EVENT.register((player,level,hand)->{
            var stack=player.getItemInHand(hand);
            if (!stack.is(Archive.BOTTLE) || player.isSpectator() || level.getOverworldClockTime()<48000)
                return InteractionResult.PASS;
            if (player instanceof ServerPlayer p && level instanceof ServerLevel world && world==world.getServer().overworld()) {
                var store=world.getServer().getCommandStorage();
                var data=store.get(KEY);
                String until="drink/"+p.getUUID();
                if (world.getGameTime()>=data.getLongOr(until,0)) {
                    stack.shrink(1);
                    infect(data,p,25);
                    data.putLong(until,world.getGameTime()+1200);
                    store.set(KEY,data);
                    send(p,"drink",p.blockPosition());
                }
            }
            return InteractionResult.SUCCESS;
        });
        UseBlockCallback.EVENT.register((player,level,hand,hit)->{
            if (!(player instanceof ServerPlayer p) || p.isSpectator() || !(level instanceof ServerLevel world))
                return InteractionResult.PASS;
            var server=world.getServer();
            if (world!=server.overworld()) return InteractionResult.PASS;
            var door=Hospital.entrance(server).orElse(null);
            var pos=hit.getBlockPos();
            var knock=knocks.get(p);
            if (knock!=null && pos.getX()==knock.door.getX() && pos.getZ()==knock.door.getZ()
                && Math.abs(pos.getY()-knock.door.getY())<=1 && world.getBlockState(pos).getBlock() instanceof DoorBlock)
                touched.put(p,knock.door);
            if (door==null || !pos.equals(door.offset(13,-6,19)) || !world.getBlockState(pos).is(Blocks.POLISHED_BLACKSTONE))
                return InteractionResult.PASS;
            var data=server.getCommandStorage().get(KEY);
            if (!data.contains("captive")) return InteractionResult.PASS;
            release(server,data,door);
            server.getCommandStorage().set(KEY,data);
            return InteractionResult.SUCCESS;
        });
    }

    static BlockPos file(BlockPos entrance,int index) { return entrance.offset(index==9?-14:14,-5,22); }
    private static void send(ServerPlayer p,String name,BlockPos pos) { Link.send(p,new Link.Event("3/"+name,pos)); }
    private static boolean once(CompoundTag data,String key) {
        if (data.contains(key)) return false;
        data.putBoolean(key,true);
        return true;
    }
    static int infection(CompoundTag data,ServerPlayer p) { return data.getIntOr("infection/"+p.getUUID(),0); }
    private static void infect(CompoundTag data,ServerPlayer p,int delta) {
        data.putInt("infection/"+p.getUUID(),Math.clamp(infection(data,p)+delta,0,100));
    }
    static void change(MinecraftServer server,ServerPlayer p,int delta) {
        var store=server.getCommandStorage();
        var data=store.get(KEY);
        infect(data,p,delta);
        store.set(KEY,data);
    }

    private static final Item[] MATERIALS={Archive.INJECTOR,Archive.STABILIZER,Items.REDSTONE,Items.GOLD_INGOT,Items.IRON_INGOT,Items.GLASS};
    private static final int[] NEED={1,1,2,2,1,2};
    private static final String[] LABEL={"Ін’єктор","Стаб.","Редстоун","Золото","Залізо","Скло"};
    static String goal(MinecraftServer s,ServerPlayer p,long t,int mask,boolean crafted) {
        var data=s.getCommandStorage().get(KEY);
        if (t<68000 && data.contains("captive")) return p.getUUID().toString().equals(data.getStringOr("captive",""))
            ?"B06 • хід чорних. ПКМ по чорній клітинці":"Друг зник! Лікарня B06 • ПКМ по чорній клітинці";
        if (t>=72000) return "Підготуйся до зустрічі зі справжнім МістеромХ";
        if (t>=60000) {
            if (t>=61500 && t<62100) return "Не відчиняй двері";
            if (t>=66000 && t<66100) return "Відведи погляд!";
            return p.level().canSeeSky(p.blockPosition())?"Знайди укриття":"Переживи третю ніч";
        }
        if ((mask&256)==0) return "Знайди рецепт у лікарні • B03";
        if (crafted) return (mask&1536)==1536?"Повернись додому":"Картки в лікарні • B05 та B06";
        StringBuilder line=new StringBuilder("Сироватка X-29");
        for (int i=0;i<MATERIALS.length;i++) {
            int n=0;
            for (var other:s.overworld().players()) if (!other.isSpectator()) n+=other.getInventory().countItem(MATERIALS[i]);
            line.append(i%2==0?"\n":"   ").append(LABEL[i]).append(" ").append(Math.min(n,NEED[i])).append("/").append(NEED[i]);
        }
        return line.toString();
    }

    private static void gift(ServerPlayer p,CompoundTag data) {
        var world=p.level();
        var bed=p.getRespawnConfig();
        var center=bed!=null && bed.respawnData().dimension()==world.dimension()?bed.respawnData().pos():world.getRespawnData().pos();
        for (var at:BlockPos.withinManhattan(center,6)) {
            if (at.equals(center) || !world.isEmptyBlock(at) || !world.getBlockState(at.below()).isSolid() || !world.isEmptyBlock(at.above())
                || !world.getEntities(null,new net.minecraft.world.phys.AABB(at)).isEmpty()) continue;
            world.setBlockAndUpdate(at,Blocks.BARREL.defaultBlockState());
            if (!(world.getBlockEntity(at) instanceof Container box)) continue;
            box.setItem(10,new ItemStack(Archive.NOTE));
            box.setItem(12,new ItemStack(Archive.BOTTLE,2));
            box.setItem(14,new ItemStack(Archive.BLACK));
            box.setItem(16,new ItemStack(Archive.FAMILY));
            data.putLong("gift/"+p.getUUID(),at.asLong());
            send(p,"gift",at.immutable());
            return;
        }
    }

    private static boolean teleport(ServerPlayer p,BlockPos center) {
        for (var pos:BlockPos.withinManhattan(center,1)) {
            if (p.level().isEmptyBlock(pos) && p.level().isEmptyBlock(pos.above()) && p.level().getBlockState(pos.below()).isSolid()) {
                p.teleportTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
                return true;
            }
        }
        return false;
    }
    private static void release(MinecraftServer s,CompoundTag data,BlockPos door) {
        for (var p:s.overworld().players()) if (p.getUUID().toString().equals(data.getStringOr("captive","")))
            teleport(p,door.offset(7,-6,20));
        data.remove("captive");
        Link.all(s,"3/free");
    }
    private void midnight(MinecraftServer s,CompoundTag data,BlockPos door,ServerPlayer p,long now) {
        var gaze=eyes.get(p);
        if (gaze!=null) {
            if (p.getViewVector(1).dot(gaze.direction)<.82) {
                eyes.remove(p);
                send(p,"safe",door);
            } else if (now-gaze.start>=80) {
                eyes.remove(p);
                infect(data,p,15);
                if (teleport(p,door.offset(13,-6,20))) {
                    data.putString("captive",p.getUUID().toString());
                    infect(data,p,20);
                    send(p,"taken",door);
                }
            }
        }
        if (p.getUUID().toString().equals(data.getStringOr("captive",""))) {
            if (!p.level().getBlockState(door.offset(13,-6,19)).is(Blocks.POLISHED_BLACKSTONE)) release(s,data,door);
            else if (p.distanceToSqr(Vec3.atCenterOf(door.offset(13,-6,20)))>10) teleport(p,door.offset(13,-6,20));
        }
    }
    private void knock(ServerPlayer p,CompoundTag data,long now) {
        var k=knocks.get(p);
        if (k==null) {
            if (!once(data,"knock/"+p.getUUID())) return;
            BlockPos target=p.blockPosition();
            for (var pos:BlockPos.withinManhattan(target,8)) {
                var state=p.level().getBlockState(pos);
                if (state.getBlock() instanceof DoorBlock && !state.getValue(DoorBlock.OPEN)) { target=pos.immutable(); break; }
            }
            knocks.put(p,new Knock(target,now));
            send(p,"knock",target);
            return;
        }
        var state=p.level().getBlockState(k.door);
        if (k.door.equals(touched.remove(p)) && state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN)) {
            knocks.remove(p);
            infect(data,p,15);
            data.putBoolean("opened/"+p.getUUID(),true);
            if (!p.isCreative()) p.setHealth(Math.max(1,p.getHealth()-2));
            send(p,"opened",k.door);
        } else if (now-k.start>=400) {
            knocks.remove(p);
            send(p,"ignored",k.door);
        }
    }

    private static void weather(ServerLevel level,int duration,boolean thunder) {
        var w=level.getWeatherData();
        w.setClearWeatherTime(duration==0?2000:0);
        w.setRainTime(duration);
        w.setThunderTime(duration);
        w.setRaining(duration>0);
        w.setThundering(thunder);
    }
    private static final int[] TIMES={48000,50000,60000,63000,64500,68000,71500};
    private static final String[] CUES={"morning","lies","rain","delirium","mirror","family","dawn"};

    private void tick(MinecraftServer s) {
        var level=s.overworld();
        long t=level.getOverworldClockTime(),now=level.getGameTime();
        if (t<61500 || t>=62100) { knocks.clear(); touched.clear(); }
        if (t<66000 || t>=68000) eyes.clear();
        if (t<48000 || t>=72000) return;
        var door=Hospital.entrance(s).orElse(null);
        var party=level.players().stream().filter(p->p.isAlive()&&!p.isSpectator()).toList();
        if (door==null || party.isEmpty()) return;
        var store=s.getCommandStorage();
        var data=store.get(KEY);
        var old=data.copy();
        var previous=store.get(Archive.id("second_day"));
        int mask=store.get(Archive.id("archive")).getIntOr("read",0);
        if (t>=60000 && t<70000) {
            if (once(data,"rain")) weather(level,(int)(70000-t),false);
            if (t>=61000 && once(data,"storm")) weather(level,(int)(70000-t),true);
        }
        if (t>=70000 && once(data,"clear")) weather(level,0,false);
        if (t>=66000 && t<68000 && once(data,"eyes")) {
            var victim=party.get(level.getRandom().nextInt(party.size()));
            eyes.put(victim,new Gaze(victim.getViewVector(1),now));
            send(victim,"eyes",door);
        }
        if (data.contains("captive") && (t>=68000 || party.stream().noneMatch(p->p.getUUID().toString().equals(data.getStringOr("captive","")))))
            release(s,data,door);
        for (var p:party) {
            if (t>=60000 && p.isSleeping() && p.getSleepTimer()>=30) p.stopSleepInBed(true,true);
            if (!data.contains("aged") && (p.distanceToSqr(Vec3.atCenterOf(door))<3600 || t>=66000)) {
                new HospitalBuilding(level,door.below()).age();
                data.putBoolean("aged",true);
            }
            if ((mask&2047)==2047 && once(data,"read/"+p.getUUID())) infect(data,p,-10);
            if (t>=52000 && t<60000 && now%10==0 && !data.contains("gift/"+p.getUUID())) gift(p,data);
            if (previous.getBooleanOr("crafted",false) && once(data,"serum")) Link.all(s,"3/serum");
            if (t>=61500 && t<62100) knock(p,data,now);
            if (t>=66000 && t<68000) midnight(s,data,door,p,now);
            int risk=infection(data,p);
            if (risk>0 && now%(1500-10*risk)==0) send(p,risk>=50?"strong":"echo",door);
            for (int i=0;i<TIMES.length;i++) if (t>=TIMES[i] && t<TIMES[i]+500 && once(data,CUES[i]+"/"+p.getUUID()))
                send(p,CUES[i],door);
        }
        if (t>=70000 && t<71500 && once(data,"finale")) {
            int max=party.stream().mapToInt(p->infection(data,p)).max().orElseThrow();
            var tied=party.stream().filter(p->infection(data,p)==max).toList();
            var host=tied.get(level.getRandom().nextInt(tied.size()));
            data.putString("carrier",host.getUUID().toString());
            for (var p:party) send(p,p==host?"carrier":"witness",host.blockPosition());
        }
        if (!old.equals(data)) store.set(KEY,data);
    }
}
