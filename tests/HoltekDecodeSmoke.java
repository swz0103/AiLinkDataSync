package tw.local.ailinksync;
public final class HoltekDecodeSmoke {
    public static void main(String[] args) {
        if (HoltekCandidate.decode(0xffffff)!=65535 || HoltekCandidate.decode(0x000400)!=512 || HoltekCandidate.decode(0x000401)!=510 || HoltekCandidate.decode(0x000001)!=-2 || HoltekCandidate.decode(0x000003)!=-6 || HoltekCandidate.decode(0x010000)!=0 || HoltekCandidate.decode(0x001000)!=0) throw new AssertionError("decode");
        if (!HoltekCandidate.valid(75)||!HoltekCandidate.valid(1500)||HoltekCandidate.valid(74)||HoltekCandidate.valid(1501)) throw new AssertionError("range");
        System.out.println("Holtek candidate decoder synthetic vectors passed");
    }
}
