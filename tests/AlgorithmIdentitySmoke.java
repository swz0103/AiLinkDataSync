package tw.local.ailinksync;
public class AlgorithmIdentitySmoke {
    public static void main(String[] args){
        if(!A7Codec.hex(AlgorithmIdentity.request()).equals("A6011E1F6A"))throw new AssertionError("manual query");
        byte[] response=A6Frame.wrap(A7Codec.hex("1E0700131234ABCD"));
        AlgorithmIdentity i=AlgorithmIdentity.parse(response);
        if(!i.eightElectrode()||i.cid!=19||i.vid!=0x1234||i.pid!=0xabcd||
            !i.describe().equals("identityCID=0013 identityVID=1234 identityPID=ABCD"))throw new AssertionError("identity fields");
        i=AlgorithmIdentity.parse(A6Frame.wrap(A7Codec.hex("1E0100131234ABCD")));
        if(!i.describe().equals("identityCID=0013 identityVID=unknown identityPID=unknown"))throw new AssertionError("unset flags");
        i=AlgorithmIdentity.parse(A6Frame.wrap(A7Codec.hex("1E07001300000000")));
        if(!i.describe().contains("identityVID=unknown identityPID=unknown"))throw new AssertionError("zero ids");
        if(AlgorithmIdentity.parse(A6Frame.wrap(A7Codec.hex("1E07000E1234ABCD"))).eightElectrode())throw new AssertionError("wrong CID");
        if(!AlgorithmIdentity.annotation(null).equals("identityCID=unknown identityVID=unknown identityPID=unknown"))throw new AssertionError("missing");
        response[4]^=1;
        for(byte[] invalid:new byte[][]{response,A6Frame.wrap(A7Codec.hex("1E070013")),A6Frame.wrap(A7Codec.hex("1D0700131234ABCD"))}){
            try{AlgorithmIdentity.parse(invalid);throw new AssertionError("accepted invalid");}catch(IllegalArgumentException expected){}
        }
        System.out.println("Vendor identity read-only protocol checks passed");
    }
}
