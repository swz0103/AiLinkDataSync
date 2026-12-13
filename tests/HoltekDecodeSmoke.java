public final class HoltekDecodeSmoke {
    static int decode(int x) {
        if (x == 0xffffff) return 65535;
        return (((x & 0xf00) | ((x >>> 16) & 255)) - (((x & 255) << 2) + ((x >>> 12) & 15))) / 2;
    }
    static boolean valid(int z) { return z >= 75 && z < 1501; }
    public static void main(String[] args) {
        if (decode(0xffffff)!=65535 || decode(0x000400)!=512 || decode(0x000401)!=510 || decode(0x000001)!=-2 || decode(0x000003)!=-6 || decode(0x010000)!=0 || decode(0x001000)!=0) throw new AssertionError("decode");
        if (!valid(75)||!valid(1500)||valid(74)||valid(1501)) throw new AssertionError("range");
        System.out.println("Holtek candidate decoder synthetic vectors passed");
    }
}
