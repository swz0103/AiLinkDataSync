package tw.local.ailinksync;
public class ResearchCaptureSmoke {
 public static void main(String[] args)throws Exception{
  String line="2025-01-01T00:00:00Z SESSION kg=70.0 algorithm=1 adc={2=500} impedanceFinished=true conflict=false all11=false singleFrequencyReady=true algorithmInput=[1024, 768, 512, 768, 512] identityCID=0013 identityVID=unknown identityPID=unknown recordId=12345678-1234-1234-1234-123456789abc source=foreground";
  ResearchCapture r=new ResearchCapture(line);
  if(r.kg!=70||r.adc[4]!=512||!r.cid.equals("0013")||!r.vid.equals("unknown"))throw new AssertionError("parse");
  for(String invalid:new String[]{line.replace("singleFrequencyReady=true","singleFrequencyReady=false"),line.replace("1024, 768","-1, 768"),line.replace("algorithm=1","algorithm=2")}){
    try{new ResearchCapture(invalid);throw new AssertionError("accepted invalid");}catch(IllegalArgumentException expected){}
  }
  System.out.println("Research capture parser passed");
 }
}
