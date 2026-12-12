package tw.local.ailinksync;
import java.util.*;import java.util.regex.*;
/** Calendar row only: exactly one matching timestamp, one kg value and one percentage. */
final class SummaryParser {
 static final Pattern UNIT=Pattern.compile("(?<![0-9.])([0-9]+(?:\\.[0-9]+)?)\\s*(kg|%)",Pattern.CASE_INSENSITIVE);
 static Map<String,String> parse(List<String> lines,java.time.YearMonth month,int day,String expected){
  int times=0,weights=0,fats=0;String weight=null,fat=null;boolean wl=false,fl=false;
  for(String raw:lines){String s=raw.trim(); if(CalendarPlan.ROW.matcher(s).matches()){if(!expected.equals(CalendarPlan.row(s,month,day)))return Map.of();times++;}
   wl|=s.contains("體重")||s.contains("体重");fl|=s.contains("體脂率")||s.contains("体脂率");
   Matcher m=UNIT.matcher(s);while(m.find()){double v=Double.parseDouble(m.group(1));if(m.group(2).equalsIgnoreCase("kg")){if(v<=0||v>1000)return Map.of();weights++;weight=m.group(1);}else{if(v<=0||v>100)return Map.of();fats++;fat=m.group(1);}}
  }
  if(times!=1||weights!=1||fats!=1||!wl||!fl)return Map.of();return Map.of("體重",weight,"體脂率",fat);
 }
}
