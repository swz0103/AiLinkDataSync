package tw.local.ailinksync;
import android.app.*;import android.os.*;import android.content.*;import android.bluetooth.*;import java.util.*;
public class BackgroundBleService extends Service {
 private BluetoothGatt gatt;private final Handler ui=new Handler(Looper.getMainLooper());private String mac;private boolean running;private int count;
 private static final UUID SERVICE=UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb"),RX=UUID.fromString("0000ffe2-0000-1000-8000-00805f9b34fb"),CCC=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
 void status(String s){getSharedPreferences("ble_background",0).edit().putString("status",s).apply();}
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int flags,int id){if(i==null){stopSelf();return START_NOT_STICKY;}if("stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("ble_watch","體脂秤背景監聽",NotificationManager.IMPORTANCE_LOW));PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,BackgroundBleService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);startForeground(73,new Notification.Builder(this,"ble_watch").setSmallIcon(android.R.drawable.stat_sys_data_bluetooth).setContentTitle("體脂秤背景診斷").setContentText("只監聽封包，不寫入健康資料").addAction(new Notification.Action.Builder(null,"停止",stop).build()).setOngoing(true).build());running=true;mac=i.getStringExtra("mac");ui.removeCallbacksAndMessages(null);close();connect();return START_NOT_STICKY;}
 void close(){BluetoothGatt old=gatt;gatt=null;if(old!=null)try{old.close();}catch(Exception ignored){}}
 void connect(){if(!running)return;try{BluetoothManager m=getSystemService(BluetoothManager.class);BluetoothAdapter a=m==null?null:m.getAdapter();if(a==null||!a.isEnabled()){status("等待藍牙開啟");ui.postDelayed(this::connect,30000);return;}status("等待體脂秤喚醒");gatt=a.getRemoteDevice(mac).connectGatt(this,true,callback,BluetoothDevice.TRANSPORT_LE);if(gatt==null)throw new IllegalStateException();}catch(Exception e){status("連線失敗："+e.getClass().getSimpleName());ui.postDelayed(this::connect,30000);}}
 final BluetoothGattCallback callback=new BluetoothGattCallback(){
 public void onConnectionStateChange(BluetoothGatt g,int s,int state){ui.post(()->{if(!running||g!=gatt)return;try{if(s==0&&state==BluetoothProfile.STATE_CONNECTED){status("已連線，探索服務");if(!g.discoverServices())retry(g);}else if(state==BluetoothProfile.STATE_DISCONNECTED||s!=0)retry(g);}catch(Exception e){retry(g);}});}
 public void onServicesDiscovered(BluetoothGatt g,int s){ui.post(()->{if(!running||g!=gatt)return;try{BluetoothGattService svc=g.getService(SERVICE);BluetoothGattCharacteristic c=svc==null?null:svc.getCharacteristic(RX);BluetoothGattDescriptor d=c==null?null:c.getDescriptor(CCC);if(s!=0||d==null||!g.setCharacteristicNotification(c,true)){retry(g);return;}d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);if(!g.writeDescriptor(d))retry(g);}catch(Exception e){retry(g);}});}
 public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int s){ui.post(()->{if(!running||g!=gatt)return;if(s==0)status("背景監聽中");else retry(g);});}
 public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] v){receive(g,v);}
 public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){if(Build.VERSION.SDK_INT<33)receive(g,c.getValue());}
 };
 void receive(BluetoothGatt g,byte[] v){String desc=BleFrame.describe(v);ui.post(()->{if(running&&g==gatt)status("已接收 "+(++count)+" 個封包\n"+desc);});}
 void retry(BluetoothGatt g){if(g!=gatt)return;close();status("已斷線，等待重新連線");ui.postDelayed(this::connect,15000);}
 public void onDestroy(){running=false;ui.removeCallbacksAndMessages(null);close();status("已停止");super.onDestroy();}
}
