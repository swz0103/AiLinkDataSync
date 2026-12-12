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
 private final CalendarVision vision=new CalendarVision(); private boolean visionPending=false; private long visionAt=0; private List<CalendarVision.Item> visionItems=Collections.emptyList(); private long visionSession=-1; private final Set<String> failedRows=new HashSet<>(); private final java.util.SortedSet<Integer> markedDays=new java.util.TreeSet<>(); private YearMonth markedMonth=null; private boolean visualDetail=false; private String visualRowKey=null;
 private final Handler h=new Handler(Looper.getMainLooper());
 private enum State { WAIT, DAY, ROW, DETAIL, RETURN, PREVIOUS }
 private State state=State.WAIT; private YearMonth month; private int day=1, scrolls=0, attempts=0; private String expected,lastPage; private long next=0,started=0; private final Set<String> visited=new HashSet<>(); private int uncertain=0, monthsLeft=1; private YearMonth targetMonth; private boolean capturedThisDetail=false; private int incompleteDetails=0; private final DetailScan scan=new DetailScan(); private int summaryCount=0; private int bottomChecks=0; private int rowScrolls=0; private String lastRows=null;
 private final Runnable tick=new Runnable(){public void run(){try{heartbeat();checkSession();if(prefs().getBoolean("diagnostic",false))diagnose();else {diagStart=0;bestScore=-1;bestDiag="";diagPages.clear();if(prefs().getBoolean("manual_scan",false))manualScan();else {manualDate=null;manualStart=0;manualScrolls=0;manualLast=null;gestureTried=false;step();}}}catch(Exception e){stop("停止：畫面或資料處理錯誤 "+e.getClass().getSimpleName());}finally{h.postDelayed(this,450);}}};
 @Override protected void onServiceConnected(){super.onServiceConnected();prefs().edit().putBoolean("auto",false).putBoolean("manual_scan",false).putBoolean("diagnostic",false).putString("progress","待命").apply();h.removeCallbacks(tick);h.post(tick);}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){}
 @Override public void onInterrupt(){stop("服務中斷");}
 @Override public void onDestroy(){h.removeCallbacks(tick);vision.close();stop("服務已停止");super.onDestroy();}
 private long session=-1; private int retries=0;
 private void checkSession(){long id=prefs().getLong("session",0);if(id!=session){session=id;reset();next=0;manualStart=0;manualDate=null;manualLast=null;manualScrolls=0;gestureTried=false;retries=0;diagStart=0;diagPages.clear();bestDiag="";}}
 private void log(String message){String old=prefs().getString("run_log","");if(old.length()>24000)old=old.substring(old.length()-20000);prefs().edit().putString("run_log",old+"\n"+SystemClock.elapsedRealtime()+" "+message).apply();}
 private long lastHeartbeat=0, diagStart=0; private String bestDiag=""; private int bestScore=-1; private final Map<String,String> diagPages=new LinkedHashMap<>(); private int exitChecks=0; private long manualStart=0; private int manualScrolls=0; private boolean gestureTried=false; private String manualDate=null; private List<String> manualLast=null;
 private void heartbeat(){long now=SystemClock.elapsedRealtime();if(now-lastHeartbeat>=1000){lastHeartbeat=now;prefs().edit().putLong("heartbeat",now).apply();}}
 private void diagnose(){
  long now=SystemClock.elapsedRealtime();if(diagStart==0)diagStart=now;
  if(now-diagStart>60000){prefs().edit().putBoolean("diagnostic",false).putString("diag_state","60 秒診斷結束").putString("diag_report",bestDiag.isEmpty()?"No AiLink window observed":bestDiag).apply();return;}
  AccessibilityNodeInfo root=getRootInActiveWindow();
  if(root==null){prefs().edit().putString("diag_state","無法取得目前視窗").apply();return;}
  String pkg=String.valueOf(root.getPackageName());
  if(!PKG.equals(pkg)){prefs().edit().putString("diag_state","等待 AiLink 視窗（其他 App 不讀取）").apply();return;}
  List<AccessibilityNodeInfo> nodes=new ArrayList<>();List<String> lines=new ArrayList<>();walk(root,nodes,lines);
  StringBuilder report=new StringBuilder("Build 22 | AiLink window\n");
  report.append("dateParsed=").append(Parser.date(lines)!=null).append(" detail=").append(CalendarPlan.detail(lines)).append("\n");
  report.append("nodes=").append(nodes.size()).append(" labels=").append(lines.size()).append("\n");
  // Only metadata and recognized calendar markers; no arbitrary health or account text.
  for(AccessibilityNodeInfo n:nodes){if(report.length()>16000)break;String l=label(n);String marker=CalendarPlan.month(l)!=null?"MONTH":l.matches("[0-9]{1,2}")?"NUMERIC":CalendarPlan.calendar(List.of(l))?"COMPARE":l.contains("週")||l.contains("周")||l.contains("星期")?"WEEKDAY":l.isEmpty()?"EMPTY":"OTHER";
   report.append(marker).append(" ").append(n.getClassName()).append(" ").append(bounds(n)).append(" click=").append(n.isClickable()).append(" scroll=").append(n.isScrollable()).append("\n");
  }
  long dates=lines.stream().filter(x->x.matches("(?:[1-9]|[12][0-9]|3[01])")).distinct().count();
  String category=CalendarPlan.detail(lines)?"DETAIL":dates>=15?"CALENDAR_CANDIDATE":CalendarPlan.calendar(lines)?"COMPARE_CANDIDATE":"OTHER";
  String signature=category+":"+nodes.size()+":"+lines.size()+":"+dates;
  if(diagPages.size()<24&&!diagPages.containsKey(signature)){
   diagPages.put(signature,"PAGE "+category+" dayCandidates="+dates+"\n"+report);
   bestDiag=String.join("\n---\n",diagPages.values());
   prefs().edit().putString("diag_report",bestDiag).apply();
  }
  prefs().edit().putString("diag_state","持續診斷："+category+"，已記錄 "+diagPages.size()+" 種畫面").apply();
 }
 private void manualScan(){
  long now=SystemClock.elapsedRealtime();if(manualStart==0){exitChecks=0;manualStart=now;log("manual scan started");}if(now-manualStart>120000){endManual("timeout");return;}if(now<next)return;
  AccessibilityNodeInfo root=getRootInActiveWindow();
  if(root==null||!PKG.equals(String.valueOf(root.getPackageName()))){if(manualDate!=null){log("window unavailable or foreign");endManual("left_window");}return;}
  List<AccessibilityNodeInfo> nodes=new ArrayList<>();List<String> lines=new ArrayList<>();walk(root,nodes,lines);
  String date=Parser.date(lines);
  if(manualDate==null){if(!CalendarPlan.detail(lines)||date==null){status("手動掃描：詳細頁="+CalendarPlan.detail(lines)+" 日期解析="+(date!=null)+"；請回到紀錄頂部");return;}manualDate=date;manualScrolls=0;manualLast=null;Store.markDetail(this,date,"in_progress",0);}
  if(CalendarPlan.navigationPage(lines)||(date!=null&&!manualDate.equals(date))){log("transition calendar="+CalendarPlan.calendar(lines)+" dateChanged="+(date!=null&&!manualDate.equals(date)));if(++exitChecks>=4){Store.markDetail(this,manualDate,"transition_unverified",manualScrolls);manualDate=null;manualLast=null;manualScrolls=0;gestureTried=false;retries=0;exitChecks=0;manualStart=now;status("等待下一筆詳細紀錄，不操作日曆");}return;}exitChecks=0;
  boolean unchanged=lines.equals(manualLast);
  if(unchanged&&gestureTried&&++retries>=3){Store.markDetail(this,manualDate,"bottom_candidate",manualScrolls);status("已到疑似底部，等待切換日期");next=now+1000;return;}
  if(!unchanged){Map<String,String> values=Parser.values(lines);Store.merge(this,manualDate,values,lines);manualLast=new ArrayList<>(lines);manualScrolls++;gestureTried=false;retries=0;log("page "+manualScrolls+" labels="+lines.size()+" parsed="+values.size());if(values.isEmpty()){StringBuilder shape=new StringBuilder();for(String line:lines){if(shape.length()>2500)break;String safe=line.replaceAll("[0-9]","0");boolean known=false;for(String metric:Parser.LABELS)if(line.contains(metric))known=true;shape.append(known||safe.matches("[0 .:%/kKgGcCaAlLbBpPmM-]+")?safe.replaceAll("[^\\p{IsHan}0 .:%/kKgGcCaAlLbBpPmM-]","?"):"[other]").append(" | ");}log("local parser diagnostic: "+shape); }}
  Store.markDetail(this,manualDate,"in_progress",manualScrolls);
  if(manualScrolls>=40){endManual("scroll_limit");return;}
  AccessibilityNodeInfo best=null;long area=0;for(AccessibilityNodeInfo n:nodes){Rect r=bounds(n);long a=(long)r.width()*r.height();if(n.isScrollable()&&a>area){best=n;area=a;}}
  if(best==null||unchanged||!best.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)){gestureTried=true;log("manual gesture fallback retry="+retries+" node="+(best!=null));if(!swipeDetail(best,root)){endManual("scroll_rejected");return;}}
  status("手動掃描：已保存 "+manualScrolls+" 個區段");next=now+1700;
 }
 private boolean swipeDetail(AccessibilityNodeInfo node,AccessibilityNodeInfo root){
  Rect screen=bounds(root),r=node==null?new Rect(screen):bounds(node);
  if(!screen.contains(r)||r.height()<screen.height()/2||r.width()<screen.width()/2)r=new Rect(screen);
  if(r.width()<100||r.height()<200||!PKG.equals(String.valueOf(root.getPackageName())))return false;
  android.graphics.Path p=new android.graphics.Path();float x=r.left+r.width()*(retries%2==0?.50f:.65f);boolean gentle=prefs().getBoolean("auto",false);p.moveTo(x,r.top+r.height()*.72f);p.lineTo(x,r.top+r.height()*(gentle?.50f:.38f));
  android.accessibilityservice.GestureDescription g=new android.accessibilityservice.GestureDescription.Builder().addStroke(new android.accessibilityservice.GestureDescription.StrokeDescription(p,0,550)).build();
  if(!prefs().getBoolean("manual_scan",false)&&!prefs().getBoolean("auto",false))return false;
  List<AccessibilityNodeInfo> guardNodes=new ArrayList<>();List<String> guardLines=new ArrayList<>();walk(root,guardNodes,guardLines);if(CalendarPlan.navigationPage(guardLines)){log("gesture blocked: navigation page");return false;}
  return dispatchGesture(g,new GestureResultCallback(){@Override public void onCompleted(android.accessibilityservice.GestureDescription ignored){log("gesture completed");}@Override public void onCancelled(android.accessibilityservice.GestureDescription ignored){if(prefs().getBoolean("manual_scan",false)&&session==prefs().getLong("session",0)){log("gesture cancelled; retry pending");}}},h);
 }
 private void endManual(String reason){log("manual stop: "+reason+" pages="+manualScrolls);if(manualDate!=null)Store.markDetail(this,manualDate,reason,manualScrolls);prefs().edit().putBoolean("manual_scan",false).putString("progress","單筆掃描停止："+reason+"；請核對資料，未確認完整").apply();manualDate=null;manualScrolls=0;manualLast=null;}
 private SharedPreferences prefs(){return getSharedPreferences("capture",0);}
 private void status(String s){if(!s.equals(prefs().getString("progress","")))log(s);prefs().edit().putString("progress",s).apply();}
 private void reset(){state=State.WAIT;month=null;day=1;visited.clear();failedRows.clear();markedDays.clear();markedMonth=null;visualDetail=false;visualRowKey=null;uncertain=0;attempts=0;expected=null;scrolls=0;lastPage=null;started=0;incompleteDetails=0;summaryCount=0;rowScrolls=0;lastRows=null;}
 private void stop(String s){log(s);prefs().edit().putBoolean("auto",false).putBoolean("manual_scan",false).putBoolean("diagnostic",false).putString("progress",s).apply();reset();}
 private void delay(long ms){next=SystemClock.elapsedRealtime()+ms;attempts=0;}
 private static String label(AccessibilityNodeInfo n){CharSequence t=n.getText();if(t==null||t.length()==0)t=n.getContentDescription();return t==null?"":t.toString().trim();}
 private void walk(AccessibilityNodeInfo n,List<AccessibilityNodeInfo> nodes,List<String> lines){if(n==null)return;if(n.isVisibleToUser()){nodes.add(n);String s=label(n);if(!s.isEmpty())lines.add(s);}for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)walk(c,nodes,lines);}}
 private static Rect bounds(AccessibilityNodeInfo n){Rect r=new Rect();n.getBoundsInScreen(r);return r;}
 // Only click a narrowly bounded, visible semantic node or its small clickable parent.
 private boolean click(AccessibilityNodeInfo n,Rect area,int maxW,int maxH){for(int i=0;n!=null&&i<5;i++,n=n.getParent()){Rect b=bounds(n);if(!n.isVisibleToUser()||!area.contains(b)||b.width()>maxW||b.height()>maxH||b.isEmpty())return false;if(n.isClickable()&&n.isEnabled())return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);}return false;}
 private void advance(){rowScrolls=0;lastRows=null;day++;state=State.DAY;delay(800);}
 private void waitOrStop(String reason){if(++attempts>=8)stop(reason);else next=SystemClock.elapsedRealtime()+500;}
 private void step(){if(!prefs().getBoolean("auto",false)){if(state!=State.WAIT)reset();return;}long now=SystemClock.elapsedRealtime();if(now<next)return;if(started!=0&&now-started>90*60*1000L){stop("超過本次時間上限，已保留已讀資料");return;}
  AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null||!PKG.contentEquals(root.getPackageName()==null?"":root.getPackageName())){if(state!=State.WAIT)stop("離開 AiLink，已停止");else status(root==null?"Build 22：無法取得視窗":"Build 22：等待 AiLink 前景視窗");return;}
  List<AccessibilityNodeInfo> nodes=new ArrayList<>();List<String> lines=new ArrayList<>();walk(root,nodes,lines);Rect screen=bounds(root);if(screen.width()<100||screen.height()<100){stop("無法辨識畫面範圍");return;}
  boolean cal=CalendarPlan.calendar(lines);if(cal&&state!=State.DETAIL&&lines.stream().noneMatch(v->CalendarPlan.month(v)!=null)){visualCalendar(screen,now);return;}YearMonth visibleMonth=null;AccessibilityNodeInfo monthNode=null;for(AccessibilityNodeInfo n:nodes){YearMonth m=CalendarPlan.month(label(n));if(m!=null){if(visibleMonth!=null&&!visibleMonth.equals(m)){stop("月份不明確");return;}visibleMonth=m;monthNode=n;}}
  if(!cal && visibleMonth!=null){long days=lines.stream().map(String::trim).filter(x->x.matches("(?:[1-9]|[12][0-9]|3[01])")).distinct().count();boolean weekday=lines.stream().anyMatch(x->x.contains("週日")||x.contains("周日")||x.contains("星期日"));cal=days>=20&&weekday;}
  if(state==State.WAIT){if(!cal||visibleMonth==null){if(navigateToCalendar(nodes,lines,screen)){next=now+1800;return;}status("等待日曆：可見節點 "+nodes.size()+"，文字 "+lines.size()+"，月份 "+(visibleMonth==null?"未辨識":"已辨識")+"，數據對比 "+(cal?"已辨識":"未辨識")+"，日期節點 "+lines.stream().filter(x->x.matches("[0-9]{1,2}")).count());return;}attempts=0;month=visibleMonth;monthsLeft=Math.max(1,Math.min(24,prefs().getInt("months",1)));started=now;state=State.DAY;status("開始擷取 "+month);}
  if(state==State.DAY||state==State.ROW||state==State.RETURN){if(!cal||!month.equals(visibleMonth)){waitOrStop("日曆或月份改變，已停止");return;}}
  if(state==State.PREVIOUS){if(!cal||!targetMonth.equals(visibleMonth)){waitOrStop("未確認已切換至 "+targetMonth);return;}month=visibleMonth;day=1;state=State.DAY;delay(800);return;}
  if(state==State.RETURN){state=State.ROW;delay(1000);return;}
  if(state==State.DAY){if(day>(month.getMonthValue()==12?12:month.lengthOfMonth())){if(--monthsLeft==0){stop("已遍歷指定月份；已開啟 "+visited.size()+" 筆（其中日曆交叉核對 "+summaryCount+" 筆）；無法確認或沒有紀錄的日期 "+uncertain+" 天；未確認到底的詳細頁 "+incompleteDetails+" 筆。請核對匯出結果。");return;}
    Rect mb=bounds(monthNode);Rect header=new Rect(screen.left, Math.max(screen.top,mb.top-screen.height()/30),mb.left,mb.bottom+screen.height()/30);List<AccessibilityNodeInfo> arrows=new ArrayList<>();for(AccessibilityNodeInfo n:nodes)if(CalendarPlan.previous(label(n))&&header.contains(bounds(n)))arrows.add(n);
    if(arrows.size()!=1||!click(arrows.get(0),header,screen.width()/5,screen.height()/9)){stop("無法辨識上一月按鈕，已保留資料；可手動切換月份後再開始");return;}targetMonth=month.minusMonths(1);state=State.PREVIOUS;delay(1200);return;}
   Rect grid=new Rect(screen.left,bounds(monthNode).bottom,screen.right,screen.top+(int)(screen.height()*.48));List<AccessibilityNodeInfo> candidates=new ArrayList<>();for(AccessibilityNodeInfo n:nodes)if(label(n).equals(String.valueOf(day))&&grid.contains(bounds(n)))candidates.add(n);
   if(candidates.size()!=1||!(click(candidates.get(0),grid,screen.width()/5,screen.height()/9)||tapNode(candidates.get(0),grid))){stop("無法安全定位日曆日期 "+month+"/"+day+"；請勿使用猜測座標");return;}state=State.ROW;status("讀取 "+month+"/"+day);delay(1400);return;}
  if(state==State.ROW){Rect rows=new Rect(screen.left,screen.top+(int)(screen.height()*.38),screen.right,screen.top+(int)(screen.height()*.89));List<AccessibilityNodeInfo> candidates=new ArrayList<>();List<String> dates=new ArrayList<>();for(AccessibilityNodeInfo n:nodes){String d=CalendarPlan.row(label(n),month,day);if(d!=null&&rows.contains(bounds(n))){if(dates.contains(d)){stop("同分鐘多筆或重複節點，需人工確認");return;}dates.add(d);if(!visited.contains(d))candidates.add(n);}}
   if(candidates.isEmpty()){if(dates.isEmpty()){if(++attempts<3){next=now+650;return;}uncertain++;advance();return;}
    for(AccessibilityNodeInfo list:nodes){Rect b=bounds(list);if(list.isScrollable()&&rows.contains(b)&&b.height()>screen.height()/12){uncertain++;log("calendar list may contain hidden rows; no navigation scrolling");break;}}advance();return;}
   AccessibilityNodeInfo n=candidates.get(0);expected=CalendarPlan.row(label(n),month,day);
   // Calendar values are only a cross-check, never a substitute for the detail scan.
   for(AccessibilityNodeInfo parent=n;parent!=null;parent=parent.getParent()){
    Rect b=bounds(parent);if(!rows.contains(b)||b.height()>screen.height()/3)break;
    List<AccessibilityNodeInfo> rowNodes=new ArrayList<>();List<String> rowLines=new ArrayList<>();walk(parent,rowNodes,rowLines);
    Map<String,String> summary=SummaryParser.parse(rowLines,month,day,expected);
    if(!summary.isEmpty()){Store.merge(this,expected,summary,rowLines);summaryCount++;break;}
   }
   if(!clickWeight(n,rows,screen)){stop("無法安全開啟量測列 "+expected);return;}state=State.DETAIL;scrolls=0;lastPage=null;capturedThisDetail=false;scan.reset();bottomChecks=0;Store.markDetail(this,expected,"in_progress",0);delay(1300);return;}
  if(state==State.DETAIL){if(scrolls==0&&!CalendarPlan.detail(lines)){if(cal&&++attempts>=5){failedRows.add(expected);visualDetail=false;uncertain++;log("未進入詳細頁 "+expected);state=State.ROW;delay(800);return;}if(cal){next=now+800;return;}waitOrStop("未進入可辨識詳細頁");return;}if(CalendarPlan.navigationPage(lines)){stop("詳細頁返回導航頁，已停止");return;}String date=Parser.date(lines);if(scrolls==0&&visualDetail){String prefix=month.atDay(day).toString();if(date==null){waitOrStop("詳細頁時間無法辨識");return;}if(!date.startsWith(prefix+" ")||visited.contains(date)){log("詳細頁日期不符或重複 "+date+" expected "+expected);failedRows.add(visualRowKey);uncertain++;visualDetail=false;if(!performGlobalAction(GLOBAL_ACTION_BACK)){stop("無法返回日曆");return;}state=State.RETURN;delay(1100);return;}log("詳細頁確認 "+date+" OCR "+expected);failedRows.add(visualRowKey);expected=date;visualDetail=false;}if(scrolls==0&&!expected.equals(date)){waitOrStop("詳細頁日期與日曆不符，已停止");return;}if(date!=null&&!expected.equals(date)){stop("量測日期改變，已停止");return;}
   Map<String,String> values=Parser.values(lines);scan.accept(lines,values);Store.merge(this,expected,values,lines);if(!values.isEmpty())capturedThisDetail=true;
   Store.markDetail(this,expected,"in_progress",scan.pages());
   if(scrolls>=40){finishDetail("scroll_limit");return;}
   if(scan.repeated()){if(++bottomChecks>=1){finishDetail("unchanged_view");return;}if(swipeDetail(null,root)){scrolls++;delay(1700);return;}finishDetail("scroll_rejected");return;}bottomChecks=0;
   AccessibilityNodeInfo best=null;long area=0;for(AccessibilityNodeInfo n:nodes){Rect r=bounds(n);long a=(long)r.width()*r.height();if(n.isScrollable()&&r.height()>screen.height()/5&&a>area){best=n;area=a;}}
   
   log("batch gesture fallback node="+(best!=null));if(swipeDetail(best,root)){scrolls++;delay(1700);}else finishDetail("scroll_rejected");}

 }
 private void visualCalendar(Rect screen,long now){
 if(android.os.Build.VERSION.SDK_INT<30){stop("自訂月曆需要 Android 11 以上");return;}
 if(visionPending||now-visionAt<1200)return;visionPending=true;visionAt=now;long token=session;
 takeScreenshot(android.view.Display.DEFAULT_DISPLAY,getMainExecutor(),new TakeScreenshotCallback(){
 public void onFailure(int error){visionPending=false;stop("月曆截圖失敗："+error);}
 public void onSuccess(ScreenshotResult shot){
 android.hardware.HardwareBuffer buffer=shot.getHardwareBuffer();android.graphics.Bitmap bitmap=null;
 try{android.graphics.Bitmap hardware=android.graphics.Bitmap.wrapHardwareBuffer(buffer,shot.getColorSpace());if(hardware!=null){bitmap=hardware.copy(android.graphics.Bitmap.Config.ARGB_8888,false);hardware.recycle();}}finally{buffer.close();}
 if(bitmap==null){visionPending=false;stop("無法讀取月曆截圖");return;}
 vision.read(bitmap,(items,image)->{visionPending=false;if(token!=session||!prefs().getBoolean("auto",false))return;AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null||!PKG.equals(String.valueOf(root.getPackageName())))return;List<AccessibilityNodeInfo> ns=new ArrayList<>();List<String> ls=new ArrayList<>();walk(root,ns,ls);if(!CalendarPlan.calendar(ls))return;applyVision(items,screen,image);},()->{visionPending=false;if(token==session)stop("離線月曆辨識失敗");});
 }});
 }
 private void applyVision(List<CalendarVision.Item> items,Rect screen,android.graphics.Bitmap image){
 CalendarVision.Item header=null;YearMonth visible=null;
 for(CalendarVision.Item item:items){YearMonth m=CalendarVision.month(item.text);if(m!=null&&item.box.centerY()<screen.top+screen.height()*.40){if(visible!=null&&!visible.equals(m)){stop("畫面月份不唯一");return;}visible=m;header=item;}}
 if(visible==null&&state!=State.WAIT&&month!=null){for(CalendarVision.Item item:items){if(item.text.startsWith("2026-")&&item.box.centerX()>screen.width()*.40&&item.box.centerX()<screen.width()*.60&&item.box.centerY()>screen.width()*.14&&item.box.centerY()<screen.width()*.38){header=item;break;}}if(header!=null){visible=state==State.PREVIOUS?targetMonth:month;log("月份 OCR 不清楚，暫用導航預期 "+visible+"，詳細頁仍須核對日期");}}
 if(visible==null){StringBuilder diagnostic=new StringBuilder("OCR items="+items.size()+" root="+screen);for(CalendarVision.Item item:items){if(item.box.centerY()>screen.top+screen.height()*.40||diagnostic.length()>1800)continue;String safe=(item.box.centerX()>screen.width()*.4&&item.box.centerX()<screen.width()*.6&&item.box.centerY()<screen.width()*.38)?item.text.replaceAll("[^\\p{L}\\p{N} /:.-]","?"):item.text.matches("[0-9０-９年 月./\\-–—−:]+")?item.text:"[other]";diagnostic.append(" | ").append(safe).append("@").append(item.box);}log(diagnostic.toString());waitOrStop("畫面辨識不到月份");return;}
 if(state==State.WAIT){if(!visible.equals(YearMonth.of(2026,12))&&!visible.equals(YearMonth.of(2026,11))){stop("請先開啟 2026 年 12 月或 11 月");return;}month=visible;day=month.getMonthValue()==11?2:1;monthsLeft=month.getMonthValue()==12?2:1;started=SystemClock.elapsedRealtime();state=State.DAY;attempts=0;}
 if(state==State.PREVIOUS){if(!visible.equals(targetMonth)){if(visible.equals(month)&&attempts<3){attempts++;int x=Math.round(screen.left+screen.width()*.350f),y=header.box.centerY();log("重試上一月左箭頭 "+x+","+y);if(!visualTap(new Rect(x-8,y-8,x+8,y+8),screen)){stop("上一月重試失敗");return;}next=SystemClock.elapsedRealtime()+1500;return;}waitOrStop("畫面月份未切換");return;}log("已確認切換至 "+visible);month=visible;day=month.getMonthValue()==11?2:1;state=State.DAY;delay(800);return;}
 if(!visible.equals(month)){stop("畫面月份不符");return;}
 if(state==State.RETURN){state=State.ROW;delay(900);return;}
 if(state==State.DAY){
 if(!month.equals(markedMonth)){java.util.SortedSet<Integer> found=new java.util.TreeSet<>();int first=month.getMonthValue()==11?2:1,last=month.getMonthValue()==12?12:month.lengthOfMonth();for(int n=first;n<=last;n++){CalendarVision.Item c=CalendarVision.gridDay(items,header,screen,month,n);if(c==null){waitOrStop("整月格線無法確認");return;}int mark=CalendarVision.marker(image,c,screen);if(mark<0){stop("整月標記座標無法確認");return;}if(mark==1)found.add(n);}markedDays.clear();markedDays.addAll(found);markedMonth=month;log("整月有紀錄日期 "+month+" "+markedDays);}
 java.util.SortedSet<Integer> remaining=markedDays.tailSet(day);day=remaining.isEmpty()?month.lengthOfMonth()+1:remaining.first();
 if(day>(month.equals(YearMonth.of(2026,12))?12:month.lengthOfMonth())){if(month.equals(YearMonth.of(2026,11))){stop("指定日期擷取結束：已讀 "+visited.size()+" 筆；未確認日期 "+uncertain+"；未確認底部 "+incompleteDetails);return;}int x=Math.round(screen.left+screen.width()*.350f),y=header.box.centerY();Rect arrow=new Rect(x-8,y-8,x+8,y+8);log("點擊上一月左箭頭 "+arrow+" header="+header.box);if(!visualTap(arrow,screen)){stop("上一月點擊失敗");return;}targetMonth=YearMonth.of(2026,11);state=State.PREVIOUS;delay(1500);return;}
 CalendarVision.Item cell=CalendarVision.gridDay(items,header,screen,month,day);if(cell==null)cell=CalendarVision.day(items,header,screen,day);if(cell==null){waitOrStop("畫面日期無法唯一辨識："+day);return;}if(!visualTap(cell.box,screen)){stop("日期點擊失敗");return;}state=State.ROW;status("畫面辨識讀取 "+month+"/"+day);delay(1500);return;}
 if(state==State.ROW){List<CalendarVision.Item> rows=CalendarVision.rows(items,month,day,screen);String prefix=month.atDay(day).toString();for(CalendarVision.Item row:rows){String d=CalendarPlan.row(row.text,month,day);if(visited.contains(d)||failedRows.contains(d))continue;CalendarVision.Item weight=CalendarVision.weight(items,row,screen);if(weight==null)weight=CalendarVision.card(items,screen);if(weight==null){failedRows.add(d);uncertain++;continue;}if(openVisualRow(d,weight,screen))return;}if(rows.isEmpty()&&!failedRows.contains(prefix)){CalendarVision.Item card=CalendarVision.card(items,screen);if(card!=null&&openVisualRow(prefix,card,screen))return;if(++attempts<3){next=SystemClock.elapsedRealtime()+800;return;}uncertain++;log("無可辨識量測列 "+prefix);}advance();}

 }
 private boolean openVisualRow(String key,CalendarVision.Item item,Rect screen){expected=key;visualRowKey=key;visualDetail=true;log("量測卡片點擊 "+key+" "+item.box);if(!visualTap(item.box,screen)){failedRows.add(key);uncertain++;visualDetail=false;return false;}state=State.DETAIL;scrolls=0;lastPage=null;capturedThisDetail=false;scan.reset();bottomChecks=0;delay(1500);return true;}
 private boolean visualTap(Rect b,Rect screen){if(!screen.contains(b)||b.isEmpty()||!prefs().getBoolean("auto",false))return false;AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null||!PKG.equals(String.valueOf(root.getPackageName())))return false;List<AccessibilityNodeInfo> ns=new ArrayList<>();List<String> ls=new ArrayList<>();walk(root,ns,ls);if(!CalendarPlan.calendar(ls))return false;android.graphics.Path path=new android.graphics.Path();path.moveTo(b.exactCenterX(),b.exactCenterY());return dispatchGesture(new android.accessibilityservice.GestureDescription.Builder().addStroke(new android.accessibilityservice.GestureDescription.StrokeDescription(path,0,90)).build(),null,h);}
 private boolean clickWeight(AccessibilityNodeInfo dateNode,Rect rows,Rect screen){
  for(AccessibilityNodeInfo parent=dateNode;parent!=null;parent=parent.getParent()){
   Rect b=bounds(parent);if(!rows.contains(b)||b.height()>screen.height()/3)break;
   List<AccessibilityNodeInfo> ns=new ArrayList<>();List<String> ls=new ArrayList<>();walk(parent,ns,ls);
   List<AccessibilityNodeInfo> weights=new ArrayList<>();
   for(AccessibilityNodeInfo candidate:ns){String l=label(candidate);Rect cb=bounds(candidate);if(l.matches("[0-9]+(?:\\.[0-9]+)?\\s*kg")&&cb.centerX()<screen.left+screen.width()/3)weights.add(candidate);}
   if(weights.isEmpty()){for(AccessibilityNodeInfo candidate:ns){Rect cb=bounds(candidate);if(!label(candidate).matches("[0-9]+(?:\\.[0-9]+)?")||cb.centerX()>=screen.left+screen.width()/3)continue;for(AccessibilityNodeInfo unit:ns){Rect ub=bounds(unit);if(label(unit).equalsIgnoreCase("kg")&&Math.abs(ub.centerY()-cb.centerY())<Math.max(cb.height(),ub.height())&&ub.left>=cb.right-screen.width()/30&&ub.left-cb.right<screen.width()/8){weights.add(candidate);break;}}}}if(weights.size()==1){AccessibilityNodeInfo weight=weights.get(0);if(click(weight,rows,screen.width(),screen.height()/3)||tapNode(weight,rows)){log("opened row via weight");return true;}}
  }
  return click(dateNode,rows,screen.width(),screen.height()/3);
 }
 private boolean tapNode(AccessibilityNodeInfo n,Rect area){Rect b=bounds(n);if(b.isEmpty()||!area.contains(b)||!prefs().getBoolean("auto",false))return false;AccessibilityNodeInfo active=getRootInActiveWindow();if(active==null||!PKG.equals(String.valueOf(active.getPackageName())))return false;List<AccessibilityNodeInfo> ns=new ArrayList<>();List<String> ls=new ArrayList<>();walk(active,ns,ls);if(!CalendarPlan.calendar(ls))return false;android.graphics.Path path=new android.graphics.Path();path.moveTo(b.exactCenterX(),b.exactCenterY());return dispatchGesture(new android.accessibilityservice.GestureDescription.Builder().addStroke(new android.accessibilityservice.GestureDescription.StrokeDescription(path,0,90)).build(),null,h);}
 private boolean navigateToCalendar(List<AccessibilityNodeInfo> nodes,List<String> lines,Rect screen){
  String target=null;Rect area=new Rect(screen);
  if(lines.contains("Home")){target="八電極體脂秤";area.bottom=screen.top+screen.height()/2;}
  else if(lines.contains("展開查看詳情")||lines.contains("展开查看详情")){target="記錄";area.top=screen.top+(int)(screen.height()*.85);}
  else if(lines.contains("歷史記錄")||lines.contains("历史记录")){target="日曆";area.left=screen.left+(int)(screen.width()*.75);area.bottom=screen.top+screen.height()/8;}
  if(target==null)return false;
  List<AccessibilityNodeInfo> matches=new ArrayList<>();for(AccessibilityNodeInfo n:nodes){String l=label(n);if(area.contains(bounds(n))&&(l.equals(target)||l.equals("日历")&&target.equals("日曆")||l.equals("记录")&&target.equals("記錄")||target.equals("八電極體脂秤")&&l.startsWith(target)))matches.add(n);}
  if(matches.size()==1&&click(matches.get(0),area,screen.width(),screen.height()/3)){log("navigation click: "+target);return true;}
  if(!target.equals("日曆")||!prefs().getBoolean("auto",false)||!(lines.contains("歷史記錄")||lines.contains("历史记录"))||CalendarPlan.calendar(lines))return false;
  AccessibilityNodeInfo active=getRootInActiveWindow();if(active==null||!PKG.equals(String.valueOf(active.getPackageName()))||!bounds(active).equals(screen))return false;
  List<AccessibilityNodeInfo> freshNodes=new ArrayList<>();List<String> freshLines=new ArrayList<>();walk(active,freshNodes,freshLines);
  if(!(freshLines.contains("歷史記錄")||freshLines.contains("历史记录"))||CalendarPlan.calendar(freshLines))return false;
  if(++attempts>3){stop("日曆圖示點擊三次仍未確認進入日曆");return false;}
  Rect title=null;
  for(AccessibilityNodeInfo n:freshNodes){String l=label(n);Rect b=bounds(n);if((l.equals("歷史記錄")||l.equals("历史记录"))&&screen.contains(b)&&b.width()<screen.width()*.8&&b.height()<screen.height()*.12){if(title==null||b.top<title.top)title=b;}}
  if(title==null){stop("找不到歷史記錄標題座標");return false;}
  float x=screen.left+screen.width()*.938f,y=title.exactCenterY()-screen.width()*.004f;
  for(AccessibilityNodeInfo n:freshNodes){Rect b=bounds(n);if(n.isEnabled()&&n.isClickable()&&screen.contains(b)&&b.width()<screen.width()*.22&&b.height()<screen.width()*.22&&b.contains((int)x,(int)y)){if(n.performAction(AccessibilityNodeInfo.ACTION_CLICK)){log("calendar header node click "+b);return true;}}}
  if(!screen.contains((int)x,(int)y)){stop("日曆座標超出視窗");return false;}
  log("calendar anchor title="+title+" root="+screen+" tap="+x+","+y);
  android.graphics.Path tap=new android.graphics.Path();tap.moveTo(x,y);
  android.accessibilityservice.GestureDescription g=new android.accessibilityservice.GestureDescription.Builder().addStroke(new android.accessibilityservice.GestureDescription.StrokeDescription(tap,0,90)).build();
  log("calendar coordinate tap attempt="+attempts);
  return dispatchGesture(g,new GestureResultCallback(){@Override public void onCompleted(android.accessibilityservice.GestureDescription ignored){log("calendar tap completed");}@Override public void onCancelled(android.accessibilityservice.GestureDescription ignored){log("calendar tap cancelled");}},h);
 }
 private void finishDetail(String reason){Store.markDetail(this,expected,reason,scan.pages());if(!reason.equals("end_candidate"))incompleteDetails++;if(!capturedThisDetail){stop("詳細頁沒有可讀數值："+expected);return;}visited.add(expected);if(!performGlobalAction(GLOBAL_ACTION_BACK)){stop("無法返回日曆");return;}state=State.RETURN;delay(1100);}
}
