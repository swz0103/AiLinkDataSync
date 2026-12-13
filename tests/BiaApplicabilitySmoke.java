package tw.local.ailinksync;
public class BiaApplicabilitySmoke {
    public static void main(String[] args){
        var raw=BiaApplicability.currentScaleRaw();
        for(var model:BiaApplicability.Model.values()){
            var issues=BiaApplicability.issues(model,raw,40);
            if(!issues.contains(BiaApplicability.Issue.DEVICE_DECODER_UNVERIFIED)
                ||!issues.contains(BiaApplicability.Issue.DEVICE_TRANSFER_UNVALIDATED)
                ||!issues.contains(BiaApplicability.Issue.FREQUENCY_UNVERIFIED))
                throw new AssertionError("raw scale accepted: "+model);
        }
        var standing=new BiaApplicability.Evidence(BiaApplicability.Geometry.STANDING_EIGHT_ELECTRODE,
            BiaApplicability.Quantity.IMPEDANCE_MAGNITUDE,BiaApplicability.Path.RIGHT_HAND_TO_FOOT,true,true,false,false,false);
        var sun=BiaApplicability.issues(BiaApplicability.Model.SUN_2003,standing,40);
        if(!sun.contains(BiaApplicability.Issue.GEOMETRY_INCOMPATIBLE)||!sun.contains(BiaApplicability.Issue.QUANTITY_INCOMPATIBLE))
            throw new AssertionError("standing magnitude treated as supine resistance");
        if(!BiaApplicability.issues(BiaApplicability.Model.YOSHIDA_2014,standing,40).contains(BiaApplicability.Issue.AGE_OUTSIDE_MODEL))
            throw new AssertionError("older cohort misapplied");
        if(!BiaApplicability.issues(BiaApplicability.Model.YAMADA_2017,standing,40).contains(BiaApplicability.Issue.MISSING_FREQUENCIES))
            throw new AssertionError("invented multifrequency data");
        var supine=new BiaApplicability.Evidence(BiaApplicability.Geometry.SUPINE_HAND_TO_FOOT,
            BiaApplicability.Quantity.RESISTANCE,BiaApplicability.Path.RIGHT_HAND_TO_FOOT,true,true,false,false,true);
        if(!BiaApplicability.issues(BiaApplicability.Model.SUN_2003,supine,40).isEmpty())throw new AssertionError("verified reference geometry rejected");
        if(BiaApplicability.issues(BiaApplicability.Model.SUN_2003,supine,95).isEmpty())throw new AssertionError("age limit");
        System.out.println("BIA applicability checks passed");
    }
}
