package tw.local.ailinksync;
import android.app.Activity;import android.os.Bundle;import android.widget.TextView;
public class PrivacyActivity extends Activity {
 @Override public void onCreate(Bundle b){super.onCreate(b);TextView t=new TextView(this);t.setPadding(32,64,32,32);t.setText("資料使用說明\n\n本工具僅在使用者操作下讀取 AiLink 可見的歷史紀錄，副本保存在本機。沒有網路權限。Health Connect 權限僅用於使用者確認後寫入體重、體脂率、骨重、水分重量、基礎代謝率及計算的去脂體重，不讀取其他健康紀錄。可以在系統設定撤銷權限，並在本工具清除副本。已匯入 Health Connect 的紀錄需在該系統另行管理。匯出的檔案由使用者保管。\n\n請僅擷取本人資料。");setContentView(t);}
}
