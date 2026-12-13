package tw.local.ailinksync;

import java.util.regex.*;
import java.util.Arrays;
import java.time.Instant;

/** Read the original saved raw measurement without substituting candidate impedance. */
final class ResearchCapture {
    final String original,id,source,cid,vid,pid;
    final Instant time;
    final double kg;
    final int algorithm;
    final long[] adc;
    private static String field(String s,String key,String fallback){
        Matcher m=Pattern.compile("(?:^| )"+Pattern.quote(key)+"=([^ ]+)").matcher(s);
        return m.find()?m.group(1):fallback;
    }
    ResearchCapture(String line){
        if(line==null||line.indexOf('\n')>=0||line.indexOf('\r')>=0||!line.contains(" singleFrequencyReady=true "))
            throw new IllegalArgumentException("incomplete record");
        original=line;
        time=Instant.parse(line.substring(0,line.indexOf(' ')));
        id=field(line,"recordId","");
        java.util.UUID.fromString(id);
        source=field(line,"source","unknown");
        kg=Double.parseDouble(field(line,"kg","NaN"));
        algorithm=Integer.parseInt(field(line,"algorithm","0"));
        if(!Double.isFinite(kg)||kg<=0||kg>500||algorithm!=1)throw new IllegalArgumentException("invalid measurement");
        cid=field(line,"identityCID","unknown");vid=field(line,"identityVID","unknown");pid=field(line,"identityPID","unknown");
        Matcher m=Pattern.compile(" algorithmInput=\\[([^\\]]+)\\]").matcher(line);
        if(!m.find())throw new IllegalArgumentException("missing ADC");
        String[] parts=m.group(1).split(",",-1);
        if(parts.length!=5)throw new IllegalArgumentException("five paths required");
        adc=new long[5];
        for(int i=0;i<5;i++){
            adc[i]=Long.parseLong(parts[i].trim());
            if(adc[i]<0||adc[i]>0xffffffffL)throw new IllegalArgumentException("invalid ADC");
        }
    }
    String label(){return time.atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("MM/dd HH:mm:ss"))+"  "+kg+" kg  "+source;}
}
