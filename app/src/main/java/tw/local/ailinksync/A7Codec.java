package tw.local.ailinksync;
import java.util.*;
final class A7Codec {
 interface Crypto {byte[] transform(byte[] cid,byte[] payload,String mac) throws Exception;}
 static byte[] payload(byte[] f){if(f==null||f.length<7||(f[0]&255)!=167||(f[f.length-1]&255)!=122||(f[3]&255)!=f.length-6)throw new IllegalArgumentException("frame");int sum=0;for(int i=1;i<f.length-2;i++)sum+=f[i]&255;if((sum&255)!=(f[f.length-2]&255))throw new IllegalArgumentException("checksum");return Arrays.copyOfRange(f,4,f.length-2);}
 static byte[] decode(byte[] f,String mac,Crypto crypto)throws Exception{byte[] p=payload(f);if((f[1]&255)!=0||(f[2]&255)!=19)throw new IllegalArgumentException("CID");if(!mac.matches("(?i)[0-9a-f]{2}(:[0-9a-f]{2}){5}"))throw new IllegalArgumentException("MAC");byte[] out=crypto.transform(new byte[]{f[1],f[2]},p.clone(),mac);if(out==null||out.length!=p.length)throw new IllegalStateException("crypto output");return out;}
 static byte[] sdk(byte[] cid,byte[] p,String mac)throws Exception{return (byte[])Class.forName("com.elinkthings.ailinksecretlib.AiLinkBleCheckUtil").getMethod("mcuEncrypt",byte[].class,byte[].class,String.class).invoke(null,cid,p,mac);}
 static byte[] hex(String s){s=s.replaceAll("\\s+","");if(!s.matches("(?i)([0-9a-f]{2})+"))throw new IllegalArgumentException("hex");byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}
 static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02X",v&255));return s.toString();}
}
