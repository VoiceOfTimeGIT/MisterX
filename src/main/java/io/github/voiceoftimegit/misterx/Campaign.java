package io.github.voiceoftimegit.misterx;

import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class Campaign {
    private static final Identifier KEY=Archive.id("second_day");
    private final WeakHashMap<ServerPlayer,Link.Status> last=new WeakHashMap<>();
    private final WeakHashMap<ServerPlayer,Encounter> encounters=new WeakHashMap<>();

    Campaign() { ServerTickEvents.END_SERVER_TICK.register(this::tick); }

    static void answer(MinecraftServer server,ServerPlayer player,String key) {
        var door=Hospital.entrance(server).orElse(null);
        if (key.equals("repair")) {
            Hospital.repair(server,player);
            return;
        }
        if (key.equals("hospital")) {
            player.sendSystemMessage(Component.literal(Hospital.status(server)));
            return;
        }
        if (door==null || !player.isAlive() || player.isSpectator() || player.level()!=server.overworld()) return;
        if (key.startsWith("4/") || key.matches("read/1[1-4]")) { FourthDay.answer(server,player,key); return; }
        if (key.matches("read/([0-9]|10)")) {
            int index=Integer.parseInt(key.substring(5));
            var pos=index>=9?ThirdDay.file(door,index):index==8?door.offset(-8,-5,14):door.offset(-12+index%2,7,19+index/2);
            if (!near(player,pos) || !player.level().getBlockState(pos).is(Archive.FILES.get(index))) return;
            if (Archive.markRead(server,index)) {
                for (var other:server.overworld().players())
                    if (other.isAlive() && other.distanceToSqr(player)<144)
                        Link.send(other,new Link.Event(key,door));
            }
            return;
        }
        var data=server.getCommandStorage().get(KEY);
        if (has(data,key) || player.level().getOverworldClockTime()<24000) return;
        switch(key) {
            case "call" -> {
                var phone=door.offset(-10,1,4);
                if (!has(data,"ring") || !near(player,phone) ||
                    !player.level().getBlockState(phone).is(Archive.phone)) return;
            }
            case "seen" -> {
                if (!player.getInventory().contains(i->i.is(Archive.PHOTO))) return;
            }
            case "yes","no" -> {
                if (has(data,"yes") || has(data,"no") || !near(player,door.offset(-12,1,20))) return;
                data.putBoolean("chess",true);
                if (key.equals("yes")) {
                    ThirdDay.change(server,player,-10);
                    var piece=new ItemStack(Archive.KING);
                    if (!player.addItem(piece)) drop(player,player.position(),piece);
                }
            }
            default -> { return; }
        }
        data.putBoolean(key,true);
        server.getCommandStorage().set(KEY,data);
        Link.all(server,key);
    }

    private static boolean near(ServerPlayer p,BlockPos pos) {
        return p.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos))<64;
    }

    // Preserve the original save keys for the owner of an existing singleplayer world.
    static String personal(MinecraftServer server,ServerPlayer p,String key) {
        return server.isSingleplayerOwner(p.nameAndId()) ? key : key+"/"+p.getUUID();
    }

    private void tick(MinecraftServer server) {
        var level=server.overworld();
        long t=level.getOverworldClockTime();
        var entrance=Hospital.entrance(server).orElse(null);
        for (var p:server.getPlayerList().getPlayers()) {
            if (p.level()!=level || !p.isAlive() || p.isSpectator() || entrance==null) {
                if (last.remove(p)!=null) Link.send(p,new Link.Event("hide",BlockPos.ZERO));
                encounters.remove(p);
                continue;
            }
            if (server.getTickCount()%5==0) update(server,p,entrance,t);
            var encounter=encounters.get(p);
            if (encounter!=null) encounter.tick(server,p,entrance,t);
        }
    }

    private static boolean has(CompoundTag tag,String key) { return tag.getBooleanOr(key,false); }

    private static void drop(ServerPlayer p,Vec3 pos,ItemStack stack) {
        var entity=new ItemEntity(p.level(),pos.x,pos.y,pos.z,stack,0,0,0);
        entity.setGlowingTag(true);
        p.level().addFreshEntity(entity);
    }

    private static void photo(ServerPlayer p) {
        var behind=p.position().subtract(Vec3.directionFromRotation(0,p.getYRot()).scale(2));
        var pos=BlockPos.containing(behind);
        if (!p.level().isEmptyBlock(pos) || !p.level().getBlockState(pos.below()).isSolid()
            || !p.level().getFluidState(pos).isEmpty()) behind=p.position();
        drop(p,behind,new ItemStack(Archive.PHOTO));
    }

    private void update(MinecraftServer server,ServerPlayer p,BlockPos entrance,long t) {
        var level=server.overworld();
        var store=server.getCommandStorage();
        var state=store.get(KEY);
        var old=state.copy();
        int mask=store.get(Archive.id("archive")).getIntOr("read",0);
        int count=Integer.bitCount(mask&255);
        var rel=p.blockPosition().subtract(entrance);
        int x=rel.getX(),y=rel.getY(),z=rel.getZ();
        int distance=(int)Math.round(Math.hypot(x,z));
        boolean inside=Math.abs(x)<18 && z>0 && z<24 && y>=-6 && y<=10;
        if (inside || count>0) state.putBoolean("found",true);
        if (inside && t<24000) state.putBoolean("entered",true);
        if (t<24000) {
            if (!state.equals(old)) store.set(KEY,state);
            if (last.remove(p)!=null) Link.send(p,new Link.Event("hide",entrance));
            encounters.remove(p);
            return;
        }
        var encounter=encounters.computeIfAbsent(p,ignored->new Encounter());
        Consumer<String> once=key->{
            boolean local=switch(key) {
                case "father","escape","peek","lunge","near200","near150","near100","near75","near50","near25","near10" -> true;
                default -> false;
            };
            String flag=local?personal(server,p,key):key;
            if (has(state,flag)) return;
            state.putBoolean(flag,true);
            if (key.equals("father")) encounter.observe(p,entrance);
            if (local) Link.send(p,new Link.Event(key,entrance));
            else Link.all(server,key);
        };
        boolean second=t<48000;
        boolean night=second && t>=36000;
        boolean choice=has(state,"yes")||has(state,"no");
        boolean readRecipe=(mask&256)!=0;
        if (t<26000) once.accept("morning");
        if (second && t>=26000 && !has(state,"found")) {
            once.accept("signal");
            if (t>=27000 && !has(state,"seen") && distance>10 &&
                level.players().stream().noneMatch(other->other.getInventory().contains(stack->stack.is(Archive.PHOTO)))
                && level.getGameTime()>=state.getLongOr("nextPhoto",0)) {
                photo(p);
                state.putLong("nextPhoto",level.getGameTime()+1200);
                once.accept("photo");
            }
            int[] ranges={200,150,100,75,50,25,10};
            for (int r:ranges) if (distance<=r && !has(state,personal(server,p,"near"+r))) {
                if (distance>=r-23 || r==10) once.accept("near"+r);
                else state.putBoolean(personal(server,p,"near"+r),true);
            }
            if (distance<=10) state.putBoolean("found",true);
        }
        if (inside && second) {
            once.accept("entered");
            if (!choice && x<-4 && z>16 && y>=0 && y<=4 && !has(state,"chess")) {
                var from=entrance.offset(-13,1,20);
                var to=entrance.offset(-13,1,19);
                if (level.getBlockState(from).is(Blocks.DYED_CANDLE.black()) && level.isEmptyBlock(to)) {
                    level.setBlockAndUpdate(to,level.getBlockState(from));
                    level.setBlockAndUpdate(from,Blocks.AIR.defaultBlockState());
                }
                once.accept("chess");
            }
            if (x<-4 && y>=6 && z>16) state.putBoolean("office",true);
        }
        if (night) {
            if (p.isSleeping() && p.getSleepTimer()>=35) {
                p.stopSleepInBed(true,true);
                Link.send(p,new Link.Event("wake",entrance));
            }
            if (t<38000) once.accept("evening");
            if (t>=38000) once.accept("ring");
            if (t>=40000 && t<42000 && inside) once.accept("father");
            if (t>=42000 && t<43000) once.accept("midnight");
            if (inside && t>=42800 && t<42960 && !has(state,personal(server,p,"escape")))
                once.accept("peek");
            if (t>=45000) once.accept("sorry");
        }
        if (!second && t<50000) once.accept("dawn");
        boolean chase=night && inside && t>=43000 && t<45000 && !has(state,personal(server,p,"caught"));
        encounter.chasing=chase;
        if (chase) {
            once.accept("escape");
            if (!state.contains(personal(server,p,"chaseStart"))) state.putLong(personal(server,p,"chaseStart"),level.getGameTime());
            if (level.getGameTime()-state.getLongOr(personal(server,p,"chaseStart"),0)>=35) once.accept("lunge");
        } else state.remove(personal(server,p,"chaseStart"));
        boolean ringing=second && has(state,"ring")&&!has(state,"call");
        var phone=entrance.offset(-10,1,4);
        if (distance<40 && level.hasChunkAt(phone)) {
            var block=level.getBlockState(phone);
            // Only fill the original empty reception counter in an older hospital.
            if (!has(state,"installed") && block.isAir() && level.getBlockState(phone.below()).is(Blocks.DARK_OAK_PLANKS)) {
                level.setBlockAndUpdate(phone,Archive.phone.defaultBlockState());
            }
            state.putBoolean("installed",true);
            boolean lift=!second || ringing && level.players().stream().anyMatch(other->other.distanceToSqr(Vec3.atCenterOf(phone))<400) && server.getTickCount()%125<55 && server.getTickCount()%10==0;
            if (block.is(Archive.phone) && block.getValue(Telephone.LIFTED)!=lift)
                level.setBlockAndUpdate(phone,block.setValue(Telephone.LIFTED,lift));
        }
        boolean serum=p.getInventory().contains(stack->stack.is(Archive.SERUM));
        if (serum) state.putBoolean("crafted",true);
        String goal="";
        if (t>=26000) {
            if (chase) goal="ПОКИНЬ ЛІКАРНЮ";
            else if (night && t>=45000) goal="Переживи ніч";
            else if (ringing && inside) goal="Телефон • реєстратура";
            else if (!has(state,"found")) {
                if (has(state,"seen")) goal="Знайди лікарню №29";
                else if (t<27000) goal="Знайди джерело звуку";
                else goal=p.getInventory().contains(stack->stack.is(Archive.PHOTO))?"Переверни фото • ПКМ":"Озирнись. Знайди фото";
            } else if (!inside && !has(state,"crafted")) goal="Увійди до лікарні";
            else if (!choice && count==0) goal=has(state,"chess")?"ПКМ по шахівниці":"Знайди шахову кімнату";
            else if (count<8 && !has(state,"office") && count==0) goal="Знайди кабінет 205";
            else if (count<8) goal="Архів • прочитано "+count+"/8";
            else if (second) goal=night?"Переживи ніч":"Дочекайся ночі";
            else if (!readRecipe) goal="Знайди рецепт • B03";
            else if (!has(state,"crafted")) goal="Виготов сироватку X-29";
        }
        if (!state.equals(old)) store.set(KEY,state.copy());
        boolean guide=!inside && (has(state,"seen")||has(state,"found"));
        if (!second) {
            goal=t>=96000?Finale.goal(server,p,t):t>=72000?FourthDay.goal(server,p,t):ThirdDay.goal(server,p,t,mask,has(state,"crafted"));
            guide=!inside && (t>=72000?goal.contains("лікарні"):goal.contains("B0")||goal.contains("лікарн"));
        }
        int flags=(inside?Link.Status.INSIDE:0)|(guide?Link.Status.GUIDE:0)|(ringing?Link.Status.RING:0)
            |(chase?Link.Status.CHASE:0)|(choice?Link.Status.ANSWERED:0);
        var status=new Link.Status(entrance,goal,distance,flags);
        if (!status.equals(last.get(p)) || server.getTickCount()%100==0) {
            Link.send(p,status);
            last.put(p,status);
        }
    }
}
