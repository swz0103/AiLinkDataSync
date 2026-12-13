package tw.local.ailinksync;

/** Research-only translation of the fingerprinted Holtek all-body JNI outputs.
 * Values are unrounded native-equivalent candidates, not AiLink cloud results.
 */
final class HoltekCompositionCandidate {
    record Result(double fatPercent,double fatKg,double leanKg,double boneKg,
                  double muscleKg,double musclePercent,double waterPercent,
                  double proteinPercent,double bmi,int bmr) {}
    static Result calculate(double h,double w,double z,int age,int sex) {
        double fat=HoltekBodyFatCandidate.percentage(h,w,z,age,sex);
        double fatKg=fat*w/100.0;
        double lean=w+w*fat/(-100.0);
        double base=9.058*h/100.0*h/100.0+12.226;
        base=0.32*w+base;
        base+=-0.0068*z;
        base+=-0.0542*age;
        double bone=base*0.05158-(sex==1?0.18016894:0.245691014);
        bone=clamp(bone+(bone>2.2?0.1:-0.1),0.5,8.0);
        double muscle=clamp(w+w*(fat*(-0.01))-bone,10.0,120.0);
        double musclePct=muscle/w*100.0;
        double water=(100.0-fat)*0.7;
        water=clamp(water*(water>50.0?0.98:1.02),35.0,75.0);
        double protein=clamp((100.0-fat)+water*(-1.08)-bone/w*100.0,2.0,30.0);
        double bmi=clamp(w/(h*(h/100.0)/100.0),10.0,90.0);
        double bmr=sex==1?14.916*w+877.8+h*(-0.726)+age*(-8.976)
                         :10.2036*w+864.6+h*(-0.39336)+age*(-6.204);
        return new Result(fat,fatKg,lean,bone,muscle,musclePct,water,protein,bmi,
                          (int)clamp(bmr,500.0,10000.0));
    }
    private static double clamp(double x,double low,double high) {
        return Math.min(high,Math.max(low,x));
    }
}
