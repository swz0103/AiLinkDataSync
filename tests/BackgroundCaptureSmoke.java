package tw.local.ailinksync;
public class BackgroundCaptureSmoke {
    static final String MAC="01:02:03:04:05:06";
    static byte[] frame(String hex){
        byte[] p=A7Codec.local(new byte[]{0,19},A7Codec.hex(hex),MAC);
        byte[] out=new byte[p.length+6];out[0]=(byte)167;out[2]=19;out[3]=(byte)p.length;
        System.arraycopy(p,0,out,4,p.length);
        int sum=0;for(int i=1;i<out.length-2;i++)sum+=out[i]&255;
        out[out.length-2]=(byte)sum;out[out.length-1]=122;return out;
    }
    static String measurement(BackgroundCapture c)throws Exception{
        String result=null;
        for(String packet:new String[]{"01020002BC1000","020100","020302000004000100","020303000003000100",
            "020304000002000100","020305000003000100","020307000005000100","020400000000000100","0F00"})
            result=c.data(frame(packet),MAC);
        return result;
    }
    static void verified(BackgroundCapture c,boolean reverse){
        byte[] nonce=new byte[16],peer=new byte[16];peer[0]=1;
        c.start(nonce);
        byte[] confirmation=A6Frame.handshake(36,HandshakeTea.protocol(nonce));
        byte[] challenge=A6Frame.handshake(35,peer);
        if(reverse)c.control(confirmation);
        if(c.control(challenge)!=null||c.ready())throw new AssertionError("reply must wait for write");
        if(!reverse)c.control(confirmation);
        if(c.ready())throw new AssertionError("ready before writes");
        byte[] reply=c.written(true);
        if(reply==null||!java.util.Arrays.equals(reply,A6Frame.handshake(36,HandshakeTea.protocol(peer))))throw new AssertionError("reply");
        if(c.ready())throw new AssertionError("reply not acknowledged");
        c.written(true);
        if(!c.ready())throw new AssertionError("verified");
    }
    public static void main(String[] args)throws Exception{
        BackgroundCapture c=new BackgroundCapture();
        if(measurement(c)!=null)throw new AssertionError("unauthenticated capture");
        for(boolean reverse:new boolean[]{false,true}){
            verified(c,reverse);
            String result=measurement(c);
            if(result==null||!result.contains("singleFrequencyReady=true"))throw new AssertionError("complete session");
            if(c.data(frame("0F00"),MAC)!=null)throw new AssertionError("duplicate completion");
            c.reset();
            if(measurement(c)!=null)throw new AssertionError("stale connection");
        }
        c.start(new byte[16]);c.written(false);
        if(c.ready()||measurement(c)!=null)throw new AssertionError("write failure");
        c.start(new byte[16]);c.control(A6Frame.handshake(36,new byte[16]));
        if(c.ready()||measurement(c)!=null)throw new AssertionError("bad challenge");
        verified(c,false);
        c.data(frame("01020002BC1000"),MAC);c.data(frame("020100"),MAC);c.reset();
        verified(c,true);
        if(c.data(frame("0F00"),MAC)!=null)throw new AssertionError("partial session reused");
        System.out.println("Background handshake and capture checks passed");
    }
}
