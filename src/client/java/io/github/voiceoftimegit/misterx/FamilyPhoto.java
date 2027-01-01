package io.github.voiceoftimegit.misterx;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class FamilyPhoto extends Screen {
    private final boolean note;
    private final Runnable scare;
    private int age;
    FamilyPhoto(boolean note,Runnable scare) {
        super(Component.literal(note?"Записка від М":"Сімейний портрет"));
        this.note=note;
        this.scare=scare;
        Reader.sound("unfold",null);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (++age==100 && !note) Reader.sound("scratch",null);
    }
    @Override public void onClose() {
        super.onClose();
        if (!note && age>=100) scare.run();
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        if (note) {
            int x=width/2-103,y=height/2-56;
            g.fill(x-2,y-2,x+208,y+114,0xff8b6547);
            g.fill(x,y,x+206,y+112,0xffecd8b4);
            g.text(font,"Для мого хорошого хлопчика.",x+14,y+20,0xff49281c,false);
            g.text(font,"Не забудь випити.",x+14,y+42,0xff49281c,false);
            g.text(font,"З любов’ю, мама.",x+98,y+82,0xff7d3232,false);
            return;
        }
        int w=Math.min(width-26,(height-24)*3/2),h=w*2/3,x=(width-w)/2,y=(height-h)/2;
        g.fill(x-4,y-4,x+w+4,y+h+4,0xffe9d6b5);
        g.blit(GuiPipeline.TEXTURED,Archive.id("textures/gui/family.png"),x,y,0,0,w,h,w,h);
        if (age<100) return;
        for (int[] eye:new int[][]{{77,104},{105,97},{306,92},{334,98}}) {
            int u=x+eye[0]*w/400,v=y+eye[1]*h/267,r=Math.max(1,w/180);
            int shift=(eye[0]<200?1:-1)*Math.max(0,120-age)*r/12;
            g.fill(u-2*r,v-r,u+2*r,v+r,0xcce1d1b8);
            g.fill(u+shift-r,v-r,u+shift+r,v+r,0xff1b120e);
            g.fill(u+shift,v-1,u+shift+1,v,0xfffef5da);
        }
        if (age%11<3) g.fill(x,y+h/3,x+w,y+h/3+2,0x994c2821);
    }
}
