package tw.local.ailinksync;
import java.time.*;
import java.time.format.*;
import java.util.*;
final class ImportPlan {
 static final DateTimeFormatter FORMAT=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);
 static final ZoneId ZONE=ZoneId.of("Asia/Taipei");
 static final class Entry {
  final String kind,id; final Instant time; final ZoneOffset offset; final double value;
  Entry(String kind, LocalDateTime date,double value){this.kind=kind;this.value=value;this.time=date.atZone(ZONE).toInstant();this.offset=ZONE.getRules().getOffset(time);this.id="ailink-"+kind+"-"+time.getEpochSecond();}
 }
 static LocalDateTime cutoff(String s){return LocalDateTime.parse(s.trim(),FORMAT);}
 static List<Entry> plan(String date,Map<String,String> values,LocalDateTime before,Instant now){return plan(date,values,before,now,false);}
 static List<Entry> plan(String date,Map<String,String> values,LocalDateTime before,Instant now,boolean expanded){
  LocalDateTime d=cutoff(date); if(!d.isBefore(before))return List.of(); if(d.atZone(ZONE).toInstant().isAfter(now))throw new IllegalArgumentException("未來日期");
  List<Entry> result=new ArrayList<>(); add(result,"weight",d,values.get("體重"),0,1000); add(result,"fat",d,values.get("體脂率"),0,100); if(expanded && values.containsKey("體重") && values.containsKey("體脂率")) {
   double weight=Double.parseDouble(values.get("體重")), fat=Double.parseDouble(values.get("體脂率"));
   add(result,"bone",d,values.get("骨重"),0,weight);
   add(result,"water",d,values.get("水分重量"),0,weight);
   add(result,"bmr",d,values.get("基礎代謝率"),0,10000);
   if(values.containsKey("去脂體重"))add(result,"lean",d,values.get("去脂體重"),0,weight);
  } return result;
 }
 private static void add(List<Entry> out,String kind,LocalDateTime d,String s,double min,double max){if(s==null||s.isBlank())return;double v=Double.parseDouble(s);if(!Double.isFinite(v)||v<=min||v>max)throw new IllegalArgumentException("數值超出範圍: "+kind);out.add(new Entry(kind,d,v));}
}
