package tw.local.ailinksync;
import java.io.*;
import java.util.*;
public final class AiLinkReportComparisonSmoke {
    public static void main(String[] args){
        if(!AiLinkReportComparison.displayMatches(12.349,12.3,1))throw new AssertionError("round down");
        if(!AiLinkReportComparison.displayMatches(12.35,12.4,1))throw new AssertionError("half up");
        if(AiLinkReportComparison.displayMatches(12.35,12.3,1))throw new AssertionError("mismatch");
        if(AiLinkReportComparison.displayMatches(Double.NaN,12.3,1))throw new AssertionError("nonfinite");
        Properties p=new Properties();
        p.setProperty("heightCm","180");p.setProperty("weightKg","72");p.setProperty("age","40");p.setProperty("nativeSex","0");
        for(String path:new String[]{"body","leftArm","leftLeg","rightArm","rightLeg"})p.setProperty("reportZ."+path,"512");
        // Arbitrary synthetic report values exercise the comparator, not vendor equivalence.
        p.setProperty("report.bmi","1");
        p.setProperty("adc","1024,1024,1024,1024,1024");
        StringWriter buffer=new StringWriter();
        if(AiLinkReportComparison.run(p,new PrintWriter(buffer))!=1)throw new AssertionError("must fail mismatching report");
        if(!buffer.toString().contains("UNCONFIRMED")||!buffer.toString().contains("Composition compared=1 different=1"))
            throw new AssertionError("missing report result or pairing caveat");
        p.setProperty("reportZ.body","NaN");
        try{AiLinkReportComparison.run(p,new PrintWriter(new StringWriter()));throw new AssertionError("nonfinite accepted");}
        catch(IllegalArgumentException expected){}
        System.out.println("Local report comparator checks passed");
    }
}
