package io.github.voiceoftimegit.misterx;

import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class Reader extends Screen {
    private static final Watcher FIGURE = new Watcher();
    private static final int ROWS = 13;
    private static int darkness;
    private final int index;
    private final List<FormattedCharSequence> lines;
    private int page;

    static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            int index = Archive.FILES.indexOf(level.getBlockState(hit.getBlockPos()).getBlock());
            if (index < 0 || player.isSpectator()) return InteractionResult.PASS;
            if (level.isClientSide()) {
                var mc = Minecraft.getInstance();
                if (mc.gui.screen() == null && mc.getSingleplayerServer() != null)
                    mc.gui.setScreen(new Reader(index));
            }
            return InteractionResult.SUCCESS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null || mc.player == null || mc.isPaused()) return;
            if (darkness > 0) darkness--;
            FIGURE.tick(mc);
        });
        HudElementRegistry.addLast(Archive.id("blackout"), gui -> {
            if (darkness > 0) {
                int alpha = Math.min(235, Math.min(64-darkness, darkness)*24);
                gui.fill(0,0,gui.guiWidth(),gui.guiHeight(), alpha << 24);
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            darkness = 0;
            FIGURE.clear();
        });
    }

    Reader(int index) {
        super(Component.literal(Records.TITLES[index]));
        this.index = index;
        lines = font.split(Component.literal(Records.TEXT[index]), 216);
        sound("unfold", null);
    }

    static void sound(String name, Vec3 at) {
        Vec3 pos = at == null ? Vec3.ZERO : at;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(Archive.id(name),
            SoundSource.HOSTILE, .8f, 1, RandomSource.create(), false, 0,
            at == null ? SoundInstance.Attenuation.NONE : SoundInstance.Attenuation.LINEAR,
            pos.x, pos.y, pos.z, at == null));
    }

    int pages() {
        return (lines.size()+ROWS-1)/ROWS + (index == 8 ? 1 : 0);
    }

    private boolean turn(int delta) {
        int next = Math.clamp(page+delta,0,pages()-1);
        if (next != page) sound("unfold", null);
        page = next;
        return true;
    }

    @Override public boolean keyPressed(KeyEvent key) {
        return switch (key.key()) {
            case InputConstants.KEY_RIGHT, InputConstants.KEY_PAGEDOWN, InputConstants.KEY_SPACE -> turn(1);
            case InputConstants.KEY_LEFT, InputConstants.KEY_PAGEUP -> turn(-1);
            default -> super.keyPressed(key);
        };
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!event.isLeftMouse()) return false;
        return turn(event.x() < width/2 ? -1 : 1);
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        return turn(dy > 0 ? -1 : 1);
    }

    @Override public void onClose() {
        super.onClose();
        sound("fold", null);
        var server = minecraft.getSingleplayerServer();
        if (server == null || page+1 != pages()) return;
        server.execute(() -> {
            if (!Archive.markRead(server,index)) return;
            var door = Hospital.entrance(server).orElseThrow().offset(-4,6,20);
            minecraft.execute(() -> {
                if (minecraft.getSingleplayerServer() != server || minecraft.player == null) return;
                if (index == 6) darkness = 64;
                else if (index == 7) FIGURE.appear(minecraft, Vec3.atBottomCenterOf(door), 120);
                else {
                    var p = minecraft.player;
                    Vec3 behind = p.getEyePosition().subtract(p.getViewVector(1).scale(2));
                    sound("incident_"+(index+1), index == 0 ? behind : null);
                }
            });
        });
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int x=width/2-152, y=height/2-108;
        g.fill(x+3,y+4,x+307,y+220,0x80000000);
        g.blit(GuiPipeline.TEXTURED, Archive.id("textures/gui/file_"+(index+1)+".png"),
            x,y,0,0,304,216,304,216);
        int ink=0xff332a25, red=0xff872d27;
        g.text(font,"ЛІКАРНЯ №29    /    АРХІВ    •    0"+(index+1),x+72,y+14,red,false);
        g.text(font,title,x+72,y+30,ink,false);
        if (index == 8 && page+1 == pages()) recipe(g,x+72,y+53);
        else for (int i=0;i<ROWS && page*ROWS+i<lines.size();i++)
            g.text(font,lines.get(page*ROWS+i),x+72,y+47+i*11,ink,false);
        g.text(font,"<  "+(page+1)+" / "+pages()+"  >     Колесо / клік     Esc",x+72,y+194,red,false);
    }

    private void recipe(GuiGraphicsExtractor g, int x, int y) {
        var items = List.of(Items.REDSTONE,Archive.INJECTOR,Items.REDSTONE,
            Items.GOLD_INGOT,Archive.STABILIZER,Items.GOLD_INGOT,Items.GLASS,Items.IRON_INGOT,Items.GLASS);
        for (int i=0;i<9;i++) {
            int u=x+21*(i%3), v=y+21*(i/3);
            g.fill(u,v,u+20,v+20,0x40352116);
            g.item(new ItemStack(items.get(i)),u+2,v+2);
        }
        g.text(font,"→",x+70,y+27,0xff332a25,false);
        g.item(new ItemStack(Archive.SERUM),x+86,y+23);
        g.text(font,"Сироватка X-29",x+108,y+27,0xff872d27,false);
        String[] rows={"Редстоун • Ін’єктор • Редстоун","Золото • Стабілізатор • Золото",
            "Скло • Залізо • Скло","Метали — у злитках."};
        for (int i=0;i<4;i++) g.text(font,rows[i],x,y+74+i*13,0xff332a25,false);
    }
}
