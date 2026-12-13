package tw.local.ailinksync;
/** Research-only decoder; range checks do not establish device compatibility. */
final class HoltekCandidate {
 static int decode(long x) {
  if(x<0 || x>0xffffffL || x==0xffffffL) return 65535;
  return (int)(((x & 0xf00) | ((x >>> 16) & 255)) - (((x & 255) << 2) + ((x >>> 12) & 15))) / 2;
 }
 static boolean valid(int z){return z>=75 && z<=1500;}
 static String diagnostic(long[] adc){
  if(adc.length!=5)throw new IllegalArgumentException("five paths required");
  int[] z=new int[5]; boolean range=true;
  for(int i=0;i<5;i++){z[i]=decode(adc[i]);range &= valid(z[i]);}
  return " holtekCandidateUnverified="+java.util.Arrays.toString(z)+" holtekRangeOnly="+range;
 }
}
