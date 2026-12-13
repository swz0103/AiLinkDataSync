package tw.local.ailinksync;

import java.util.EnumSet;

/** Fail-closed research applicability gate. Packet format is not calibration evidence. */
final class BiaApplicability {
    enum Model { HOLTEK_LOCAL, SUN_2003, JANSSEN_2000, YOSHIDA_2014, YAMADA_2017 }
    enum Geometry { STANDING_EIGHT_ELECTRODE, SUPINE_HAND_TO_FOOT, UNKNOWN }
    enum Quantity { ENCODED_ADC, RESISTANCE, IMPEDANCE_MAGNITUDE, UNKNOWN }
    enum Path { RIGHT_HAND_TO_FOOT, LEFT_HAND_TO_FOOT, UNKNOWN }
    enum Issue { DEVICE_DECODER_UNVERIFIED, FREQUENCY_UNVERIFIED, QUANTITY_INCOMPATIBLE,
                 GEOMETRY_INCOMPATIBLE, PATH_UNVERIFIED, AGE_OUTSIDE_MODEL, MISSING_FREQUENCIES,
                 DEVICE_TRANSFER_UNVALIDATED }
    /** Each frequency refers to an actual independently verified measurement, not an inferred value. */
    record Evidence(Geometry geometry,Quantity quantity,Path path,boolean decoderVerified,
                    boolean has50kHz,boolean has5kHz,boolean has250kHz,
                    boolean modelTransferValidated) {}
    static Evidence currentScaleRaw(){
        return new Evidence(Geometry.STANDING_EIGHT_ELECTRODE,Quantity.ENCODED_ADC,Path.UNKNOWN,
                            false,false,false,false,false);
    }
    static EnumSet<Issue> issues(Model model,Evidence e,int age){
        if(model==null||e==null)throw new IllegalArgumentException("missing evidence");
        EnumSet<Issue> out=EnumSet.noneOf(Issue.class);
        if(!e.decoderVerified())out.add(Issue.DEVICE_DECODER_UNVERIFIED);
        if(!e.has50kHz())out.add(Issue.FREQUENCY_UNVERIFIED);
        if(!e.modelTransferValidated())out.add(Issue.DEVICE_TRANSFER_UNVALIDATED);
        switch(model){
            case HOLTEK_LOCAL -> {
                if(e.quantity()!=Quantity.IMPEDANCE_MAGNITUDE)out.add(Issue.QUANTITY_INCOMPATIBLE);
                if(e.geometry()!=Geometry.STANDING_EIGHT_ELECTRODE)out.add(Issue.GEOMETRY_INCOMPATIBLE);
                if(age<6||age>99)out.add(Issue.AGE_OUTSIDE_MODEL);
            }
            case SUN_2003,JANSSEN_2000 -> {
                if(e.quantity()!=Quantity.RESISTANCE)out.add(Issue.QUANTITY_INCOMPATIBLE);
                if(e.geometry()!=Geometry.SUPINE_HAND_TO_FOOT)out.add(Issue.GEOMETRY_INCOMPATIBLE);
                if(e.path()!=Path.RIGHT_HAND_TO_FOOT)out.add(Issue.PATH_UNVERIFIED);
                if(age<18||age>(model==Model.SUN_2003?94:86))out.add(Issue.AGE_OUTSIDE_MODEL);
            }
            case YOSHIDA_2014,YAMADA_2017 -> {
                if(e.quantity()!=Quantity.IMPEDANCE_MAGNITUDE)out.add(Issue.QUANTITY_INCOMPATIBLE);
                if(e.geometry()!=Geometry.STANDING_EIGHT_ELECTRODE)out.add(Issue.GEOMETRY_INCOMPATIBLE);
                if(e.path()!=Path.RIGHT_HAND_TO_FOOT)out.add(Issue.PATH_UNVERIFIED);
                if(age<(model==Model.YOSHIDA_2014?65:18)||age>(model==Model.YOSHIDA_2014?90:86))
                    out.add(Issue.AGE_OUTSIDE_MODEL);
                if(model==Model.YAMADA_2017&&(!e.has5kHz()||!e.has250kHz()))out.add(Issue.MISSING_FREQUENCIES);
            }
        }
        return out;
    }
    static String currentScaleAnnotation(){
        return "biaInput=ENCODED_ADC geometry=STANDING_EIGHT_ELECTRODE frequency=UNVERIFIED "+
               "physicalQuantity=UNVERIFIED decoder=UNVERIFIED modelTransfer=UNVALIDATED";
    }
}
