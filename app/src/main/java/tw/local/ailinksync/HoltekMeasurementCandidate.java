package tw.local.ailinksync;

/** Research-only end-to-end candidate. Input order is the SDK single-frequency order. */
final class HoltekMeasurementCandidate {
    static double bodyFat(double heightCm,double weightKg,int age,int nativeSex,long[] adc) {
        if(adc==null||adc.length!=5)throw new IllegalArgumentException("five paths required");
        int[] z=new int[5];
        for(int i=0;i<5;i++){
            z[i]=HoltekCandidate.decode(adc[i]);
            if(!HoltekCandidate.valid(z[i]))throw new IllegalArgumentException("invalid path "+i);
        }
        return HoltekBodyFatCandidate.percentage(heightCm,weightKg,z[0],age,nativeSex);
    }
}
