package tw.local.ailinksync;
public class HoltekMeasurementSmoke {
 public static void main(String[] args){
  long[] adc={0x000400,0x000300,0x000200,0x000300,0x000200};
  double actual=HoltekMeasurementCandidate.bodyFat(170,70,30,1,adc);
  double expected=HoltekBodyFatCandidate.percentage(170,70,512,30,1);
  if(!Double.isFinite(actual)||Math.abs(actual-expected)>1e-10)throw new AssertionError("body path mapping");
  for(int i=0;i<5;i++){
   long[] invalid=adc.clone();invalid[i]=0xffffff;
   try{HoltekMeasurementCandidate.bodyFat(170,70,30,1,invalid);throw new AssertionError("invalid path "+i);}catch(IllegalArgumentException expectedError){}
  }
  try{HoltekMeasurementCandidate.bodyFat(170,70,30,1,new long[4]);throw new AssertionError("incomplete");}catch(IllegalArgumentException expectedError){}
 }
}
