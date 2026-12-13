package tw.local.ailinksync;

import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Local-only comparison of report data and research candidates.
 * Reads stdin, never writes files or makes network calls.
 */
public final class AiLinkReportComparison {
    private static final String[] PATHS={"body","leftArm","leftLeg","rightArm","rightLeg"};
    private static final String[] METRICS={"fatPercent","fatKg","leanKg","boneKg","muscleKg",
        "musclePercent","waterPercent","proteinPercent","bmi","bmr"};
    static boolean displayMatches(double value,double reference,int decimals) {
        if(!Double.isFinite(value)||!Double.isFinite(reference))return false;
        return BigDecimal.valueOf(value).setScale(decimals,RoundingMode.HALF_UP)
            .compareTo(BigDecimal.valueOf(reference))==0;
    }
    private static double number(Properties p,String key) {
        String s=p.getProperty(key);
        if(s==null)throw new IllegalArgumentException("missing "+key);
        double value=Double.parseDouble(s);
        if(!Double.isFinite(value))throw new IllegalArgumentException("nonfinite "+key);
        return value;
    }
    private static int integer(Properties p,String key) {
        double n=number(p,key);
        if(n!=(int)n)throw new IllegalArgumentException("not an integer: "+key);
        return (int)n;
    }
    private static int compare(PrintWriter out,String name,double candidate,double reference,int decimals) {
        boolean match=displayMatches(candidate,reference,decimals);
        out.printf(Locale.ROOT,"%s,%.10f,%.10f,%+.10f,%s%n",name,reference,candidate,candidate-reference,
                   match?"DISPLAY_MATCH":"DIFFERENT");
        return match?0:1;
    }
    static int run(Properties p,PrintWriter out) {
        double h=number(p,"heightCm"),w=number(p,"weightKg");
        int age=integer(p,"age"),sex=integer(p,"nativeSex");
        double[] reportZ=new double[5];
        for(int i=0;i<5;i++){
            reportZ[i]=number(p,"reportZ."+PATHS[i]);
            if(reportZ[i]<75||reportZ[i]>1500)throw new IllegalArgumentException("report impedance outside candidate range");
        }
        var result=HoltekCompositionCandidate.calculate(h,w,reportZ[0],age,sex);
        double[] values={result.fatPercent(),result.fatKg(),result.leanKg(),result.boneKg(),
            result.muscleKg(),result.musclePercent(),result.waterPercent(),result.proteinPercent(),result.bmi(),result.bmr()};
        int compared=0,different=0;
        out.println("Composition using REPORT impedance (isolates regression from ADC decoding)");
        out.println("metric,report,candidate,delta,status");
        for(int i=0;i<METRICS.length;i++){
            String key="report."+METRICS[i];
            if(p.containsKey(key)){
                different+=compare(out,METRICS[i],values[i],number(p,key),i==9?0:1);
                compared++;
            }
        }
        if(compared==0)throw new IllegalArgumentException("at least one report metric required");
        out.println("Composition compared="+compared+" different="+different);
        int adcDifferent=0;
        boolean unconfirmedAdc=false;
        if(p.containsKey("adc")){
            String[] parts=p.getProperty("adc").split(",",-1);
            if(parts.length!=5)throw new IllegalArgumentException("five ADC inputs required");
            long[] adc=new long[5];
            for(int i=0;i<5;i++)adc[i]=Long.parseLong(parts[i].trim());
            int[] z=HoltekMeasurementCandidate.decodePaths(adc);
            if(HoltekMeasurementCandidate.impedanceErrors(z)!=0)
                throw new IllegalArgumentException("invalid candidate ADC");
            String paired=p.getProperty("sameSessionConfirmed","false");
            if(!paired.equals("true")&&!paired.equals("false"))
                throw new IllegalArgumentException("sameSessionConfirmed must be true or false");
            unconfirmedAdc=!paired.equals("true");
            out.println("ADC comparison: same session "+(paired.equals("true")?"user-confirmed":"UNCONFIRMED; exploratory only"));
            out.println("metric,report,candidate,delta,status");
            for(int i=0;i<5;i++)adcDifferent+=compare(out,"Z."+PATHS[i],z[i],reportZ[i],1);
            out.println("Impedance compared=5 different="+adcDifferent);
        }
        out.println("Research only: even matching displayed values do not establish AiLink server equivalence.");
        out.flush();
        return different+adcDifferent==0&&!unconfirmedAdc?0:1;
    }
    public static void main(String[] args) throws IOException {
        if(args.length!=0)throw new IllegalArgumentException("supply properties through stdin");
        Properties p=new Properties();
        p.load(new InputStreamReader(System.in,StandardCharsets.UTF_8));
        System.exit(run(p,new PrintWriter(System.out,true)));
    }
}
