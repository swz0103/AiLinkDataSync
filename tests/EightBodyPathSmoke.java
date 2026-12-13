package tw.local.ailinksync;
import java.util.Arrays;
public class EightBodyPathSmoke {
    private static EightSession session(Integer left,Integer right,Integer hand) {
        EightSession s=new EightSession();
        s.accept(A7Codec.hex("01020002BC1000"));
        s.accept(A7Codec.hex("020100"));
        Integer[] values={hand,300,400,500,left,right};
        for(int i=0;i<values.length;i++) if(values[i]!=null) {
            int v=values[i];
            s.accept(new byte[]{2,3,(byte)(i+2),(byte)(v>>>24),(byte)(v>>>16),(byte)(v>>>8),(byte)v,1,0});
        }
        s.accept(A7Codec.hex("0204"));
        return s;
    }
    private static void ready(Integer l,Integer r,long body) {
        EightSession s=session(l,r,200);
        if(!s.readyForSingleFrequency()||!Arrays.equals(s.singleFrequencyAdc(),new long[]{body,200,400,300,500}))throw new AssertionError("body path");
        s.accept(A7Codec.hex("0F00"));
        if(s.takeCompleted()==null||s.takeCompleted()!=null)throw new AssertionError("completion");
    }
    private static void incomplete(Integer l,Integer r,Integer hand){
        EightSession s=session(l,r,hand);
        if(s.readyForSingleFrequency())throw new AssertionError("missing path accepted");
        try{s.singleFrequencyAdc();throw new AssertionError("incomplete input");}catch(IllegalStateException expected){}
        s.accept(A7Codec.hex("0F00"));
        if(s.takeCompleted()!=null)throw new AssertionError("incomplete completion");
    }
    public static void main(String[] args) {
        ready(600,700,600);
        ready(-1,700,700);
        ready(null,700,700);
        ready(600,-1,600);
        incomplete(-1,-1,200);
        incomplete(-1,null,200);
        incomplete(null,null,200);
        incomplete(600,700,-1);
        incomplete(600,700,null);
        System.out.println("9 body path protocol cases passed");
    }
}
