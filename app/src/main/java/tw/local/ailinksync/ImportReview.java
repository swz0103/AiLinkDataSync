package tw.local.ailinksync;
final class ImportReview {
 static boolean eligible(String status,int pages,boolean reviewed){
  if(pages<1)return false;
  if("end_candidate".equals(status))return true;
  return reviewed&&java.util.Set.of("unchanged_view","scroll_limit","no_scroll_node","scroll_rejected","bottom_candidate","transition_unverified").contains(status);
 }
}
