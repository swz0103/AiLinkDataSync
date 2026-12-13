package tw.local.ailinksync;
import java.util.Locale;

/** AiLink BM read-only product identity, protocol manual section 5.1.15.
 * Algorithm IDs are vendor-specific; an identity is not proof of algorithm equivalence.
 */
final class AlgorithmIdentity {
    final int cid,vid,pid,flags;
    private AlgorithmIdentity(int flags,int cid,int vid,int pid){
        this.flags=flags;this.cid=cid;this.vid=vid;this.pid=pid;
    }
    static byte[] request(){return A6Frame.wrap(new byte[]{0x1e});}
    static AlgorithmIdentity parse(byte[] frame){
        byte[] p=A6Frame.payload(frame);
        if(p.length!=8||p[0]!=0x1e)throw new IllegalArgumentException("identity reply");
        return new AlgorithmIdentity(p[1]&255,word(p,2),word(p,4),word(p,6));
    }
    private static int word(byte[] p,int i){return ((p[i]&255)<<8)|(p[i+1]&255);}
    private String value(int flag,int val){return (flags&flag)==0||val==0?"unknown":String.format(Locale.ROOT,"%04X",val);}
    String describe(){return "identityCID="+value(1,cid)+" identityVID="+value(2,vid)+" identityPID="+value(4,pid);}
    boolean eightElectrode(){return (flags&1)!=0&&cid==0x13;}
    static String annotation(AlgorithmIdentity id){
        return id==null?"identityCID=unknown identityVID=unknown identityPID=unknown":id.describe();
    }
}
