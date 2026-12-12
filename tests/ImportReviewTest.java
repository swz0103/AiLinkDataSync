package tw.local.ailinksync;
import java.util.*;
public class ImportReviewTest {
 static int n;static void check(boolean b){if(!b)throw new AssertionError("check "+n);n++;}
 public static void main(String[] args){
 check(ImportReview.eligible("end_candidate",2,false));check(!ImportReview.eligible("end_candidate",0,true));check(!ImportReview.eligible("in_progress",2,true));check(!ImportReview.eligible("",2,true));
 for(String s:List.of("unchanged_view","scroll_limit","no_scroll_node","scroll_rejected")){check(!ImportReview.eligible(s,2,false));check(ImportReview.eligible(s,2,true));}
 check(Parser.values(List.of("骨重","2.8 kg")).get("骨重").equals("2.8"));check(Parser.values(List.of("骨重","2.8%")).isEmpty());check(Parser.values(List.of("水分重量","40.0","kg")).get("水分重量").equals("40.0"));check(Parser.values(List.of("肌肉率","70.0 kg")).isEmpty());check(Parser.values(List.of("基礎代謝率","1500 kcal")).size()==1);check(Parser.values(List.of("基礎代謝率","1500")).isEmpty());check(Parser.values(List.of("BMI","24.0%")).isEmpty());check(Parser.values(List.of("BMI","24.0")).size()==1);check(Parser.values(List.of("心率","70 bpm")).size()==1);check(Parser.values(List.of("脂肪量","28.0 kg")).size()==1);System.out.println(n+" review and unit checks passed");
 }
}
