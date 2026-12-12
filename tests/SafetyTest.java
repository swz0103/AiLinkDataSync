package tw.local.ailinksync;
import java.time.*;import java.util.*;
public class SafetyTest {
 static void yes(boolean v){if(!v)throw new AssertionError();}
 public static void main(String[] args){
 yes(CalendarPlan.previous("上一月"));yes(CalendarPlan.previous("Previous month"));yes(!CalendarPlan.previous("刪除"));yes(!CalendarPlan.previous("分享"));yes(!CalendarPlan.previous("下一月"));
 yes(YearMonth.of(2026,1).minusMonths(1).equals(YearMonth.of(2025,12)));
 yes(Parser.hasMeasurements(List.of("體重","72.0 kg")));yes(!Parser.hasMeasurements(List.of("刪除")));
 yes(Parser.values(List.of("體重","72.0 kg","體重","72.0 kg")).size()==1);
 boolean conflict=false;try{Parser.values(List.of("體重","72.0 kg","體重","73.0 kg"));}catch(IllegalArgumentException e){conflict=true;}yes(conflict);
 System.out.println("10 safety checks passed");
 }
}
