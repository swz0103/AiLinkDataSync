package tw.local.ailinksync;
import java.nio.file.*;
import java.io.*;
public final class HoltekNativeImpedanceComparison {
    public static void main(String[] args) throws Exception {
        int n=0, failed=0;
        try(BufferedReader reader=Files.newBufferedReader(Path.of(args[0]))) {
            String row;
            while((row=reader.readLine())!=null) {
                String[] f=row.split(",",-1);
                if(f.length!=6)throw new AssertionError("invalid native row");
                int x=Integer.parseInt(f[0]),mode=Integer.parseInt(f[1]),expected=Integer.parseInt(f[2]);
                int initial=Integer.parseInt(f[3]),flag=Integer.parseInt(f[4]),errors=Integer.parseInt(f[5]);
                int actual=mode==1?HoltekCandidate.decode(x):x;
                int actualErrors=HoltekCandidate.valid(actual)?initial:initial|flag;
                if(actual!=expected||actualErrors!=errors) {
                    if(failed<10)System.out.println("Mismatch "+row+" Java="+actual+" flags="+actualErrors);
                    failed++;
                }
                n++;
            }
        }
        System.out.println("Native/Java impedance cases="+n+" mismatches="+failed);
        if(n!=65550||failed!=0)throw new AssertionError("native impedance comparison failed");
    }
}
