package tw.local.ailinksync;
final class EightPacket {
 static final String[] PART={"雙腳","雙手","左手","右手","左腳","右腳","左全身","右全身","右手左腳","左手右腳","軀幹"};
 static String describe(byte[] b){
 if(b.length==0)return "empty";
 int cmd=b[0]&255, status=b.length>1?b[1]&255:-1;
 if(cmd==2){
 if(status==1)return "impedance measuring";
 if(status==2)return "impedance failed";
 if(status==4)return "impedance finished";
 if(status==3||status==5){
 if(b.length<9)return "invalid impedance length";
 int part=b[2]&255;if(part>=PART.length)return "invalid impedance part";
 int adc=((b[3]&255)<<24)|((b[4]&255)<<16)|((b[5]&255)<<8)|(b[6]&255);
 return "impedance "+PART[part]+" adc="+adc+" algorithm="+(b[7]&255)+" status="+status;
 }}
 if(cmd==15)return "measurement end";
 return "cmd="+cmd+" status="+status+" raw="+A7Codec.hex(b);
 }
}
