package tw.local.ailinksync;
/** Structural diagnostics only: encrypted payload is not a measurement. */
final class BleFrame {
 static String describe(byte[] v){
  if(v==null||v.length<6)return "FRAME short";
  if((v[0]&255)!=0xa7)return "FRAME other";
  int n=v[3]&255;
  if(v.length!=n+6||(v[v.length-1]&255)!=0x7a)return "A7 invalid length/tail";
  int xor=0,sum=0;for(int i=1;i<v.length-2;i++){xor^=v[i]&255;sum=(sum+(v[i]&255))&255;}
  return String.format(java.util.Locale.ROOT,"A7 CID=%04X payload=%d xor=%s sum8=%s",((v[1]&255)<<8)|(v[2]&255),n,xor==(v[v.length-2]&255)?"match":"mismatch",sum==(v[v.length-2]&255)?"match":"mismatch");
 }
}
