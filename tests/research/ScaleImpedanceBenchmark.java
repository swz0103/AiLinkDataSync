package tw.local.ailinksync;

import java.io.*;
import java.util.*;

/** Local-only paired impedance validation, not a calibration fit.
 * Reference values must come from the same measurement and verified physical
 * path, quantity and frequency. No automatic health-record writes.
 */
public final class ScaleImpedanceBenchmark {
    private static final String[] PATHS={"body","leftArm","leftLeg","rightArm","rightLeg"};
    static final String HEADER="session,subject,cid,vid,pid,firmware,algorithm,paired,quantity,frequencyHz,pathVerified,adcBody,adcLeftArm,adcLeftLeg,adcRightArm,adcRightLeg,refBody,refLeftArm,refLeftLeg,refRightArm,refRightLeg";
    static final class Stats {
        int n,within; double sum,abs,squared,max;
        void add(double delta){
            n++;sum+=delta;abs+=Math.abs(delta);squared+=delta*delta;
            max=Math.max(max,Math.abs(delta));if(Math.abs(delta)<=2)within++;
        }
        String report(String path){
            return String.format(Locale.ROOT,"%s,%d,%.6f,%.6f,%.6f,%.6f,%d",path,n,sum/n,abs/n,Math.sqrt(squared/n),max,within);
        }
    }
    static int run(BufferedReader in,PrintWriter out)throws IOException{
        if(!HEADER.equals(in.readLine()))throw new IllegalArgumentException("unexpected input schema");
        Stats[] stats=new Stats[5];for(int i=0;i<5;i++)stats[i]=new Stats();
        Set<String> sessions=new HashSet<>(),subjects=new HashSet<>();
        String identity=null,quantity=null,frequency=null,row;
        int rejected=0,accepted=0;
        while((row=in.readLine())!=null){
            String[] f=row.split(",",-1);
            if(f.length!=21)throw new IllegalArgumentException("expected 21 fields");
            if(f[0].isBlank()||f[1].isBlank())throw new IllegalArgumentException("missing local pseudonyms");
            if(!sessions.add(f[0]))throw new IllegalArgumentException("duplicate session");
            if(!"0013".equalsIgnoreCase(f[2])||!f[3].matches("(?i)[0-9a-f]{4}")||!f[4].matches("(?i)[0-9a-f]{4}")||
               f[3].equals("0000")||f[4].equals("0000")||f[5].isBlank()||!"1".equals(f[6])||
               !"true".equals(f[7])||!(f[8].equals("R")||f[8].equals("Z_MAG"))||!"50000".equals(f[9])||!"true".equals(f[10])){
                rejected++;continue;
            }
            String key=String.join("/",Arrays.copyOfRange(f,2,7)).toUpperCase(Locale.ROOT);
            if(identity!=null&&(!identity.equals(key)||!quantity.equals(f[8])||!frequency.equals(f[9])))
                throw new IllegalArgumentException("mixed device or reference condition");
            long[] adc=new long[5];double[] ref=new double[5];
            for(int i=0;i<5;i++){
                adc[i]=Long.parseLong(f[11+i]);ref[i]=Double.parseDouble(f[16+i]);
                if(adc[i]<0||adc[i]>0xffffffL||!Double.isFinite(ref[i])||ref[i]<=0)
                    throw new IllegalArgumentException("invalid raw/reference data");
            }
            int[] z=HoltekMeasurementCandidate.decodePaths(adc);
            if(HoltekMeasurementCandidate.impedanceErrors(z)!=0){rejected++;continue;}
            identity=key;quantity=f[8];frequency=f[9];subjects.add(f[1]);accepted++;
            for(int i=0;i<5;i++)stats[i].add(z[i]-ref[i]);
        }
        out.println("Accepted="+accepted+" rejected="+rejected+" distinctSubjects="+subjects.size());
        if(accepted>0){
            out.println("Reference quantity="+quantity+" frequencyHz="+frequency);
            out.println("path,n,bias_ohm,mae_ohm,rmse_ohm,max_abs_ohm,within_2ohm");
            for(int i=0;i<5;i++)out.println(stats[i].report(PATHS[i]));
        }
        // Planning threshold only: no physiological or calibration acceptance claim.
        out.println("Research only: no fitted coefficients; 2 ohm is a diagnostic band, not a validated tolerance.");
        out.println("No proof of physical calibration or composition accuracy; reference metadata is user asserted.");
        out.flush();
        boolean coverage=accepted>=20&&subjects.size()>=5&&rejected==0;
        boolean withinBand=coverage&&Arrays.stream(stats).allMatch(x->x.within==x.n);
        out.println("Coverage="+(coverage?"PASS":"FAIL")+" diagnosticBand="+(withinBand?"PASS":"FAIL"));
        return withinBand?0:1;
    }
    public static void main(String[] args)throws IOException{
        if(args.length!=0)throw new IllegalArgumentException("supply local CSV on stdin");
        System.exit(run(new BufferedReader(new InputStreamReader(System.in)),new PrintWriter(System.out,true)));
    }
}
