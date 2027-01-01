package io.github.voiceoftimegit.misterx;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class ClueScreen extends Screen {
    private final BlockPos door;
    private final Consumer<String> answer;
    private final boolean chess;
    private boolean back;

    ClueScreen(BlockPos door, boolean chess, Consumer<String> answer) {
        super(Component.literal(chess ? "Ти зіграєш зі мною?" : "Стара фотографія"));
        this.door = door;
        this.chess = chess;
        this.answer = answer;
        Reader.sound("unfold",null);
    }

    private void flip() {
        back = !back;
        if (back) answer.accept("seen");
        Reader.sound("fold",null);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (!chess && (event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_SPACE || event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_RETURN)) {
            flip();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (!e.isLeftMouse()) return false;
        if (!chess) flip();
        else {
            double dx=e.x()-width/2, dy=e.y()-height/2;
            if (Math.abs(dx)>85 || Math.abs(dx)<5 || dy<4 || dy>30) return false;
            onClose();
            answer.accept(dx<0?"yes":"no");
        }
        return true;
    }

    private void center(GuiGraphicsExtractor g,String value,int y,int color) {
        g.text(font,value,(width-font.width(value))/2,y,color,false);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int x=width/2, y=height/2;
        if (chess) {
            g.fill(x-105,y-45,x+105,y+48,0xee171418);
            center(g,title.getString(),y-23,Voice.X.color|0xff000000);
            for (int sign : new int[]{-1,1}) {
                int u=x+45*sign;
                boolean hover=Math.abs(g.mouseX()-u)<40 && g.mouseY()>=y+4 && g.mouseY()<=y+30;
                g.fill(u-40,y+4,u+40,y+30,hover?0xff97453f:0xff423438);
                g.text(font,sign<0?"Так":"Ні",u-8,y+13,0xfff3e4cf,false);
            }
            return;
        }
        g.fill(x-119,y-88,x+119,y+88,0xffe7d4ad);
        if (!back) {
            g.blit(GuiPipeline.TEXTURED,Archive.id("textures/gui/hospital.png"),x-111,y-80,0,0,222,134,222,134);
            center(g,"Лікарня №29     /     21.11",y+65,0xff4c3932);
        } else {
            center(g,"Вони досі там.",y-52,0xff474046);
            center(g,"Знайди мене.",y-32,0xff474046);
            center(g,"Будь ласка.",y-12,0xff474046);
            center(g,"X  "+door.getX()+"     Z  "+door.getZ(),y+32,0xff802c24);
        }
        center(g,"Клік — перевернути     Esc — закрити",y+96,0xffffffff);
    }
}
