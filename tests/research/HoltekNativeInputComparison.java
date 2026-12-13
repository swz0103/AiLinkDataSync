package tw.local.ailinksync;
import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
public final class HoltekNativeInputComparison {
    public static void main(String[] args) throws Exception {
        int n=0,failed=0;
        try(BufferedReader reader=Files.newBufferedReader(Path.of(args[0]))) {
            String row;
            while((row=reader.readLine())!=null) {
                String[] f=row.split(",",-1);
                if(f.length!=17)throw new AssertionError("invalid native row");
                double h=Double.parseDouble(f[0]),w=Double.parseDouble(f[1]);
                int age=Integer.parseInt(f[2]),sex=Integer.parseInt(f[3]),mode=Integer.parseInt(f[4]);
                long[] inputs=new long[5];
                int[] expected=new int[5],raw=new int[5];
                for(int i=0;i<5;i++) {
                    inputs[i]=Long.parseLong(f[5+i]);raw[i]=(int)inputs[i];
                    expected[i]=Integer.parseInt(f[12+i]);
                }
                int profile=HoltekBodyFatCandidate.profileErrors(h,w,age,sex);
                int[] actual=mode==1?HoltekMeasurementCandidate.decodePaths(inputs):raw;
                int combined=profile|HoltekMeasurementCandidate.impedanceErrors(actual);
                if(profile!=Integer.parseInt(f[10])||combined!=Integer.parseInt(f[11])||!Arrays.equals(actual,expected)){
                    if(failed<10)System.out.println("Mismatch "+row+" Java profile="+profile+" combined="+combined+" paths="+Arrays.toString(actual));
                    failed++;
                }
                n++;
            }
        }
        System.out.println("Native/Java JNI input cases="+n+" mismatches="+failed);
        if(n!=1500||failed!=0)throw new AssertionError("native JNI input comparison failed");
    }
}
