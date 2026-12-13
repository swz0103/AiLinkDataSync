package tw.local.ailinksync;

/** Research only. SDK order: body, left arm, left leg, right arm, right leg.
 * Native JNI uses body, left leg, right leg, left arm, right arm instead. */
final class HoltekMeasurementCandidate {
    static int[] decodePaths(long[] adc) {
        if(adc==null||adc.length!=5)throw new IllegalArgumentException("five paths required");
        int[] z=new int[5];
        for(int i=0;i<5;i++)z[i]=HoltekCandidate.decode(adc[i]);
        return z;
    }
    static int impedanceErrors(int[] z) {
        if(z==null||z.length!=5)throw new IllegalArgumentException("five paths required");
        int[] bits={0x10,0x80,0x20,0x100,0x40};
        int flags=0;
        for(int i=0;i<5;i++)if(!HoltekCandidate.valid(z[i]))flags|=bits[i];
        return flags;
    }
    static double bodyFat(double heightCm,double weightKg,int age,int nativeSex,long[] adc) {
        int[] z=decodePaths(adc);
        int flags=HoltekBodyFatCandidate.profileErrors(heightCm,weightKg,age,nativeSex)|impedanceErrors(z);
        if(flags!=0)throw new IllegalArgumentException("invalid research measurement flags="+flags);
        return HoltekBodyFatCandidate.percentage(heightCm,weightKg,z[0],age,nativeSex);
    }
}
