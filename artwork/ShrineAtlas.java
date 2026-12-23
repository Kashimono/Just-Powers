import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** Hand-tuned 4x4 timber, tile, tooth, stone and light palette for the shrine model. */
class ShrineAtlas {
    public static void main(String[] args) throws Exception {
        int[] palette = {0x150e16,0x32161a,0x521b16,0x8a3923,
                         0x322633,0x68202b,0xc5a084,0x090408,
                         0x9e4121,0xff7620,0xffcb62,0x1e0d12,
                         0x443039,0x744435,0xb88453,0xd82427};
        BufferedImage tex=new BufferedImage(1024,1024,BufferedImage.TYPE_INT_ARGB);
        Random rng=new Random(8276);
        for(int i=0;i<16;i++) for(int y=0;y<256;y++) for(int x=0;x<256;x++) {
            double grain=0.92+rng.nextDouble()*0.16;
            if(i==4 || i==0) {
                int row=y/6;
                int u=(x+(row%2)*4)%8;
                grain*=y%6==0?0.55:y%6==1?1.3:u==0?0.68:u==1?1.22:1;
            } else if(i==1 || i==2 || i==3 || i==11) {
                grain*=0.91+0.1*Math.sin(x*1.6+y*0.09)+0.1*Math.sin(x*0.7-y*0.05);
                if(x%12==0) grain*=0.59;
                if(x%12==1) grain*=1.24;
            } else if(i==6 || i==14) {
                grain*=0.84+0.12*Math.cos(x*0.84+y*0.14)+0.07*Math.cos(y*0.76);
            } else if(i==12 || i==13) {
                if(y%5==0 || (x+4*(y/5))%11==0) grain*=0.63;
            } else if(i==9 || i==10) grain*=1+0.24*Math.sin(y*0.85);
            int c=palette[i], pixel=0xff000000;
            for(int k=0;k<=16;k+=8) pixel |= Math.min(255,(int)(((c>>k)&255)*grain))<<k;
            tex.setRGB((i%4)*256+x,(i/4)*256+y,pixel);
        }
        ImageIO.write(tex,"png",new File("src/main/resources/assets/justpowers/textures/entity/malevolent_shrine.png"));
    }
}
