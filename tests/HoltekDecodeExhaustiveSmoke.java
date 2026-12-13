package tw.local.ailinksync;
public class HoltekDecodeExhaustiveSmoke {
 public static void main(String[] args) {
  // Independent byte/nibble decomposition of the candidate packed format.
  for(int x=0;x<0xffffff;x++){
   int low=x%256, mid=(x/256)%256, high=x/65536;
   int expected=(256*(mid%16)+high-4*low-mid/16)/2;
   int actual=HoltekCandidate.decode(x);
   if(actual!=expected)throw new AssertionError("packed input "+x);
   if(HoltekCandidate.valid(actual)!=(expected>=75&&expected<=1500))throw new AssertionError("range");
  }
  for(long x:new long[]{-1,0xffffffL,0x1000000L,Long.MAX_VALUE,Long.MIN_VALUE})
   if(HoltekCandidate.valid(HoltekCandidate.decode(x)))throw new AssertionError("invalid input");
  System.out.println("Exhaustive synthetic packed ADC candidate checks passed");
 }
}
