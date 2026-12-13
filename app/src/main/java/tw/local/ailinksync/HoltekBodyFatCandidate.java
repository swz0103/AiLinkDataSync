package tw.local.ailinksync;

/** Research-only translation of Holtek getBodyfatPercentage1.
 * Not validated against AiLink; sexCode is the native code, not a UI mapping.
 */
final class HoltekBodyFatCandidate {
    static double percentage(double heightCm,double weightKg,double bodyOhms,int age,int sexCode) {
        if (!Double.isFinite(heightCm)||heightCm<=0||!Double.isFinite(weightKg)||weightKg<=0
            ||!Double.isFinite(bodyOhms)||bodyOhms<75||bodyOhms>1500||age<=0
            ||(sexCode!=0&&sexCode!=1)) throw new IllegalArgumentException("invalid research input");
        double lean=9.058*heightCm/100.0*heightCm/100.0+12.226;
        lean=0.32*weightKg+lean;
        lean+=-0.0068*bodyOhms;
        lean+=-0.0542*age;
        lean-=age<50?(sexCode==1?0.8:9.25):(sexCode==1?0.8:7.25);
        if(sexCode==1) {
            if(weightKg<61)lean*=0.98;
        } else {
            if(weightKg<50)lean*=1.02;
            if(weightKg>60)lean*=0.96;
            if(heightCm>160)lean*=1.03;
        }
        return Math.min(75,Math.max(5,(1-lean/weightKg)*100));
    }
}
