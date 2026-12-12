package tw.local.ailinksync;
import java.time.*;import java.util.regex.*;
final class CalendarPlan {
 static final Pattern MONTH=Pattern.compile("^(20\\d{2})[-/](0?[1-9]|1[0-2])$");
 static final Pattern ROW=Pattern.compile("^(\\d{1,2})[-/](\\d{1,2})\\s+(\\d{1,2}):(\\d{2})$");
 static YearMonth month(String s){try{Matcher m=MONTH.matcher(s.trim());return m.matches()?YearMonth.of(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2))):null;}catch(Exception e){return null;}}
 static String row(String s,YearMonth month,int day){try{Matcher m=ROW.matcher(s.trim());if(!m.matches()||Integer.parseInt(m.group(1))!=month.getMonthValue()||Integer.parseInt(m.group(2))!=day)return null;return LocalDateTime.of(month.atDay(day),LocalTime.of(Integer.parseInt(m.group(3)),Integer.parseInt(m.group(4)))).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));}catch(Exception e){return null;}}
 static boolean previous(String s){return java.util.Set.of("上一月","上個月","上个月","上月","Previous month","previous month","‹","〈","<").contains(s.trim());}
 static boolean calendar(java.util.List<String> lines){return lines.contains("數據對比")||lines.contains("数据对比");}
 static boolean navigationPage(java.util.List<String> lines){return calendar(lines)||lines.contains("歷史記錄")||lines.contains("历史记录")||lines.contains("展開查看詳情")||lines.contains("展开查看详情")||lines.contains("Home")||((lines.contains("測量")||lines.contains("测量"))&&(lines.contains("設置")||lines.contains("设置")));}
 static boolean detail(java.util.List<String> lines){return !navigationPage(lines)&&(lines.contains("記錄")||lines.contains("记录"))&&(lines.contains("人體成分分析")||lines.contains("人体成分分析"));}
}
