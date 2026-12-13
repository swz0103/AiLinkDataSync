package tw.local.ailinksync;
import java.util.Arrays;
final class A6Frame {
 static byte[] wrap(byte[] p){if(p.length<1||p.length>255)throw new IllegalArgumentException("length");byte[] f=new byte[p.length+4];f[0]=(byte)0xa6;f[1]=(byte)p.length;System.arraycopy(p,0,f,2,p.length);int sum=0;for(int i=1;i<f.length-2;i++)sum+=f[i]&255;f[f.length-2]=(byte)sum;f[f.length-1]=0x6a;return f;}
 static byte[] handshake(int cmd,byte[] key){if((cmd!=35&&cmd!=36)||key.length!=16)throw new IllegalArgumentException("handshake");byte[] f=new byte[20];f[0]=(byte)0xa6;f[1]=17;f[2]=(byte)cmd;System.arraycopy(key,0,f,3,16);int sum=0;for(int i=1;i<19;i++)sum+=f[i]&255;f[19]=(byte)sum;return f;}
 static byte[] handshakeData(byte[] f){if(f==null||f.length!=20||(f[0]&255)!=166||f[1]!=17||(f[2]!=35&&f[2]!=36))throw new IllegalArgumentException("handshake");int sum=0;for(int i=1;i<19;i++)sum+=f[i]&255;if((sum&255)!=(f[19]&255))throw new IllegalArgumentException("handshake checksum");return Arrays.copyOfRange(f,3,19);}
 static byte[] payload(byte[] f){if(f==null||f.length<5||(f[0]&255)!=0xa6||f[f.length-1]!=0x6a||(f[1]&255)!=f.length-4)throw new IllegalArgumentException("A6 frame");int sum=0;for(int i=1;i<f.length-2;i++)sum+=f[i]&255;if((sum&255)!=(f[f.length-2]&255))throw new IllegalArgumentException("A6 checksum");return Arrays.copyOfRange(f,2,f.length-2);}
}
