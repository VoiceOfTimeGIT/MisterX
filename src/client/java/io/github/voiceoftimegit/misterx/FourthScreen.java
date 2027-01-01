package io.github.voiceoftimegit.misterx;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

final class FourthScreen extends Screen {
    private static final String[] CHOICES={"Я врятую тебе.","Я зупиню тебе.","Ти вже не людина."};
    final String mode;
    private boolean wrong;
    FourthScreen(String mode) {
        super(Component.literal("Спогади"));
        this.mode=mode;
        Reader.sound("unfold",null);
    }
    static String paper(Item item) {
        if (item==Archive.CLASS) return "photo";
        if (item==Archive.LETTER) return "letter";
        if (item==Archive.INSIDE) return "inside";
        if (item==Archive.LOCKED) return "locked";
        return null;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if (!e.isLeftMouse()) return false;
        int x=(int)e.x()-width/2,y=(int)e.y()-height/2;
        if (mode.equals("dialog")) {
            if (Math.abs(x)<116 && y>=-19 && y<59) {
                SecondDay.answer("4/"+((y+19)/26));
                onClose();
            }
        } else if (mode.equals("chess") && x>=-80 && x<80 && y>=-76 && y<84) {
            if ((x+80)/20==6 && (y+76)/20==1) {
                SecondDay.answer("4/mate");
                onClose();
            } else { wrong=true; Reader.sound("knock",null); }
        }
        return true;
    }
    private void center(GuiGraphicsExtractor g,String text,int y,int color) {
        g.text(font,text,(width-font.width(text))/2,y,color,false);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int x=width/2,y=height/2;
        switch (mode) {
            case "photo" -> {
                int w=Math.min(width-18,(height-20)*3/2);
                g.blit(GuiPipeline.TEXTURED,Archive.id("textures/gui/class.png"),x-w/2,y-w/3,0,0,w,w*2/3,w,w*2/3);
            }
            case "dialog" -> {
                g.fill(x-122,y-61,x+122,y+63,0xed101924);
                center(g,"Пообіцяй, що зупиниш мене.",y-45,0xff88ddff);
                for (int i=0;i<3;i++) {
                    int v=y-19+i*26;
                    boolean over=Math.abs(g.mouseX()-x)<116 && g.mouseY()>=v && g.mouseY()<v+26;
                    g.fill(x-116,v,x+116,v+23,over?0xff46627b:0xff273747);
                    center(g,CHOICES[i],v+7,0xfff2e9d9);
                }
            }
            case "chess" -> {
                g.fill(x-124,y-104,x+124,y+105,0xff201c1a);
                center(g,wrong?"Спробуй ще раз":"Мат за хід • куди піде ферзь?",y-95,0xfff5e3c8);
                for (int i=0;i<8;i++) {
                    g.text(font,""+(8-i),x-93,y-70+i*20,0xffeee0ce);
                    g.text(font,""+(char)('a'+i),x-73+i*20,y+88,0xffeee0ce);
                    for (int j=0;j<8;j++) {
                        int u=x-80+j*20,v=y-76+i*20;
                        g.fill(u,v,u+20,v+20,(i+j)%2==0?0xffddc7a7:0xff855e47);
                        if (i==0&&j==7||i==2&&j==5||i==3&&j==6) {
                            g.fill(u+2,v+2,u+18,v+18,i==0?0xff211f29:0xfff9f6ed);
                            g.text(font,i==3?"Ф":"К",u+7,v+6,i==0?0xffffffff:0xff302422,false);
                        }
                    }
                }
            }
            default -> {
                String[] lines=switch(mode) {
                    case "inside" -> new String[]{"Дякуємо, що впустив нас."};
                    case "locked" -> new String[]{"Ти справді думав, що нам","потрібен твій дозвіл?"};
                    default -> new String[]{"Ти багато дізнався про нашу сім’ю.","Але ти досі не знаєш найголовнішого.",
                        "Ми ніколи не хотіли йому зла.","Ми просто хотіли жити.","МістерО."};
                };
                g.fill(x-123,y-68,x+123,y+68,0xffe0cea7);
                for (int i=0;i<lines.length;i++) center(g,lines[i],y-lines.length*10+i*20,0xff512622);
            }
        }
    }
}
