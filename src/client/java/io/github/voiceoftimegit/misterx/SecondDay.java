package io.github.voiceoftimegit.misterx;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;

final class SecondDay {
    static int glitch, frozen;
    private final Scenes scenes;
    private BlockPos door;
    private boolean answered;

    SecondDay(Haunting audio) {
        scenes = new Scenes(audio);
        ClientTickEvents.END_CLIENT_TICK.register(scenes::tick);
        HudElementRegistry.addLast(Archive.id("objective"),scenes::draw);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc) -> {
            door=null;
            answered=false;
            scenes.reset();
        });
        UseItemCallback.EVENT.register((player,level,hand) -> {
            var held=player.getItemInHand(hand);
            var mode=FourthScreen.paper(held.getItem());
            if (mode!=null && level.isClientSide()) {
                Minecraft.getInstance().gui.setScreen(new FourthScreen(mode));
                if (mode.equals("letter")) scenes.fourth("look",BlockPos.ZERO);
                return InteractionResult.SUCCESS;
            }
            if (level.isClientSide() && (held.is(Archive.FAMILY)||held.is(Archive.NOTE))) {
                Minecraft.getInstance().gui.setScreen(new FamilyPhoto(held.is(Archive.NOTE),scenes::scare));
                return InteractionResult.SUCCESS;
            }
            if (!player.getItemInHand(hand).is(Archive.PHOTO)) return InteractionResult.PASS;
            if (level.isClientSide() && door!=null)
                Minecraft.getInstance().gui.setScreen(new ClueScreen(door,false,SecondDay::answer));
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
                && pos.getY()>=0 && pos.getY()<=1 && !answered && level.getOverworldClockTime()>=24000 && level.getOverworldClockTime()<72000) {
                Minecraft.getInstance().gui.setScreen(new ClueScreen(door,true,SecondDay::answer));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    void status(Link.Status status) {
        door=scenes.door=status.door();
        answered=status.has(Link.Status.ANSWERED);
        scenes.update(status.objective(),status.distance(),status.has(Link.Status.INSIDE),
            status.has(Link.Status.GUIDE),status.has(Link.Status.RING),status.has(Link.Status.CHASE));
    }

    void event(Link.Event event) {
        if (event.name().startsWith("5/")) { scenes.fifth(event.name().substring(2),event.door()); return; }
        if (event.name().startsWith("4/")) { scenes.fourth(event.name().substring(2),event.door()); return; }
        if (event.name().startsWith("3/")) { scenes.third(event.name().substring(2),event.door()); return; }
        if (event.name().equals("hide")) {
            door=null;
            answered=false;
            scenes.hide();
        } else {
            door=scenes.door=event.door();
            scenes.event(event.name());
        }
    }

    static void answer(String key) {
        if (ClientPlayNetworking.canSend(Link.Action.TYPE)) ClientPlayNetworking.send(new Link.Action(key));
    }
}
