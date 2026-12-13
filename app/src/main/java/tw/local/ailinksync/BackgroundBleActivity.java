package tw.local.ailinksync;
import android.app.*;import android.os.*;import android.content.*;import android.bluetooth.*;import android.widget.*;
public class BackgroundBleActivity extends Activity {
 EditText mac;TextView status;Handler ui=new Handler(Looper.getMainLooper());
 Runnable refresh=new Runnable(){public void run(){status.setText(getSharedPreferences("ble_background",0).getString("status","未啟動"));ui.postDelayed(this,1000);}};
 public void onCreate(Bundle b){super.onCreate(b);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,32,24,24);setContentView(l);mac=new EditText(this);mac.setHint("體脂秤 MAC");mac.setText(getSharedPreferences("ble_background",0).getString("mac",""));l.addView(mac);Button start=new Button(this);start.setText("啟用背景量測（診斷）");start.setOnClickListener(v->start());l.addView(start);Button stop=new Button(this);stop.setText("停止背景監聽");stop.setOnClickListener(v->{stopService(new Intent(this,BackgroundBleService.class));getSharedPreferences("ble_background",0).edit().putString("status","已停止").apply();});l.addView(stop);Button export=new Button(this);export.setText("匯出本機量測");export.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/plain");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"ailink-measurements.txt");startActivityForResult(i,93);});l.addView(export);status=new TextView(this);l.addView(status);}
 protected void onResume(){super.onResume();ui.post(refresh);}protected void onPause(){ui.removeCallbacks(refresh);super.onPause();}
 void start(){String address=mac.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);if(!BluetoothAdapter.checkBluetoothAddress(address)){status.setText("MAC 無效");return;}if(Build.VERSION.SDK_INT>=31&&checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=0){requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},91);return;}if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},92);return;}getSharedPreferences("ble_background",0).edit().putString("mac",address).apply();try{startForegroundService(new Intent(this,BackgroundBleService.class).putExtra("mac",address));}catch(Exception e){status.setText("啟動失敗："+e.getClass().getSimpleName());}}

 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=93||result!=RESULT_OK||data==null||data.getData()==null)return;
  android.net.Uri uri=data.getData();
  new Thread(()->{
   try(java.io.OutputStream out=getContentResolver().openOutputStream(uri)){
    if(out==null)throw new java.io.IOException("no destination");
    MeasurementJournal.export(getFilesDir(),out);
    runOnUiThread(()->Toast.makeText(this,"已匯出量測",Toast.LENGTH_SHORT).show());
   }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"匯出失敗",Toast.LENGTH_SHORT).show());}
  },"measurement-export").start();
 }
}
