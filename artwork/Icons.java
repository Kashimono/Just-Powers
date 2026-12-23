import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Editable pixel glyphs. From the repository root, run java artwork/Icons.java. */
class Icons {
    static final int RED=0xe73349, PINK=0xff8480, LIGHT=0xfff0d5, GOLD=0xffbb58, DARK=0x641831;
    static Graphics2D g;
    static void shape(int color, int... xy) {
        Polygon p = new Polygon();
        for (int i=0; i<xy.length; i+=2) p.addPoint(xy[i],xy[i+1]);
        g.setColor(new Color(color));
        g.fillPolygon(p);
    }
    static void star(int x,int y,int r) {
        shape(LIGHT,x,y-r,x+1,y-1,x+r,y,x+1,y+1,x,y+r,x-1,y+1,x-r,y,x-1,y-1);
    }
    static void draw(String name) {
        switch(name) {
            case "shrine" -> {
                shape(RED,3,5,16,8,29,5,26,11,6,11);
                shape(LIGHT,2,4,16,6,30,4,28,7,16,8,4,7);
                for(int x : new int[]{8,20}) {
                    shape(RED,x,10,x+4,10,x+4,26,x-1,28);
                    shape(PINK,x,11,x+1,11,x+1,24,x,25);
                }
                shape(GOLD,4,13,28,13,28,15,4,15);
                shape(LIGHT,16,16,19,20,16,24,13,20);
            }
            case "arc" -> {
                shape(RED,2,28,7,17,13,10,22,5,31,3,20,9,12,18,10,24,20,21);
                shape(LIGHT,3,26,9,15,15,9,27,4,16,11,10,17);
                shape(PINK,12,25,25,16,21,21);
                star(21,11,5);
            }
            case "edge" -> {
                shape(RED,3,6,10,8,28,28,17,21);
                shape(PINK,3,28,9,18,27,3,24,12,13,23);
                shape(LIGHT,4,27,16,13,26,5,14,19);
                star(16,16,10);
            }
            case "barrage" -> {
                for(int i=0;i<3;i++) {
                    int x=2+5*i,y=22+4*i;
                    shape(RED,x,y,x+5,y-12,x+19,y-21,x+8,y-9);
                    shape(LIGHT,x,y,x+8,y-12,x+17,y-19,x+7,y-13);
                }
                star(20,13,4);
            }
            case "lance" -> {
                shape(RED,3,30,9,20,3,23,13,12,11,8,27,5,25,19,21,17,12,28,14,22);
                shape(GOLD,6,26,15,11,28,4,22,16,18,15);
                shape(LIGHT,9,23,20,10,29,3,20,14);
            }
            case "field" -> {
                for(int i=0;i<2;i++) {
                    g.setColor(new Color(i==0?RED:PINK));
                    g.drawOval(2+i*4,13+i*2,27-i*8,12-i*4);
                }
                shape(LIGHT,16,3,18,15,24,18,18,19,16,27,14,19,7,18,14,16);
                star(6,12,4); star(26,9,4);
            }
            case "cathedral" -> {
                for (int x:new int[]{6,23}) {
                    shape(RED,x,12,x+3,12,x+3,26,x,26);
                    shape(GOLD,x+1,15,x+2,15,x+2,24,x+1,24);
                }
                shape(LIGHT,6,3,11,9,8,10,6,7);
                shape(LIGHT,26,3,21,9,24,10,26,7);
                shape(RED,2,8,8,10,16,2,24,10,30,8,27,14,5,14);
                shape(PINK,2,8,9,10,16,2,23,10,30,8,26,12,21,12,16,6,11,12,6,12);
                shape(0x140710,9,14,23,14,23,25,16,29,9,25);
                for (int x=10;x<=19;x+=3) {
                    shape(LIGHT,x,14,x+3,14,x+1,x==10||x==19?21:18);
                    shape(GOLD,x,25,x+3,25,x+2,21);
                }
                shape(RED,5,24,16,27,27,24,23,28,16,30,9,28);
                star(16,11,3);
            }
            case "blood" -> {
                shape(RED,16,2,25,16,25,22,21,27,16,29,11,27,7,22,7,16);
                shape(PINK,16,5,10,18,11,24,8,21,8,16);
                shape(LIGHT,2,19,11,18,14,13,17,21,20,16,23,18,30,19,20,20,16,25,14,18,12,20);
            }
        }
    }
    public static void main(String[] args) throws Exception {
        File out = new File("src/main/resources/assets/justpowers/textures/gui");
        out.mkdirs();
        for (String name : "shrine arc edge barrage lance field cathedral blood".split(" ")) {
            var image = new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
            g=image.createGraphics();
            draw(name);
            g.dispose();
            for(int y=0;y<32;y++) for(int x=0;x<32;x++) {
                if(image.getRGB(x,y)!=0) continue;
                for(int j=Math.max(0,y-1);j<=Math.min(31,y+1);j++)
                    for(int i=Math.max(0,x-1);i<=Math.min(31,x+1);i++)
                        if((image.getRGB(i,j)>>>24)==255) image.setRGB(x,y,0xcc000000|DARK);
            }
            ImageIO.write(image,"png",new File(out,name+".png"));
        }
    }
}
