package tw.local.ailinksync;
import java.nio.file.*;
public final class HoltekNativeComparison {
    public static void main(String[] args) throws Exception {
        int n=0, failed=0;
        double max=0;
        for(String row:Files.readAllLines(Path.of(args[0]))) {
            String[] f=row.split(",",-1);
            if(f.length!=6)throw new AssertionError("invalid native row");
            double expected=Double.parseDouble(f[5]);
            double actual=HoltekBodyFatCandidate.percentage(
                Double.parseDouble(f[0]),Double.parseDouble(f[1]),Double.parseDouble(f[2]),
                Integer.parseInt(f[3]),Integer.parseInt(f[4]));
            double delta=Math.abs(expected-actual);
            max=Math.max(max,delta);
            if(!Double.isFinite(delta)||delta>1e-10) {
                if(failed<10)System.out.println("Mismatch "+row+" Java="+actual);
                failed++;
            }
            n++;
        }
        System.out.println("Native/Java cases="+n+" mismatches="+failed+" max delta="+max);
        if(n!=1600||failed!=0)throw new AssertionError("native comparison failed");
    }
}
