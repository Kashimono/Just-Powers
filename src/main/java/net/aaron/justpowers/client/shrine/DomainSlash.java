package net.aaron.justpowers.client.shrine;

/** Short, staggered cutting strokes. The head opens first and the tail snaps shut behind it. */
public record DomainSlash(long bits, int frame, int frames) {
    public static final int BLACK=0x080307;
    public static final int RED=0xff1022;

    public static DomainSlash sample(long seed, int slot, long visualFrame) {
        int frames=3+(slot&1);
        long t=visualFrame+(slot/2)%frames;
        long bits=mix(seed+7919L*slot+0x9e3779b97f4a7c15L*(t/frames));
        return new DomainSlash(bits,(int)(t%frames),frames);
    }

    public double length(double radius) {
        double n=((bits>>>48)&1023)/1023.0;
        double length=switch ((int)(bits>>>58)&7) {
            case 0,1,2 -> 1.4+3*n;
            case 3,4,5 -> 5+6*n;
            case 6 -> 12+9*n;
            default -> 22+24*n;
        };
        return Math.min(radius*1.4,length);
    }

    public int color() { return bits<0 ? BLACK : RED; }
    public int edge() { return bits<0 ? RED : BLACK; }
    public double tail() { return frame==frames-1 ? 0.18 : frame==2 ? -0.64 : -1; }
    public double tip() { return frame==0 ? -0.16 : 1; }
    public int opacity() { return frame==frames-1 ? 144 : 250; }

    private static long mix(long x) {
        x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;
        x=(x^(x>>>27))*0x94d049bb133111ebL;
        return x^(x>>>31);
    }
}
