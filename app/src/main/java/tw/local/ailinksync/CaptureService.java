package tw.local.ailinksync;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.*;
import android.graphics.Rect;
import android.os.*;
import android.content.SharedPreferences;
import java.time.YearMonth;
import java.util.*;
public class CaptureService extends AccessibilityService {
 private static final String PKG="com.pingwang.elink";
 private final Handler h=new Handler(Looper.getMainLooper());
 private enum State { WAIT, DAY, ROW, DETAIL, RETURN, PREVIOUS }
 private State state=State.WAIT; private YearMonth month; private int day=1, scrolls=0, attempts=0; private String expected,lastPage; private long next=0,started=0; private final Set<String> visited=new HashSet<>(); private int uncertain=0, monthsLeft=1; private YearMonth targetMonth; private boolean capturedThisDetail=false; private int incompleteDetails=0; private final DetailScan scan=new DetailScan(); private int summaryCount=0; private int rowScrolls=0; private String lastRows=null;
 private final Runnable tick=new Runnable(){public void run(){try{heartbeat();if(prefs().getBoolean("diagnostic",false))diagnose();else {diagStart=0;bestScore=-1;bestDiag="";step();}}catch(Exception e){stop("停止：畫面或資料處理錯誤 "+e.getClass().getSimpleName());}finally{h.postDelayed(this,450);}}};
 @Override protected void onServiceConnected(){super.onServiceConnected();prefs().edit().putBoolean("auto",false).putString("progress","待命").apply();h.removeCallbacks(tick);h.post(tick);}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){}
 @Override public void onInterrupt(){stop("服務中斷");}
 @Override public void onDestroy(){h.removeCallbacks(tick);stop("服務已停止");super.onDestroy();}
 private long lastHeartbeat=0, diagStart=0; private String bestDiag=""; private int bestScore=-1;
 private void heartbeat(){long now=SystemClock.elapsedRealtime();if(now-lastHeartbeat>=1000){lastHeartbeat=now;prefs().edit().putLong("heartbeat",now).apply();}}
 private void diagnose(){
  long now=SystemClock.elapsedRealtime();if(diagStart==0)diagStart=now;
  if(now-diagStart>60000){prefs().edit().putBoolean("diagnostic",false).putString("diag_state","60 秒診斷結束").putString("diag_report",bestDiag.isEmpty()?"No AiLink window observed":bestDiag).apply();return;}
  AccessibilityNodeInfo root=getRootInActiveWindow();
  if(root==null){prefs().edit().putString("diag_state","無法取得目前視窗").apply();return;}
  String pkg=String.valueOf(root.getPackageName());
  if(!PKG.equals(pkg)){prefs().edit().putString("diag_state","等待 AiLink 視窗（其他 App 不讀取）").apply();return;}
  List<AccessibilityNodeInfo> nodes=new ArrayList<>();List<String> lines=new ArrayList<>();walk(root,nodes,lines);
  StringBuilder report=new StringBuilder("Build 5 | AiLink window\n");
  report.append("nodes=").append(nodes.size()).append(" labels=").append(lines.size()).append("\n");
  // Only metadata and recognized calendar markers; no arbitrary health or account text.
  for(AccessibilityNodeInfo n:nodes){if(report.length()>16000)break;String l=label(n);String marker=CalendarPlan.month(l)!=null?"MONTH":l.matches("[0-9]{1,2}")?"NUMERIC":CalendarPlan.calendar(List.of(l))?"COMPARE":l.contains("週")||l.contains("周")||l.contains("星期")?"WEEKDAY":l.isEmpty()?"EMPTY":"OTHER";
   report.append(marker).append(" ").append(n.getClassName()).append(" ").append(bounds(n)).append(" click=").append(n.isClickable()).append(" scroll=").append(n.isScrollable()).append("\n");
  }
  int score=lines.size()*100+nodes.size();if(score>=bestScore){bestScore=score;bestDiag=report.toString();prefs().edit().putString("diag_report",bestDiag).apply();}prefs().edit().putString("diag_state","持續診斷：最佳節點分數 "+bestScore+"，目前節點 "+nodes.size()+" / 文字 "+lines.size()).apply();
 }
 private SharedPreferences prefs(){return getSharedPreferences("capture",0);}
 private void status(String s){prefs().edit().putString("progress",s).apply();}
 private void reset(){state=State.WAIT;month=null;day=1;visited.clear();uncertain=0;attempts=0;expected=null;scrolls=0;lastPage=null;started=0;incompleteDetails=0;summaryCount=0;rowScrolls=0;lastRows=null;}
 private void stop(String s){prefs().edit().putBoolean("auto",false).putString("progress",s).apply();reset();}
 private void delay(long ms){next=SystemClock.elapsedRealtime()+ms;attempts=0;}
 private static String label(AccessibilityNodeInfo n){CharSequence t=n.getText();if(t==null||t.length()==0)t=n.getContentDescription();return t==null?"":t.toString().trim();}
 private void walk(AccessibilityNodeInfo n,List<AccessibilityNodeInfo> nodes,List<String> lines){if(n==null)return;if(n.isVisibleToUser()){nodes.add(n);String s=label(n);if(!s.isEmpty())lines.add(s);}for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)walk(c,nodes,lines);}}
 private static Rect bounds(AccessibilityNodeInfo n){Rect r=new Rect();n.getBoundsInScreen(r);return r;}
 // Only click a narrowly bounded, visible semantic node or its small clickable parent.
 private boolean click(AccessibilityNodeInfo n,Rect area,int maxW,int maxH){for(int i=0;n!=null&&i<5;i++,n=n.getParent()){Rect b=bounds(n);if(!n.isVisibleToUser()||!area.contains(b)||b.width()>maxW||b.height()>maxH||b.isEmpty())return false;if(n.isClickable()&&n.isEnabled())return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);}return false;}
 private void advance(){rowScrolls=0;lastRows=null;day++;state=State.DAY;delay(800);}
 private void waitOrStop(String reason){if(++attempts>=8)stop(reason);else next=SystemClock.elapsedRealtime()+500;}
 private void step(){if(!prefs().getBoolean("auto",false)){if(state!=State.WAIT)reset();return;}long now=SystemClock.elapsedRealtime();if(now<next)return;if(started!=0&&now-started>90*60*1000L){stop("超過本次時間上限，已保留已讀資料");return;}
  AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null||!PKG.contentEquals(root.getPackageName()==null?"":root.getPackageName())){if(state!=State.WAIT)stop("離開 AiLink，已停止");else status(root==null?"Build 5：無法取得視窗":"Build 5：等待 AiLink 前景視窗");return;}
  List<AccessibilityNodeInfo> nodes=new ArrayList<>();List<String> lines=new ArrayList<>();walk(root,nodes,lines);Rect screen=bounds(root);if(screen.width()<100||screen.height()<100){stop("無法辨識畫面範圍");return;}
  boolean cal=CalendarPlan.calendar(lines);YearMonth visibleMonth=null;AccessibilityNodeInfo monthNode=null;for(AccessibilityNodeInfo n:nodes){YearMonth m=CalendarPlan.month(label(n));if(m!=null){if(visibleMonth!=null&&!visibleMonth.equals(m)){stop("月份不明確");return;}visibleMonth=m;monthNode=n;}}
  if(!cal && visibleMonth!=null){long days=lines.stream().map(String::trim).filter(x->x.matches("(?:[1-9]|[12][0-9]|3[01])")).distinct().count();boolean weekday=lines.stream().anyMatch(x->x.contains("週日")||x.contains("周日")||x.contains("星期日"));cal=days>=20&&weekday;}
  if(state==State.WAIT){if(!cal||visibleMonth==null){status("等待日曆：可見節點 "+nodes.size()+"，文字 "+lines.size()+"，月份 "+(visibleMonth==null?"未辨識":"已辨識")+"，數據對比 "+(cal?"已辨識":"未辨識")+"，日期節點 "+lines.stream().filter(x->x.matches("[0-9]{1,2}")).count());return;}month=visibleMonth;monthsLeft=Math.max(1,Math.min(24,prefs().getInt("months",1)));started=now;state=State.DAY;status("開始擷取 "+month);}
  if(state==State.DAY||state==State.ROW||state==State.RETURN){if(!cal||!month.equals(visibleMonth)){waitOrStop("日曆或月份改變，已停止");return;}}
  if(state==State.PREVIOUS){if(!cal||!targetMonth.equals(visibleMonth)){waitOrStop("未確認已切換至 "+targetMonth);return;}month=visibleMonth;day=1;state=State.DAY;delay(800);return;}
  if(state==State.RETURN){state=State.ROW;delay(1000);return;}
  if(state==State.DAY){if(day>month.lengthOfMonth()){if(--monthsLeft==0){stop("已遍歷指定月份；已開啟 "+visited.size()+" 筆（其中日曆交叉核對 "+summaryCount+" 筆）；無法確認或沒有紀錄的日期 "+uncertain+" 天；未確認到底的詳細頁 "+incompleteDetails+" 筆。請核對匯出結果。");return;}
    Rect mb=bounds(monthNode);Rect header=new Rect(screen.left, Math.max(screen.top,mb.top-screen.height()/30),mb.left,mb.bottom+screen.height()/30);List<AccessibilityNodeInfo> arrows=new ArrayList<>();for(AccessibilityNodeInfo n:nodes)if(CalendarPlan.previous(label(n))&&header.contains(bounds(n)))arrows.add(n);
    if(arrows.size()!=1||!click(arrows.get(0),header,screen.width()/5,screen.height()/9)){stop("無法辨識上一月按鈕，已保留資料；可手動切換月份後再開始");return;}targetMonth=month.minusMonths(1);state=State.PREVIOUS;delay(1200);return;}
   Rect grid=new Rect(screen.left,bounds(monthNode).bottom,screen.right,screen.top+(int)(screen.height()*.48));List<AccessibilityNodeInfo> candidates=new ArrayList<>();for(AccessibilityNodeInfo n:nodes)if(label(n).equals(String.valueOf(day))&&grid.contains(bounds(n)))candidates.add(n);
   if(candidates.size()!=1||!click(candidates.get(0),grid,screen.width()/5,screen.height()/9)){stop("無法安全定位日曆日期 "+month+"/"+day+"；請勿使用猜測座標");return;}state=State.ROW;status("讀取 "+month+"/"+day);delay(1400);return;}
  if(state==State.ROW){Rect rows=new Rect(screen.left,screen.top+(int)(screen.height()*.38),screen.right,screen.top+(int)(screen.height()*.89));List<AccessibilityNodeInfo> candidates=new ArrayList<>();List<String> dates=new ArrayList<>();for(AccessibilityNodeInfo n:nodes){String d=CalendarPlan.row(label(n),month,day);if(d!=null&&rows.contains(bounds(n))){if(dates.contains(d)){stop("同分鐘多筆或重複節點，需人工確認");return;}dates.add(d);if(!visited.contains(d))candidates.add(n);}}
   if(candidates.isEmpty()){if(dates.isEmpty()){if(++attempts<3){next=now+650;return;}uncertain++;advance();return;}
    AccessibilityNodeInfo list=null;for(AccessibilityNodeInfo n:nodes){Rect b=bounds(n);if(n.isScrollable()&&rows.contains(b)&&b.height()>screen.height()/12){list=n;break;}}
    String fingerprint=dates.toString();if(list!=null&&rowScrolls<20&&!fingerprint.equals(lastRows)){lastRows=fingerprint;if(list.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)){rowScrolls++;delay(850);return;}}
    if(rowScrolls>=20)uncertain++;advance();return;}
   AccessibilityNodeInfo n=candidates.get(0);expected=CalendarPlan.row(label(n),month,day);
   // Calendar values are only a cross-check, never a substitute for the detail scan.
   for(AccessibilityNodeInfo parent=n;parent!=null;parent=parent.getParent()){
    Rect b=bounds(parent);if(!rows.contains(b)||b.height()>screen.height()/3)break;
    List<AccessibilityNodeInfo> rowNodes=new ArrayList<>();List<String> rowLines=new ArrayList<>();walk(parent,rowNodes,rowLines);
    Map<String,String> summary=SummaryParser.parse(rowLines,month,day,expected);
    if(!summary.isEmpty()){Store.merge(this,expected,summary,rowLines);summaryCount++;break;}
   }
   if(!click(n,rows,screen.width(),screen.height()/3)){stop("無法安全開啟量測列 "+expected);return;}state=State.DETAIL;scrolls=0;lastPage=null;capturedThisDetail=false;scan.reset();Store.markDetail(this,expected,"in_progress",0);delay(1300);return;}
  if(state==State.DETAIL){if(!CalendarPlan.detail(lines)){waitOrStop("未進入可辨識詳細頁");return;}String date=Parser.date(lines);if(scrolls==0&&!expected.equals(date)){waitOrStop("詳細頁日期與日曆不符，已停止");return;}if(date!=null&&!expected.equals(date)){stop("量測日期改變，已停止");return;}
   Map<String,String> values=Parser.values(lines);scan.accept(lines,values);Store.merge(this,expected,values,lines);if(!values.isEmpty())capturedThisDetail=true;
   Store.markDetail(this,expected,"in_progress",scan.pages());
   if(scrolls>=40){finishDetail("scroll_limit");return;}
   if(scan.repeated()){finishDetail("unchanged_view");return;}
   AccessibilityNodeInfo best=null;long area=0;for(AccessibilityNodeInfo n:nodes){Rect r=bounds(n);long a=(long)r.width()*r.height();if(n.isScrollable()&&r.height()>screen.height()/5&&a>area){best=n;area=a;}}
   if(best==null){finishDetail("no_scroll_node");return;}
   boolean forward=false;for(AccessibilityNodeInfo.AccessibilityAction action:best.getActionList())if(action.getId()==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)forward=true;
   if(!forward){finishDetail("end_candidate");return;}
   if(best.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)){scrolls++;delay(1000);}else finishDetail("scroll_rejected");}

 }
 private void finishDetail(String reason){Store.markDetail(this,expected,reason,scan.pages());if(!reason.equals("end_candidate"))incompleteDetails++;if(!capturedThisDetail){stop("詳細頁沒有可讀數值："+expected);return;}visited.add(expected);if(!performGlobalAction(GLOBAL_ACTION_BACK)){stop("無法返回日曆");return;}state=State.RETURN;delay(1100);}
}
