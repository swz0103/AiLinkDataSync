package tw.local.ailinksync;
import java.util.*;
final class EightSession {
 private String completed; String takeCompleted(){String v=completed;completed=null;return v;} private Double kg; private boolean measuring,finished,invalid; private Integer algorithm; private final TreeMap<Integer,Integer> adc=new TreeMap<>();
 void reset(){kg=null;measuring=false;finished=false;invalid=false;algorithm=null;adc.clear();}
 String accept(byte[] b){
 if(b.length<1)return null;
 int cmd=b[0]&255,s=b.length>1?b[1]&255:-1;
 if(cmd==1&&s==2&&b.length>=6){int d=(b[5]&255)>>4;if(d>3||(b[5]&15)!=0)return null;double v=(((b[2]&255)<<16)|((b[3]&255)<<8)|(b[4]&255))/Math.pow(10,d);if(v<=0||v>500)return null;if(kg!=null&&Double.compare(kg,v)!=0)reset();kg=v;}
 if(cmd==2&&s==1&&!measuring){adc.clear();algorithm=null;invalid=false;finished=false;measuring=true;}
 if(cmd==2&&(s==3||s==5)&&measuring&&b.length>=9){int part=b[2]&255,id=b[7]&255;if(part>10)return null;int value=((b[3]&255)<<24)|((b[4]&255)<<16)|((b[5]&255)<<8)|(b[6]&255);if(algorithm!=null&&algorithm!=id)invalid=true;algorithm=id;Integer old=adc.put(part,value);if(old!=null&&old!=value)invalid=true;}
 if(cmd==2&&s==2){invalid=true;measuring=false;}
 if(cmd==2&&s==4&&measuring){measuring=false;finished=true;return summary();}
 if(cmd==15){String result=summary();if(readyForSingleFrequency())completed=result;reset();return result;}
 return null;
 }
 // AiLink 2.11.02 AlgorithmsUnit treats -1 as an unmeasured body path.
 private boolean measured(int part){Integer v=adc.get(part);return v!=null&&v!=-1;}
 boolean readyForSingleFrequency(){return kg!=null&&finished&&!invalid&&Integer.valueOf(1).equals(algorithm)&&measured(2)&&measured(3)&&measured(4)&&measured(5)&&(measured(6)||measured(7));}
 long[] singleFrequencyAdc(){if(!readyForSingleFrequency())throw new IllegalStateException("incomplete measurement");return new long[]{measured(6)?adc.get(6):adc.get(7),adc.get(2),adc.get(4),adc.get(3),adc.get(5)};}
 String summary(){return "SESSION kg="+kg+" algorithm="+algorithm+" adc="+adc+" impedanceFinished="+finished+" conflict="+invalid+" all11="+(adc.size()==11)+" singleFrequencyReady="+readyForSingleFrequency()+(readyForSingleFrequency()?" algorithmInput="+Arrays.toString(singleFrequencyAdc())+HoltekCandidate.diagnostic(singleFrequencyAdc())+" "+BiaApplicability.currentScaleAnnotation():"");}
}
