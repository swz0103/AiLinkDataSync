package tw.local.ailinksync;
import android.app.Activity;
import android.os.*;
import android.content.pm.PackageManager;
import android.health.connect.*;
import android.health.connect.datatypes.WeightRecord;
import android.health.connect.datatypes.DataOrigin;
import android.widget.*;
import java.time.*;
public class RecentWeightActivity extends Activity {
 private static final String PERM="android.permission.health.READ_WEIGHT";
 private TextView status;
 @Override public void onCreate(Bundle b){super.onCreate(b);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,32,24,24);ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);status=new TextView(this);status.setText("只讀取最近七天官方 AiLink 來源的體重，不會寫入或自動操作其他 App。");Button read=new Button(this);read.setText("檢查近期體重");read.setOnClickListener(v->read());l.addView(read);l.addView(status);}
 private void read(){if(Build.VERSION.SDK_INT<34){status.setText("需要 Android 14 以上");return;}if(checkSelfPermission(PERM)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{PERM},82);return;}try{HealthConnectManager m=getSystemService(HealthConnectManager.class);if(m==null){status.setText("Health Connect 不可用");return;}Instant now=Instant.now();ReadRecordsRequestUsingFilters<WeightRecord> req=new ReadRecordsRequestUsingFilters.Builder<>(WeightRecord.class).setTimeRangeFilter(new TimeInstantRangeFilter.Builder().setStartTime(now.minusSeconds(7*86400)).setEndTime(now).build()).addDataOrigins(new DataOrigin.Builder().setPackageName("com.pingwang.elink").build()).setPageSize(100).setAscending(false).build();status.setText("讀取中");m.readRecords(req,getMainExecutor(),new OutcomeReceiver<ReadRecordsResponse<WeightRecord>,HealthConnectException>(){public void onResult(ReadRecordsResponse<WeightRecord> r){StringBuilder s=new StringBuilder("官方來源近期體重（最多100筆）\n");for(WeightRecord w:r.getRecords())s.append(w.getTime().atZone(ImportPlan.ZONE)).append("  ").append(w.getWeight().getInGrams()/1000).append(" kg\n");if(r.getRecords().isEmpty())s.append("沒有符合來源的紀錄");status.setText(s.toString());}public void onError(HealthConnectException e){status.setText("讀取失敗："+e.getErrorCode());}});}catch(Exception e){status.setText("讀取失敗："+e.getClass().getSimpleName());}}
}
