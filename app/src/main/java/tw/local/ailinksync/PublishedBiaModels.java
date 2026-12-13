package tw.local.ailinksync;

/** Published research equations, not proprietary manufacturer implementations.
 * No ADC input: resistance must be independently measured at the specified frequency/path.
 * Research only; never used automatically by Health Connect.
 */
final class PublishedBiaModels {
    enum Sex { FEMALE, MALE }
    enum Geometry { SUPINE_HAND_TO_FOOT, STANDING_EIGHT_ELECTRODE, UNKNOWN }
    record Input(double heightCm,double weightKg,int age,Sex sex,Geometry geometry,
                 double resistance50Ohm,double impedance50Ohm) {}
    record Composition(double fatFreeKg,double fatKg,double fatPercent) {}
    private static void positive(double x,String name){
        if(!Double.isFinite(x)||x<=0)throw new IllegalArgumentException(name);
    }
    private static void validate(Input p,int minAge,int maxAge,Geometry geometry){
        if(p==null||p.sex()==null||p.geometry()!=geometry||p.age()<minAge||p.age()>maxAge)
            throw new IllegalArgumentException("profile or measurement geometry outside research scope");
        positive(p.heightCm(),"height");positive(p.weightKg(),"weight");
    }
    /** Sun et al. 2003, rounded published FFM equations. 4-compartment reference. */
    static Composition sun2003(Input p){
        validate(p,18,94,Geometry.SUPINE_HAND_TO_FOOT);
        double r=p.resistance50Ohm();positive(r,"50 kHz resistance");
        double index=p.heightCm()*p.heightCm()/r,w=p.weightKg();
        double ffm=p.sex()==Sex.MALE?-10.68+0.65*index+0.26*w+0.02*r:
                                      -9.53+0.69*index+0.17*w+0.02*r;
        if(!Double.isFinite(ffm)||ffm<=0||ffm>=w)throw new IllegalArgumentException("nonphysical FFM");
        return new Composition(ffm,w-ffm,100*(w-ffm)/w);
    }
    /** Janssen et al. 2000, MRI total skeletal muscle (not total lean or muscle mass). */
    static double janssen2000(Input p){
        validate(p,18,86,Geometry.SUPINE_HAND_TO_FOOT);
        double r=p.resistance50Ohm();positive(r,"50 kHz resistance");
        double mass=0.401*p.heightCm()*p.heightCm()/r+(p.sex()==Sex.MALE?3.825:0)-0.071*p.age()+5.102;
        if(!Double.isFinite(mass)||mass<=0||mass>=p.weightKg())throw new IllegalArgumentException("nonphysical SMM");
        return mass;
    }
    /** Yoshida et al. 2014, DXA appendicular lean mass in Japanese adults 65+.
     * Requires compatible standing eight-electrode whole-body impedance index.
     * Conservative local upper age boundary, not a claim about exact study enrollment.
     */
    static double yoshida2014(Input p){
        validate(p,65,90,Geometry.STANDING_EIGHT_ELECTRODE);
        double z=p.impedance50Ohm();positive(z,"50 kHz impedance magnitude");
        double index=p.heightCm()*p.heightCm()/z;
        double mass=p.sex()==Sex.MALE?0.197*index+0.179*p.weightKg()-0.019:
                                       0.221*index+0.117*p.weightKg()+0.881;
        if(!Double.isFinite(mass)||mass<=0||mass>=p.weightKg())throw new IllegalArgumentException("nonphysical ALM");
        return mass;
    }
}
