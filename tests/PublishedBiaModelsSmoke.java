package tw.local.ailinksync;
public class PublishedBiaModelsSmoke {
    static void near(double a,double b){if(Math.abs(a-b)>1e-9||!Double.isFinite(a))throw new AssertionError(a+" != "+b);}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("invalid input accepted");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        var m=new PublishedBiaModels.Input(170,70,40,PublishedBiaModels.Sex.MALE,PublishedBiaModels.Geometry.SUPINE_HAND_TO_FOOT,500,Double.NaN);
        var f=new PublishedBiaModels.Input(160,60,40,PublishedBiaModels.Sex.FEMALE,PublishedBiaModels.Geometry.SUPINE_HAND_TO_FOOT,500,Double.NaN);
        near(PublishedBiaModels.sun2003(m).fatFreeKg(),55.09);
        near(PublishedBiaModels.sun2003(f).fatFreeKg(),45.998000000000005);
        near(PublishedBiaModels.janssen2000(m),29.264799999999997);
        var older=new PublishedBiaModels.Input(170,70,70,PublishedBiaModels.Sex.MALE,PublishedBiaModels.Geometry.STANDING_EIGHT_ELECTRODE,Double.NaN,500);
        near(PublishedBiaModels.yoshida2014(older),23.8976);
        rejects(()->PublishedBiaModels.yoshida2014(m));
        rejects(()->PublishedBiaModels.sun2003(older));
        rejects(()->PublishedBiaModels.sun2003(new PublishedBiaModels.Input(170,70,40,PublishedBiaModels.Sex.MALE,PublishedBiaModels.Geometry.UNKNOWN,500,500)));
        rejects(()->PublishedBiaModels.sun2003(new PublishedBiaModels.Input(170,70,40,PublishedBiaModels.Sex.MALE,PublishedBiaModels.Geometry.SUPINE_HAND_TO_FOOT,Double.NaN,500)));
        rejects(()->PublishedBiaModels.yoshida2014(new PublishedBiaModels.Input(170,70,40,PublishedBiaModels.Sex.MALE,PublishedBiaModels.Geometry.STANDING_EIGHT_ELECTRODE,500,500)));
        System.out.println("Published BIA arithmetic and applicability checks passed (not independent clinical validation)");
    }
}
