package jp.nestaida.gsiworld.palette;

/** sRGB to CIE L*a*b* (D65) conversion and perceptual distance. */
final class ColorSpace {
    private ColorSpace() {}
    static double[] lab(int red, int green, int blue) {
        double r=linear(red/255.0), g=linear(green/255.0), b=linear(blue/255.0);
        double x=(0.4124564*r+0.3575761*g+0.1804375*b)/0.95047;
        double y=(0.2126729*r+0.7151522*g+0.0721750*b);
        double z=(0.0193339*r+0.1191920*g+0.9503041*b)/1.08883;
        double fx=f(x), fy=f(y), fz=f(z);
        return new double[]{116*fy-16,500*(fx-fy),200*(fy-fz)};
    }
    private static double linear(double c) { return c<=0.04045?c/12.92:Math.pow((c+0.055)/1.055,2.4); }
    private static double f(double t) { double d=6.0/29.0; return t>d*d*d?Math.cbrt(t):t/(3*d*d)+4.0/29.0; }
}