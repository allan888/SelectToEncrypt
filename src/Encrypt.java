package local.selectpgp;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.openintents.openpgp.IOpenPgpService2;
import org.openintents.openpgp.util.OpenPgpApi;
import static org.openintents.openpgp.util.OpenPgpApi.*;

public final class Encrypt extends Activity implements ServiceConnection {
    static final String PROVIDER = "org.sufficientlysecure.keychain";
    private String plain;
    private long[] recipients;
    private long signer;
    private OpenPgpApi api;
    private boolean bound, stopped, waiting;
    private TextView status;
    private String step = ACTION_GET_KEY_IDS;
    private int calls;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setResult(RESULT_CANCELED);
        status = new TextView(this);
        status.setPadding(48,48,48,48);
        status.setText("正在连接 OpenKeychain…");
        setContentView(status);
        setFinishOnTouchOutside(false);
        if (state != null) { fail("操作已中断，请重新选择文字"); return; }
        try {
            Intent i = getIntent();
            if (!Intent.ACTION_PROCESS_TEXT.equals(i.getAction()) || getCallingPackage()==null) {
                finish(); return;
            }
            if (i.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,true)) {
                fail("只读选区无法替换，请在可编辑输入框中操作"); return;
            }
            CharSequence text = i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
            if (text==null || text.length()==0 || text.length()>32000) {
                fail("请选择 1 至 32000 个字符"); return;
            }
            plain = text.toString();
            bound = bindService(new Intent(SERVICE_INTENT_2).setPackage(PROVIDER),this,BIND_AUTO_CREATE);
            if (!bound) fail("请先安装并启用 OpenKeychain");
        } catch (RuntimeException e) { fail("无法读取选区或连接 OpenKeychain"); }
    }

    public void onServiceConnected(ComponentName name, IBinder service) {
        if (done() || api!=null) return;
        api = new OpenPgpApi(getApplicationContext(),IOpenPgpService2.Stub.asInterface(service));
        execute(new Intent(step));
    }
    public void onServiceDisconnected(ComponentName n) { fail("OpenKeychain 连接中断"); }
    public void onNullBinding(ComponentName n) { onServiceDisconnected(n); }
    public void onBindingDied(ComponentName n) { onServiceDisconnected(n); }

    private void execute(Intent request) {
        if (done()) return;
        if (++calls>16 || api==null) { fail("请重新开始加密"); return; }
        boolean enc = ACTION_SIGN_AND_ENCRYPT.equals(step);
        request.setAction(step);
        if (enc) request.putExtra(EXTRA_KEY_IDS,recipients).putExtra(EXTRA_SIGN_KEY_ID,signer)
                .putExtra(EXTRA_REQUEST_ASCII_ARMOR,true);
        status.setText(enc ? "正在签名并加密…" : "正在打开密钥选择器…");
        String input = enc ? plain : null;
        new Thread(() -> {
            try {
                ByteArrayOutputStream out = enc ? new ByteArrayOutputStream() : null;
                ByteArrayInputStream in = enc ? new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)) : null;
                Intent result = api.executeApi(request,in,out);
                String armor = enc ? out.toString("US-ASCII").trim() : null;
                runOnUiThread(() -> handle(result,armor));
            } catch (Exception e) { runOnUiThread(() -> fail("OpenKeychain 调用失败")); }
        }).start();
    }

    private void handle(Intent result,String armor) {
        if (done()) return;
        try {
            int code = result.getIntExtra(RESULT_CODE,0);
            if (code==RESULT_CODE_USER_INTERACTION_REQUIRED) {
                PendingIntent ui = result.getParcelableExtra(RESULT_INTENT);
                if (ui==null || !PROVIDER.equals(ui.getCreatorPackage())) {
                    fail("无法验证密钥选择窗口"); return;
                }
                waiting=true;
                startIntentSenderForResult(ui.getIntentSender(),5,null,0,0,0);
            } else if (code!=RESULT_CODE_SUCCESS) {
                fail("操作失败，请检查 OpenKeychain 授权和密钥有效性");
            } else if (ACTION_GET_KEY_IDS.equals(step)) {
                recipients=result.getLongArrayExtra(RESULT_KEY_IDS);
                if (recipients==null || recipients.length==0) { fail("未选择收件人"); return; }
                step=ACTION_GET_SIGN_KEY_ID;
                execute(new Intent(step));
            } else if (ACTION_GET_SIGN_KEY_ID.equals(step)) {
                signer=result.getLongExtra(RESULT_SIGN_KEY_ID,0);
                if (signer==0) { fail("未选择签名密钥"); return; }
                confirm();
            } else if (armor!=null && armor.startsWith("-----BEGIN PGP MESSAGE-----")
                    && armor.endsWith("-----END PGP MESSAGE-----")) {
                setResult(RESULT_OK,new Intent().putExtra(Intent.EXTRA_PROCESS_TEXT,armor));
                finish();
            } else fail("未收到完整的 PGP 密文");
        } catch (Exception e) { fail("无法处理 OpenKeychain 返回的结果"); }
    }

    private void confirm() {
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*getResources().getDisplayMetrics().density);
        panel.setPadding(pad,pad,pad,pad);
        ScrollView scroll=new ScrollView(this);
        TextView body=new TextView(this);
        StringBuilder info=new StringBuilder("返回应用  ").append(getCallingPackage())
            .append(String.format("\n签名密钥  %016X\n收件人密钥",signer));
        for(long id:recipients) info.append(String.format("\n%016X",id));
        body.setText(info.append("\n\n待签名原文\n\n").append(plain));
        body.setTextSize(16);
        scroll.addView(body);
        panel.addView(scroll,-1,Math.min(getResources().getDisplayMetrics().heightPixels/2,18*pad));
        Button ok=new Button(this);
        ok.setText("签名并加密");
        ok.setFilterTouchesWhenObscured(true);
        ok.setOnClickListener(v -> {
            ok.setEnabled(false);
            setContentView(status);
            step=ACTION_SIGN_AND_ENCRYPT;
            execute(new Intent(step));
        });
        panel.addView(ok);
        Button cancel=new Button(this);
        cancel.setText("取消");
        cancel.setOnClickListener(v -> finish());
        panel.addView(cancel);
        setContentView(panel);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        if (request!=5 || !waiting || done()) return;
        waiting=false;
        if (result!=RESULT_OK || data==null) { finish(); return; }
        execute(data);
    }
    private boolean done() { return stopped || isFinishing() || isDestroyed(); }
    private void fail(String msg) {
        if (done()) return;
        stopped=true;
        Toast.makeText(this,msg,Toast.LENGTH_LONG).show();
        finish();
    }
    @Override protected void onDestroy() {
        stopped=true;
        plain=null;
        if (bound) unbindService(this);
        super.onDestroy();
    }
}
