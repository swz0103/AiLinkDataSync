package tw.local.ailinksync;

import android.app.*;
import android.os.*;
import android.content.*;
import android.bluetooth.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.concurrent.*;

public class BackgroundBleService extends Service {
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic control,rx;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final BackgroundCapture capture=new BackgroundCapture();
    private final ArrayDeque<BluetoothGattCharacteristic> subscriptions=new ArrayDeque<>();
    private BluetoothGattDescriptor pendingDescriptor;
    private final ExecutorService storage=Executors.newSingleThreadExecutor();
    private String mac;
    private boolean running;
    private int count,saved;
    private long connectionGeneration;
    private static UUID uuid(String shortId){return UUID.fromString("0000"+shortId+"-0000-1000-8000-00805f9b34fb");}
    private static final UUID SERVICE=uuid("ffe0"),RX=uuid("ffe2"),CONTROL=uuid("ffe3"),
        CCC=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private void status(String s){getSharedPreferences("ble_background",0).edit().putString("status",s).apply();}
    public IBinder onBind(Intent i){return null;}
    public int onStartCommand(Intent i,int flags,int id){
        if(i==null||"stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        String address=i.getStringExtra("mac");
        if(address==null||!BluetoothAdapter.checkBluetoothAddress(address)){stopSelf();return START_NOT_STICKY;}
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("ble_watch","體脂秤背景監聽",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,BackgroundBleService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(73,new Notification.Builder(this,"ble_watch")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth).setContentTitle("體脂秤背景量測診斷")
            .setContentText("保存原始量測至本機，不寫入健康資料")
            .addAction(new Notification.Action.Builder(null,"停止",stop).build()).setOngoing(true).build());
        running=true;mac=address;count=0;saved=0;
        try{saved=MeasurementJournal.count(getFilesDir());}catch(IOException e){status("無法讀取量測記錄");}
        ui.removeCallbacksAndMessages(null);close();connect();return START_NOT_STICKY;
    }
    private void close(){
        connectionGeneration++;capture.reset();subscriptions.clear();pendingDescriptor=null;control=null;rx=null;
        BluetoothGatt old=gatt;gatt=null;
        if(old!=null)try{old.close();}catch(Exception ignored){}
    }
    private void connect(){
        if(!running||gatt!=null)return;
        try{
            BluetoothManager m=getSystemService(BluetoothManager.class);BluetoothAdapter a=m==null?null:m.getAdapter();
            if(a==null||!a.isEnabled()){status("等待藍牙開啟");ui.postDelayed(this::connect,30000);return;}
            status("等待體脂秤喚醒");
            gatt=a.getRemoteDevice(mac).connectGatt(this,true,callback,BluetoothDevice.TRANSPORT_LE);
            if(gatt==null)throw new IllegalStateException();
        }catch(Exception e){close();status("連線失敗："+e.getClass().getSimpleName());ui.postDelayed(this::connect,30000);}
    }
    private boolean current(BluetoothGatt g){return running&&g==gatt;}
    private final BluetoothGattCallback callback=new BluetoothGattCallback(){
        public void onConnectionStateChange(BluetoothGatt g,int s,int state){ui.post(()->{
            if(!current(g))return;
            try{
                if(s==0&&state==BluetoothProfile.STATE_CONNECTED){
                    status("已連線，探索服務");
                    long token=connectionGeneration;
                    ui.postDelayed(()->{if(current(g)&&token==connectionGeneration&&!capture.ready())retry(g);},20000);
                    if(!g.discoverServices())retry(g);
                }else if(state==BluetoothProfile.STATE_DISCONNECTED||s!=0)retry(g);
            }catch(Exception e){retry(g);}
        });}
        public void onServicesDiscovered(BluetoothGatt g,int s){ui.post(()->{
            if(!current(g))return;
            try{
                BluetoothGattService svc=g.getService(SERVICE);
                rx=svc==null?null:svc.getCharacteristic(RX);
                control=svc==null?null:svc.getCharacteristic(CONTROL);
                if(s!=0||rx==null||control==null){retry(g);return;}
                subscriptions.clear();subscriptions.add(rx);subscriptions.add(control);subscribe(g);
            }catch(Exception e){retry(g);}
        });}
        public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int s){ui.post(()->{
            if(!current(g)||d!=pendingDescriptor)return;
            pendingDescriptor=null;
            if(s==0)subscribe(g);else retry(g);
        });}
        public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int s){ui.post(()->{
            if(!current(g)||c!=control)return;
            if(s!=0){retry(g);return;}
            byte[] next=capture.written(true);
            if(next!=null)send(g,next);else if(capture.ready())status("背景握手完成，等待量測");
        });}
        public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] v){receive(g,c,v);}
        public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){if(Build.VERSION.SDK_INT<33)receive(g,c,c.getValue());}
    };
    private void subscribe(BluetoothGatt g){
        if(!current(g)||pendingDescriptor!=null)return;
        try{
            if(subscriptions.isEmpty()){
                if(capture.started())return;
                byte[] nonce=new byte[16];new SecureRandom().nextBytes(nonce);
                status("背景握手中");send(g,capture.start(nonce));return;
            }
            BluetoothGattCharacteristic c=subscriptions.remove();
            BluetoothGattDescriptor d=c.getDescriptor(CCC);
            int props=c.getProperties();
            if(d==null||(props&(BluetoothGattCharacteristic.PROPERTY_NOTIFY|BluetoothGattCharacteristic.PROPERTY_INDICATE))==0
                ||!g.setCharacteristicNotification(c,true)){retry(g);return;}
            byte[] value=(props&BluetoothGattCharacteristic.PROPERTY_NOTIFY)!=0?
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE:BluetoothGattDescriptor.ENABLE_INDICATION_VALUE;
            pendingDescriptor=d;
            boolean ok;
            if(Build.VERSION.SDK_INT>=33)ok=g.writeDescriptor(d,value)==BluetoothStatusCodes.SUCCESS;
            else{d.setValue(value);ok=g.writeDescriptor(d);}
            if(!ok)retry(g);
        }catch(Exception e){retry(g);}
    }
    private void send(BluetoothGatt g,byte[] data){
        if(!current(g))return;
        try{
            boolean ok;
            if(Build.VERSION.SDK_INT>=33)ok=g.writeCharacteristic(control,data,BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)==BluetoothStatusCodes.SUCCESS;
            else{control.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);control.setValue(data);ok=g.writeCharacteristic(control);}
            if(!ok)retry(g);
        }catch(Exception e){retry(g);}
    }
    private void receive(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] v){
        byte[] data=v==null?null:v.clone();
        ui.post(()->{
            if(!current(g)||data==null)return;
            try{
                if(c==control&&data.length==20&&(data[0]&255)==0xa6&&data[1]==17&&(data[2]==35||data[2]==36)){
                    if(!capture.started())return;
                    byte[] reply=capture.control(data);
                    if(capture.failed()){retry(g);return;}
                    if(reply!=null)send(g,reply);
                    else if(capture.ready())status("背景握手完成，等待量測");
                }else if(c==rx&&capture.ready()){
                    String complete=capture.data(data,mac);count++;
                    if(complete!=null)save(complete);
                    else status("背景量測監聽中：已接收 "+count+" 個有效封包，已保存 "+saved+" 筆");
                }
            }catch(Exception e){
                if(c==control)retry(g);
                else status("背景量測：略過無效封包");
            }
        });
    }
    private void save(String value){
        final long token=connectionGeneration;
        final java.time.Instant capturedAt=java.time.Instant.now();
        storage.execute(()->{
            try{
                MeasurementJournal.append(getFilesDir(),capturedAt,"background",value);
                int total=MeasurementJournal.count(getFilesDir());
                ui.post(()->{if(running){saved=total;if(token==connectionGeneration)status("完整量測已保存至本機："+saved+" 筆");}});
            }catch(IOException|RuntimeException e){ui.post(()->{if(running&&token==connectionGeneration)status("量測保存失敗："+e.getClass().getSimpleName());});}
        });
    }
    private void retry(BluetoothGatt g){
        if(!current(g))return;
        close();status("已斷線，等待重新連線");ui.postDelayed(this::connect,15000);
    }
    public void onDestroy(){
        running=false;ui.removeCallbacksAndMessages(null);close();storage.shutdown();status("已停止");super.onDestroy();
    }
}
