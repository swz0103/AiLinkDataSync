package tw.local.ailinksync;
import java.util.*;
import java.util.regex.*;
final class Parser {
 static final String[] LABELS={"體重","BMI","體脂率","肌肉率","水分率","骨重","基礎代謝率","蛋白率","身體年齡","水分重量","脂肪量","蛋白量","身體評分","內臟脂肪指數","皮下脂肪率","骨骼肌量","心率","體重控制量"};
 static final Pattern DATE=Pattern.compile("(20\\d{2})[-/](\\d{1,2})[-/](\\d{1,2})\\s+(\\d{1,2}):(\\d{2})");
 static final Pattern NUM=Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)\\s*(kg|%|kcal|bpm)?$",Pattern.CASE_INSENSITIVE);
 static String date(List<String> lines){for(String s:lines){Matcher m=DATE.matcher(s);if(m.find())try{return java.time.LocalDateTime.of(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)),Integer.parseInt(m.group(4)),Integer.parseInt(m.group(5))).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));}catch(Exception ignored){}}return null;}
 static final Pattern CARD=Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)\\s*(kg|%|kcal|bpm)?(?:\\s+(?:偏胖|偏瘦|正常|標準|标准|偏高|偏低|不足|優|优|高|低|偏大|警惕|良好|過高|过高))?$",Pattern.CASE_INSENSITIVE);
 static Map<String,String> values(List<String> lines){Map<String,String> out=new LinkedHashMap<>();for(int i=0;i<lines.size();i++){String s=lines.get(i).trim(); for(String l:LABELS){if(s.equals(l)&&i+1<lines.size()){Matcher m=CARD.matcher(lines.get(i+1).trim());if(m.matches()&&unitOK(l,m.group(2),i+2<lines.size()?lines.get(i+2):""))put(out,l,m.group(1));}else if(s.startsWith(l+" ")||s.startsWith(l+"：")||s.startsWith(l+":")){Matcher m=CARD.matcher(s.substring(l.length()+1).trim());if(m.matches()&&unitOK(l,m.group(2),i+1<lines.size()?lines.get(i+1):""))put(out,l,m.group(1));}}}return out;}
 static boolean unitOK(String label,String unit,String next){String required= switch(label){case "體重","骨重","水分重量","脂肪量","蛋白量","骨骼肌量","體重控制量" -> "kg";case "體脂率","肌肉率","水分率","蛋白率","皮下脂肪率" -> "%";case "基礎代謝率" -> "kcal";case "心率" -> "bpm";default -> null;};return required==null?unit==null:required.equalsIgnoreCase(unit==null?next.trim():unit);}
 static void put(Map<String,String> out,String label,String value){String old=out.putIfAbsent(label,value);if(old!=null&&!old.equals(value))throw new IllegalArgumentException("conflicting values: "+label);}
 static boolean hasMeasurements(List<String> lines){return !values(lines).isEmpty();}
 static String csv(String s){return "\""+s.replace("\"","\"\"")+"\"";}
}
