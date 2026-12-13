package tw.local.ailinksync;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
final class HandshakeTea {
 private HandshakeTea(){}
 static byte[] encrypt(byte[] input,byte[] key){
  if(input.length!=16||key.length!=16)throw new IllegalArgumentException("16 bytes required");
  ByteBuffer k=ByteBuffer.wrap(key).order(ByteOrder.LITTLE_ENDIAN);
  int a=k.getInt(),b=k.getInt(),c=k.getInt(),d=k.getInt();
  ByteBuffer out=ByteBuffer.wrap(input.clone()).order(ByteOrder.LITTLE_ENDIAN);
  for(int offset=0;offset<16;offset+=8){
   int x=out.getInt(offset),y=out.getInt(offset+4),sum=0;
   for(int i=0;i<32;i++){sum+=0x9e3779b9;x+=((y<<4)+a)^(y+sum)^((y>>>5)+b);y+=((x<<4)+c)^(x+sum)^((x>>>5)+d);}
   out.putInt(offset,x);out.putInt(offset+4,y);
  }
  return out.array();
 }
 static byte[] protocol(byte[] input){return encrypt(input,A7Codec.hex("694C694108806B6EDA22C3611572401E"));}
}
