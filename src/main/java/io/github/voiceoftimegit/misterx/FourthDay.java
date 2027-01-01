package io.github.voiceoftimegit.misterx;

import static io.github.voiceoftimegit.misterx.MemoryRooms.*;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class FourthDay {
    static final net.minecraft.resources.Identifier KEY=Archive.id("fourth_day");
    private static final int[] TIMES={72000,73500,76000,84000,85000,86500,88000,95500,96000,80000};
    private static final String[] CUES={"morning","symptoms","return","night","inside","control","fake","warning","last","diary"};
    private static String id(ServerPlayer p) { return p.getUUID().toString(); }
    private static boolean once(CompoundTag d,String key) {
        if (d.contains(key)) return false;
        d.putBoolean(key,true);
        return true;
    }
    private static BlockPos pos(CompoundTag d,String k) { return BlockPos.of(d.getLongOr(k,0)); }
    private static boolean near(ServerPlayer p,BlockPos b) { return p.getEyePosition().distanceToSqr(Vec3.atCenterOf(b))<36; }
    private static void send(ServerPlayer p,String cue,BlockPos at) { Link.send(p,new Link.Event("4/"+cue,at)); }
    private static void give(ServerPlayer p,Item item) {
        var stack=new ItemStack(item);
        if (item==Archive.MEMORY) stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
        if (!p.addItem(stack)) p.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(p.level(),p.getX(),p.getY(),p.getZ(),stack));
    }
    private static boolean has(ServerPlayer p,Item item) { return p.getInventory().contains(a->a.is(item)); }
    static void warp(ServerPlayer p,BlockPos b) {
        for (var q:BlockPos.withinManhattan(b,5)) {
            if (p.level().isEmptyBlock(q) && p.level().isEmptyBlock(q.above()) && p.level().getBlockState(q.below()).isSolid() && !p.level().getBlockState(q.below()).is(Blocks.MAGMA_BLOCK)) {
                p.stopRiding();
                p.teleportTo(p.level(),q.getX()+.5,q.getY(),q.getZ()+.5,Set.of(),0,5,true);
                p.fallDistance=0;
                return;
            }
        }
        var spawn=p.level().getRespawnData().pos();
        p.teleportTo(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5);
    }
    FourthDay() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        UseBlockCallback.EVENT.register((player,level,hand,hit)->{
            if (!(player instanceof ServerPlayer p) || p.isSpectator() || !(level instanceof ServerLevel l)
                || l!=l.getServer().overworld() || l.getOverworldClockTime()<72000) return InteractionResult.PASS;
            var s=l.getServer();
            var d=s.getCommandStorage().get(KEY);
            var door=Hospital.entrance(s).orElse(null);
            if (door==null || !near(p,hit.getBlockPos())) return InteractionResult.PASS;
            boolean used=interact(s,d,p,door,hit.getBlockPos());
            if (used) s.getCommandStorage().set(KEY,d);
            return used?InteractionResult.SUCCESS:InteractionResult.PASS;
        });
    }
    private static boolean labOpen(long t) {
        return (t>=75000 && t<90000) || (t>=96000 && t<120000);
    }

    private static boolean interact(MinecraftServer s,CompoundTag d,ServerPlayer p,BlockPos door,BlockPos hit) {
        var lab=pos(d,"lab");
        var school=pos(d,"school");
        String u=id(p);
        if (d.contains("school/"+u)) {
            var rel=hit.subtract(school);
            int mask=d.getIntOr("memories",0);
            for (int i=0;i<4;i++) if (rel.equals(STOPS[i])) {
                if (i==3) {
                    if (mask==7 && once(d,"escape")) Link.all(s,"4/run");
                } else if ((mask&(1<<i))==0) {
                    mask|=1<<i;
                    d.putInt("memories",mask);
                    for (var q:p.level().players()) if (d.contains("school/"+id(q))) send(q,"scene"+i,school);
                    if (i==0) p.level().setBlockAndUpdate(hit.above(),Blocks.DYED_CANDLE.white().defaultBlockState());
                    if (mask==7) new MemoryRooms(p.level(),school).gate(true);
                }
                return true;
            }
            if (rel.equals(EXIT)||rel.equals(EXIT.above())) {
                if (d.contains("escape")) {
                    d.putBoolean("talk/"+u,true);
                    send(p,"boy",hit);
                }
                return true;
            }
            return false;
        }
        if (!d.contains("lab")) return false;
        long t=p.level().getOverworldClockTime();
        if (hit.equals(door.offset(LIFT)) && labOpen(t)) {
            if (has(p,Archive.KEY)) d.putBoolean("unlocked",true);
            if (t>=96000 || d.contains("unlocked")) {
                d.putBoolean("lab/"+u,true);
                warp(p,lab.offset(0,0,3));
                send(p,"enter",lab);
            } else send(p,"locked",hit);
            return true;
        }
        if (!d.contains("lab/"+u)) return false;
        var rel=hit.subtract(lab);
        if (rel.equals(EXIT)||rel.equals(EXIT.above())) {
            warp(p,door.offset(0,-6,20));
            d.remove("lab/"+u);
            send(p,"out",door);
            return true;
        }
        if (t>=90000) return false;
        if (rel.equals(RADIO)) {
            if (has(p,Archive.TAPE)) {
                d.putBoolean("played",true);
                for (var q:p.level().players()) if (d.contains("lab/"+id(q))) send(q,"audio",hit);
            } else send(p,"needTape",hit);
            return true;
        }
        if (rel.equals(BOARD)) {
            if (!has(p,Archive.KING) && once(d,"king/"+u)) give(p,Archive.KING);
            for (int slot=0;slot<p.getInventory().getContainerSize();slot++) {
                var item=p.getInventory().getItem(slot);
                if (item.is(Archive.KING)) item.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
            }
            send(p,"chess",hit);
            return true;
        }
        return false;
    }

    static void answer(MinecraftServer s,ServerPlayer p,String key) {
        var store=s.getCommandStorage();
        var d=store.get(KEY);
        var lab=pos(d,"lab");
        String u=id(p);
        if (key.startsWith("read/")) {
            int i=Integer.parseInt(key.substring(5));
            var at=lab.offset(FILES[i-11]);
            if (!d.contains("lab/"+u) || !near(p,at) || !p.level().getBlockState(at).is(Archive.FILES.get(i))) return;
            if (Archive.markRead(s,i)) send(p,"read",at);
            return;
        }
        if (key.equals("4/mate") && p.level().getOverworldClockTime()<90000 && d.contains("lab/"+u) && near(p,lab.offset(BOARD))) {
            if (once(d,"won/"+u)) give(p,Archive.MEMORY);
            if (once(d,"won")) {
                d.putLong("solvedAt",p.level().getGameTime());
                Link.all(s,"4/thanks");
            }
        } else if (key.matches("4/[012]") && d.contains("talk/"+u) && near(p,pos(d,"school").offset(EXIT)) && !d.contains("choice/"+u)) {
            int choice=key.charAt(2)-'0';
            d.putInt("choice/"+u,choice);
            d.putInt("trust/"+u,1-choice);
            if (choice==0) ThirdDay.change(s,p,-20);
            if (choice==2) send(p,"reject",p.blockPosition());
            leave(d,p);
        } else return;
        store.set(KEY,d);
    }
    private static void leave(CompoundTag d,ServerPlayer p) {
        String u=id(p);
        warp(p,pos(d,"back/"+u));
        d.remove("school/"+u);
        d.remove("talk/"+u);
        send(p,"home",p.blockPosition());
    }
    private static void gift(CompoundTag d,ServerPlayer p) {
        var l=p.level();
        var bed=p.getRespawnConfig();
        var center=bed!=null && bed.respawnData().dimension()==l.dimension()?bed.respawnData().pos():l.getRespawnData().pos();
        for (var b:BlockPos.withinManhattan(center,7)) {
            if (b.equals(center)||!l.isEmptyBlock(b)||!l.isEmptyBlock(b.above())||!l.getBlockState(b.below()).isSolid()
                || !l.getEntities(null,new net.minecraft.world.phys.AABB(b)).isEmpty()) continue;
            l.setBlockAndUpdate(b,Blocks.DYED_SHULKER_BOX.black().defaultBlockState());
            if (!(l.getBlockEntity(b) instanceof Container box)) continue;
            int slot=10;
            for (var item:List.of(Archive.CLASS,Archive.TAPE,Archive.LETTER,Archive.KEY)) {
                box.setItem(slot,new ItemStack(item)); slot+=2;
            }
            d.putLong("gift/"+id(p),b.asLong());
            send(p,"box",b.immutable());
            return;
        }
    }
    static String goal(MinecraftServer s,ServerPlayer p,long t) {
        var store=s.getCommandStorage();
        var d=store.get(KEY);
        String u=id(p);
        boolean serum=s.overworld().players().stream().anyMatch(q->has(q,Archive.SERUM));
        if (t>=96000) return ((store.get(Archive.id("archive")).getIntOr("read",0)&14336)==14336?"✓":"□")+" Дізнатися правду • B07\n"+(serum?"✓":"□")+" Взяти сироватку X-29\n"+(has(p,Archive.MEMORY)?"✓":"□")+" Взяти останній спогад\n□ Підготуватися до битви";
        if (d.contains("school/"+u)) {
            int mask=d.getIntOr("memories",0);
            if (d.contains("talk/"+u)) return "Вислухай хлопця • обери відповідь";
            if (d.contains("escape")) return "Біжи до виходу • ПКМ по магнетиту";
            if (mask==7) return "Не дивись на О! Золотий блок у поліції";
            return "Спогади "+Integer.bitCount(mask)+"/3 • ПКМ\n"+((mask&1)==0?"2-Б • біла клітинка":(mask&2)==0?"Поїздка • нотний блок":"Хімія • казан");
        }
        if (d.contains("lab/"+u)) {
            if (d.contains("running/"+u)) return "ПОКИНЬ ЛІКАРНЮ • ліфт";
            if (!d.contains("played")) return "B07 • касета в програвачі";
            int count=Integer.bitCount(store.get(Archive.id("archive")).getIntOr("read",0)&30720);
            if (count<4) return "B07 • протоколи й щоденник "+count+"/4";
            return d.contains("won/"+u)?"Повернись до ліфта":"Речі Х • ПКМ по різьбленому кварцу";
        }
        if (t>=90000 && t<93000 && !d.contains("done")) return "Зачекай на друзів";
        if (t>=94000 && t<95500 && p.level().getGameTime()-d.getLongOr("transfer",0)<245)
            return u.equals(d.getStringOr("target",""))?"Не піддавайся":"Допоможи носію • утримуй Shift";
        if (t>=84000) return t>=86500?"Переживи четверту ніч":"Повернись у безпечне місце";
        if (d.contains("running/"+u)) return "ПОКИНЬ ЛІКАРНЮ";
        if (t>=75000 && !d.contains("won")) {
            if (!has(p,Archive.KEY) && !d.contains("unlocked")) return "Забери чорну коробку • координати в чаті";
            return "B07 у лікарні • ліфт між ізоляторами";
        }
        if (!serum) return ThirdDay.goal(s,p,55000,store.get(Archive.id("archive")).getIntOr("read",0),false);
        return "Підготуйся до останньої ночі";
    }

    // Preserve a world's custom clock settings across saves and /time jumps.
    private static void clock(MinecraftServer s,CompoundTag d,long t,boolean hold) {
        var ref=s.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        var clocks=s.clockManager();
        var current=clocks.getInstance(ref);
        if (t<72000 || t>=96000) {
            if (d.contains("rate")) {
                clocks.setRate(ref,d.getFloatOr("rate",1));
                clocks.setPaused(ref,d.getBooleanOr("paused",false));
                d.remove("rate");
            }
            return;
        }
        if (!d.contains("rate")) {
            d.putFloat("rate",current.rate());
            d.putBoolean("paused",current.isPaused());
        }
        float rate=t<84000?.4f:t>=93000 && d.contains("done")?.25f:.5f;
        if (current.rate()!=rate) clocks.setRate(ref,rate);
        boolean pause=hold||d.getBooleanOr("paused",false);
        if (current.isPaused()!=pause) clocks.setPaused(ref,pause);
    }

    private static void resistance(CompoundTag d,ServerPlayer p,long now,int risk) {
        String u=id(p),start="control/"+u;
        long age=now-d.getLongOr(start,now);
        if (!d.contains(start)||d.contains("resisted/"+u)) return;
        int amount=d.getIntOr("effort/"+u,0)+(p.isShiftKeyDown()?1:0);
        d.putInt("effort/"+u,amount);
        int need=35+risk/2;
        if (age%5==0) send(p,"bar",new BlockPos(amount*100/need,0,0));
        if (amount>=need || age>=140) {
            d.putBoolean("resisted/"+u,true);
            if (amount<need) {
                ThirdDay.change(p.level().getServer(),p,20);
                warp(p,p.blockPosition().offset(2,0,0));
                send(p,"fail",p.blockPosition());
            } else send(p,"safe",p.blockPosition());
        }
    }

    private static void office(CompoundTag d,ServerPlayer p,BlockPos b,long now) {
        String u=id(p);
        if (once(d,"office/"+u)) send(p,"office",b);
        if (now%5!=0) return;
        var at=pos(d,"father/"+u);
        var delta=Vec3.atBottomCenterOf(at).add(0,2.23,0).subtract(p.getEyePosition());
        boolean looking=delta.length()<9 && p.getViewVector(1).dot(delta.normalize())>.975;
        int gaze=looking?d.getIntOr("gaze/"+u,0)+5:0;
        d.putInt("gaze/"+u,gaze);
        if (gaze==30) {
            ThirdDay.change(p.level().getServer(),p,10);
            send(p,"caughtEye",at);
            warp(p,b.offset(1,0,20));
        }
        if (!looking && (now%45==0 || !d.contains("father/"+u))) {
            var next=b.offset(5+(int)(now/45%5),0,22);
            d.putLong("father/"+u,next.asLong());
            send(p,"position",next);
        }
    }

    private void tick(MinecraftServer s) {
        var l=s.overworld();
        long t=l.getOverworldClockTime(),now=l.getGameTime();
        var store=s.getCommandStorage();
        var d=store.get(KEY);
        if ((t<72000 || t>=120000) && !d.contains("rate")) return;
        var door=Hospital.entrance(s).orElse(null);
        if (door==null) return;
        var old=d.copy();
        var party=l.players().stream().filter(p->p.isAlive()&&!p.isSpectator()).toList();
        var third=store.get(ThirdDay.KEY);
        if (labOpen(t) && !d.contains("lab") && !d.contains("failed")) {
            var lab=MemoryRooms.build(l,door,false);
            if (lab!=null) {
                d.putLong("lab",lab.asLong());
                if (l.isEmptyBlock(door.offset(LIFT))) l.setBlockAndUpdate(door.offset(LIFT),Blocks.LODESTONE.defaultBlockState());
            } else d.putBoolean("failed",true);
        }
        if ((t>=82000 || now-d.getLongOr("solvedAt",now)>=160) && t<90000 && d.contains("won") && once(d,"alarm")) {
            new MemoryRooms(l,pos(d,"lab")).alarm(true);
            d.putLong("alarmAt",now);
            for (var p:party) if (d.contains("lab/"+id(p)) || p.distanceToSqr(Vec3.atCenterOf(door))<900) {
                send(p,"chase",door);
                d.putBoolean("running/"+id(p),true);
            }
        }
        if (d.contains("alarmAt") && now-d.getLongOr("alarmAt",0)>100) {
            new MemoryRooms(l,pos(d,"lab")).alarm(false);
            d.remove("alarmAt");
        }
        boolean hold=false;
        if (t==83999 && !d.contains("won") && !party.isEmpty()) {
            if (!d.contains("extra")) d.putLong("extra",now+6000);
            hold=now<d.getLongOr("extra",0);
        }
        boolean schoolTime=t>=90000 && t<93000 && !d.contains("done");
        if (schoolTime && !party.isEmpty() && !d.contains("school")) {
            var b=MemoryRooms.build(l,door,true);
            if (b==null) { d.putBoolean("done",true); schoolTime=false; }
            else { d.putLong("school",b.asLong()); d.putLong("deadline",now+18000); }
        }
        boolean waiting=false;
        for (var p:party) {
            String u=id(p);
            int risk=ThirdDay.infection(third,p);
            if (t>=72000 && t<96000 && p.isSleeping()) p.stopSleepInBed(true,true);
            if (t>=75000 && t<84000 && !d.contains("gift/"+u) && now%10==0) gift(d,p);
            if (t>=73500 && t<90000 && risk>0 && now%(1350-risk*9)==0) send(p,"symptoms",new BlockPos(risk,0,0));
            for (int i=0;i<TIMES.length;i++) if (t>=TIMES[i] && t<TIMES[i]+450 && !d.contains(CUES[i]+"/"+u)) {
                d.putLong(CUES[i]+"/"+u,now);
                if (i==4) {
                    var note=third.getBooleanOr("opened/"+u,false)?Archive.INSIDE:Archive.LOCKED;
                    var bed=p.getRespawnConfig();
                    if (bed!=null && bed.respawnData().dimension()==l.dimension()) {
                        var b=bed.respawnData().pos();
                        l.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(l,b.getX()+.5,b.getY()+1,b.getZ()+.5,new ItemStack(note)));
                    } else give(p,note);
                }
                if (i!=9 || !d.contains("won")) send(p,CUES[i],new BlockPos(risk,0,0));
            }
            if (d.contains("running/"+u) && !d.contains("lab/"+u)) {
                var offset=p.blockPosition().subtract(door);
                if (offset.getZ()<0 || offset.getZ()>24 || Math.abs(offset.getX())>18) {
                    send(p,"outside",door);
                    d.remove("running/"+u);
                }
            }
            if (t>=86500 && t<88000) resistance(d,p,now,risk);
            if (d.contains("lab/"+u) && p.distanceToSqr(Vec3.atCenterOf(pos(d,"lab").offset(0,0,8)))>400)
                d.remove("lab/"+u);
            if (d.contains("lab/"+u) && !labOpen(t)) {
                warp(p,door.offset(0,0,-2)); d.remove("lab/"+u);
            }
            if (schoolTime && !d.contains("choice/"+u) && now<d.getLongOr("deadline",0)) {
                waiting=true;
                boolean first=!d.contains("school/"+u);
                if (first) {
                    d.putBoolean("school/"+u,true);
                    d.putLong("back/"+u,p.blockPosition().asLong());
                }
                var b=pos(d,"school");
                if (d.getIntOr("memories",0)==7 && !d.contains("escape") && p.distanceToSqr(Vec3.atCenterOf(b.offset(6,0,20)))<25)
                    office(d,p,b,now);
                if (first || p.distanceToSqr(Vec3.atCenterOf(b.offset(0,0,12)))>400 || Math.abs(p.getY()-b.getY())>5) {
                    warp(p,b.offset(0,0,3));
                    send(p,"school",b);
                }
            } else if (d.contains("school/"+u)) leave(d,p);
        }
        if (schoolTime && party.isEmpty() && d.contains("school")) hold=true;
        if (schoolTime && !party.isEmpty()) {
            if (now%90==0 || now%90==6) new MemoryRooms(l,pos(d,"school")).flicker(now%90==0);
            if (waiting) hold=true;
            else {
                d.putBoolean("done",true);
                s.clockManager().setTotalTicks(s.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow(),93000);
            }
        }
        if (t>=94000 && t<95500 && !party.isEmpty()) {
            if (!d.contains("transfer")) {
                var selected=party.stream().filter(p->id(p).equals(third.getStringOr("carrier",""))).findFirst()
                    .orElseGet(()->party.stream().max(Comparator.comparingInt(p->ThirdDay.infection(third,p))).orElseThrow());
                d.putString("target",id(selected));
                d.putLong("transfer",now);
                for (var q:party) send(q,q==selected?"target":"help",selected.blockPosition());
            }
            long age=now-d.getLongOr("transfer",now);
            if (age<240 && now%5==0) for (var q:party) if (q.isShiftKeyDown() && !id(q).equals(d.getStringOr("target",""))) {
                for (var victim:party) if (id(victim).equals(d.getStringOr("target","")) && victim.distanceToSqr(q)<225) {
                    send(victim,"aid",q.blockPosition());
                    if (once(d,"aid/"+id(q))) ThirdDay.change(s,victim,-10);
                }
            }
        }
        clock(s,d,t,hold);
        if (!old.equals(d)) store.set(KEY,d);
    }
}
