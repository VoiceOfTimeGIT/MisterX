package io.github.voiceoftimegit.misterx;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class SecondDay {
    private static final Identifier KEY = Archive.id("second_day");
    static int glitch, frozen;
    private final Scenes scenes;
    private BlockPos door;
    private boolean answered;

    SecondDay(Haunting audio) {
        scenes = new Scenes(audio);
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        ClientTickEvents.END_CLIENT_TICK.register(scenes::tick);
        HudElementRegistry.addLast(Archive.id("objective"),scenes::draw);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc) -> {
            door=null;
            answered=false;
            scenes.reset();
        });
        UseItemCallback.EVENT.register((player,level,hand) -> {
            if (!player.getItemInHand(hand).is(Archive.PHOTO)) return InteractionResult.PASS;
            if (level.isClientSide() && door!=null)
                Minecraft.getInstance().gui.setScreen(new ClueScreen(door,false,this::answer));
            return InteractionResult.SUCCESS;
        });
        UseBlockCallback.EVENT.register((player,level,hand,hit) -> {
            if (!level.isClientSide() || door==null || player.isSpectator()) return InteractionResult.PASS;
            var pos=hit.getBlockPos().subtract(door);
            if (pos.equals(new BlockPos(-10,1,4)) && level.getBlockState(hit.getBlockPos()).is(Archive.phone)) {
                answer("call");
                return InteractionResult.SUCCESS;
            }
            if (pos.getX()>=-14 && pos.getX()<=-11 && pos.getZ()>=18 && pos.getZ()<=21
                && pos.getY()>=0 && pos.getY()<=1 && !answered && level.getOverworldClockTime()>=24000) {
                Minecraft.getInstance().gui.setScreen(new ClueScreen(door,true,this::answer));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    private static void client(MinecraftServer server,Runnable action) {
        var mc=Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.getSingleplayerServer()==server && mc.player!=null && mc.level!=null) action.run();
        });
    }

    private void answer(String key) {
        var mc=Minecraft.getInstance();
        var server=mc.getSingleplayerServer();
        if (server==null || mc.player==null) return;
        var uuid=mc.player.getUUID();
        server.execute(() -> {
            var player=server.getPlayerList().getPlayer(uuid);
            if (player==null || player.level()!=server.overworld()) return;
            var data=server.getCommandStorage().get(KEY);
            if (has(data,key)) return;
            if (key.equals("call")) {
                if (!has(data,"ring")) return;
            } else if (!key.equals("seen")) {
                if (has(data,"yes") || has(data,"no")) return;
                data.putBoolean("chess",true);
                if (key.equals("yes")) {
                    var piece=new ItemStack(Archive.KING);
                    if (!player.addItem(piece)) drop(player,player.position(),piece);
                }
            }
            data.putBoolean(key,true);
            server.getCommandStorage().set(KEY,data);
            client(server,()->scenes.event(key));
        });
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

    private void tick(MinecraftServer server) {
        if (!server.isSingleplayer() || server.getTickCount()%5!=0) return;
        var level=server.overworld();
        var p=level.players().stream().filter(v->server.isSingleplayerOwner(v.nameAndId())).findFirst().orElse(null);
        long t=level.getOverworldClockTime();
        var entrance=Hospital.entrance(server).orElse(null);
        if (p==null || !p.isAlive() || entrance==null || t>=120000) {
            client(server,scenes::hide);
            return;
        }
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
            client(server,scenes::hide);
            return;
        }
        client(server,()->{door=entrance; scenes.door=entrance;});
        Consumer<String> once=key->{
            if (!has(state,key)) {
                state.putBoolean(key,true);
                client(server,()->scenes.event(key));
            }
        };
        boolean second=t<48000;
        boolean night=second && t>=36000;
        boolean choice=has(state,"yes")||has(state,"no");
        boolean readRecipe=(mask&256)!=0;
        if (t<26000) once.accept("morning");
        if (t>=26000 && !has(state,"found")) {
            once.accept("signal");
            if (t>=27000 && !has(state,"seen") && distance>10 &&
                !p.getInventory().contains(stack->stack.is(Archive.PHOTO))
                && level.getGameTime()>=state.getLongOr("nextPhoto",0)) {
                photo(p);
                state.putLong("nextPhoto",level.getGameTime()+1200);
                once.accept("photo");
            }
            int[] ranges={200,150,100,75,50,25,10};
            for (int r:ranges) if (distance<=r && !has(state,"near"+r)) {
                if (distance>=r-23 || r==10) once.accept("near"+r);
                else state.putBoolean("near"+r,true);
            }
            if (distance<=10) state.putBoolean("found",true);
        }
        if (inside) {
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
                client(server,()->scenes.event("wake"));
            }
            if (t<38000) once.accept("evening");
            if (t>=38000) once.accept("ring");
            if (t>=40000 && t<42000 && inside) once.accept("father");
            if (t>=42000 && t<43000) once.accept("midnight");
            if (inside && t>=42800 && t<42960 && !has(state,"escape"))
                once.accept("peek");
            if (t>=45000) once.accept("sorry");
        }
        if (!second && t<50000) once.accept("dawn");
        // A late arrival can still answer the telephone after the second night.
        if (!second && inside) once.accept("ring");
        boolean chase=night && inside && t>=43000 && t<45000 && !has(state,"caught");
        if (chase) {
            once.accept("escape");
            if (!state.contains("chaseStart")) state.putLong("chaseStart",level.getGameTime());
            if (level.getGameTime()-state.getLongOr("chaseStart",0)>=35) once.accept("lunge");
        } else state.remove("chaseStart");
        boolean ringing=has(state,"ring")&&!has(state,"call");
        var phone=entrance.offset(-10,1,4);
        if (distance<40 && level.hasChunkAt(phone)) {
            var block=level.getBlockState(phone);
            // Only fill the original empty reception counter in an older hospital.
            if (!has(state,"installed") && block.isAir() && level.getBlockState(phone.below()).is(Blocks.DARK_OAK_PLANKS)) {
                level.setBlockAndUpdate(phone,Archive.phone.defaultBlockState());
            }
            state.putBoolean("installed",true);
            boolean lift=ringing && inside && server.getTickCount()%125<55 && server.getTickCount()%10==0;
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
            } else if (!has(state,"entered")) goal="Увійди до лікарні";
            else if (!choice && count==0) goal=has(state,"chess")?"ПКМ по шахівниці":"Знайди шахову кімнату";
            else if (count<8 && !has(state,"office") && count==0) goal="Знайди кабінет 205";
            else if (count<8) goal="Архів • прочитано "+count+"/8";
            else if (second) goal=night?"Переживи ніч":"Дочекайся ночі";
            else if (!readRecipe) goal="Знайди рецепт • B03";
            else if (!has(state,"crafted")) goal="Виготов сироватку X-29";
        }
        if (!state.equals(old)) store.set(KEY,state.copy());
        String objective=goal;
        boolean guide=!inside && (has(state,"seen")||has(state,"found"));
        client(server,()->{
            answered=choice;
            scenes.update(objective,distance,inside,guide,ringing,chase);
        });
    }
}
