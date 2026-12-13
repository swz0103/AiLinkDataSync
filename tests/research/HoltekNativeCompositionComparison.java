package tw.local.ailinksync;
import java.io.*;
import java.nio.file.*;
public final class HoltekNativeCompositionComparison {
    public static void main(String[] args) throws Exception {
        int n=0,failed=0;
        double max=0;
        try(BufferedReader reader=Files.newBufferedReader(Path.of(args[0]))) {
            String header=reader.readLine();
            if(!"height,weight,body_ohm,age,sex,fat_percent,fat_kg,lean_kg,bone_kg,muscle_kg,muscle_percent,water_percent,protein_percent,bmi,bmr".equals(header))
                throw new AssertionError("unexpected schema");
            String row;
            while((row=reader.readLine())!=null) {
                String[] f=row.split(",",-1);
                if(f.length!=15)throw new AssertionError("invalid native row");
                var v=HoltekCompositionCandidate.calculate(Double.parseDouble(f[0]),Double.parseDouble(f[1]),Double.parseDouble(f[2]),Integer.parseInt(f[3]),Integer.parseInt(f[4]));
                double[] actual={v.fatPercent(),v.fatKg(),v.leanKg(),v.boneKg(),v.muscleKg(),
                                 v.musclePercent(),v.waterPercent(),v.proteinPercent(),v.bmi(),v.bmr()};
                for(int i=0;i<actual.length;i++) {
                    double expected=Double.parseDouble(f[i+5]);
                    double delta=Math.abs(actual[i]-expected);
                    max=Math.max(max,delta);
                    if(!Double.isFinite(delta)||delta>(i==9?0:1e-10)) {
                        if(failed<10)System.out.println("Mismatch metric="+i+" "+row+" Java="+actual[i]);
                        failed++;
                    }
                }
                n++;
            }
        }
        System.out.println("Native/Java all-body profiles="+n+" metric comparisons="+(n*10)+" mismatches="+failed+" max delta="+max);
        if(n!=3840||failed!=0)throw new AssertionError("all-body comparison failed");
    }
}
