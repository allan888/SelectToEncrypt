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

public class Encrypt extends Activity implements ServiceConnection {
    private final boolean decrypt = this instanceof Decrypt;
    private boolean readOnly;
    static final String PROVIDER = "org.sufficientlysecure.keychain";
    private String plain;
    private long[] recipients;
    private long signer;
    private OpenPgpApi api;
    private boolean bound, stopped, waiting;
    private TextView status;
    private String step = ACTION_GET_KEY_IDS;
    private int calls;
    private CryptoIme.Job keyboard;
    protected final String destination() {
        return keyboard==null ? getCallingPackage() : keyboard.draft.pkg;
    }
    protected final void deliver(String output) {
        if (keyboard==null) setResult(RESULT_OK,new Intent().putExtra(Intent.EXTRA_PROCESS_TEXT,output));
        else keyboard.complete(this,output);
        finish();
    }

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
        if (this instanceof CryptoIme.Sign || this instanceof CryptoIme.Read) {
            keyboard=CryptoIme.claim(getIntent(),decrypt);
            if (keyboard==null) { fail("输入法请求已过期，请重新操作"); return; }
            processText(keyboard.draft.selected(),false);
            return;
        }
        if (this instanceof ClipboardDecrypt) {
            status.setText("正在读取剪贴板密文…");
            return;
        }
        try {
            Intent i = getIntent();
            if (!Intent.ACTION_PROCESS_TEXT.equals(i.getAction())) {
                finish(); return;
            }
            readOnly = getCallingPackage()==null || i.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,true);
            if (!decrypt && readOnly) {
                fail("只读选区无法替换，请在可编辑输入框中操作"); return;
            }
            processText(i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT),readOnly);
        } catch (RuntimeException e) { fail("无法读取选区"); }
    }

    protected final void processText(CharSequence text,boolean previewOnly) {
        readOnly=previewOnly;
        try {
            if (text==null || text.length()==0 || text.length()>(decrypt ? 160000 : 32000)) {
                fail(decrypt ? "请选择完整密文，最多 16 万字符" : "请选择 1 至 32000 个字符"); return;
            }
            plain = text.toString();
            if (decrypt) {
                plain = plain.trim();
                if (!MessageText.complete(plain)) {
                    fail("请仅选中一段完整的 PGP 密文，包含首尾标记"); return;
                }
                step = ACTION_DECRYPT_VERIFY;
            }
            bound = bindService(new Intent(SERVICE_INTENT_2).setPackage(PROVIDER),this,BIND_AUTO_CREATE);
            if (!bound) fail("无法连接 OpenKeychain，请先打开它并保留后台，再重试");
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
        if (++calls>16 || api==null) { fail("请重新开始操作"); return; }
        boolean enc = ACTION_SIGN_AND_ENCRYPT.equals(step);
        request.setAction(step);
        if (enc) request.putExtra(EXTRA_KEY_IDS,recipients).putExtra(EXTRA_SIGN_KEY_ID,signer)
                .putExtra(EXTRA_REQUEST_ASCII_ARMOR,true);
        status.setText(decrypt ? "正在解密并验证签名…" : enc ? "正在签名并加密…" : "正在打开密钥选择器…");
        String input = enc || decrypt ? plain : null;
        new Thread(() -> {
            try {
                MessageText out = input!=null ? new MessageText() : null;
                ByteArrayInputStream in = input!=null ? new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)) : null;
                Intent result = api.executeApi(request,in,out);
                String output = out!=null && result.getIntExtra(RESULT_CODE,0)==RESULT_CODE_SUCCESS
                        ? out.decode() : null;
                runOnUiThread(() -> handle(result,output));
            } catch (java.nio.charset.CharacterCodingException e) {
                runOnUiThread(() -> fail("仅支持 UTF-8 文本"));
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
                fail(decrypt ? "解密失败，请检查密文、对应私钥和授权" : "操作失败，请检查 OpenKeychain 授权和密钥有效性");
            } else if (decrypt) {
                ((Decrypt)this).preview(result,armor,readOnly);
            } else if (ACTION_GET_KEY_IDS.equals(step)) {
                recipients=result.getLongArrayExtra(RESULT_KEY_IDS);
                if (recipients==null || recipients.length==0) { fail("未选择收件人"); return; }
                step=ACTION_GET_SIGN_KEY_ID;
                execute(new Intent(step));
            } else if (ACTION_GET_SIGN_KEY_ID.equals(step)) {
                signer=result.getLongExtra(RESULT_SIGN_KEY_ID,0);
                if (signer==0) { fail("未选择签名密钥"); return; }
                confirm();
            } else if (armor!=null && MessageText.complete(armor.trim())) {
                deliver(armor.trim());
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
        StringBuilder info=new StringBuilder("返回应用  ").append(destination())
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
    protected final void fail(String msg) {
        if (done()) return;
        stopped=true;
        Toast.makeText(this,msg,Toast.LENGTH_LONG).show();
        finish();
    }
    @Override protected void onDestroy() {
        stopped=true;
        plain=null;
        if (keyboard!=null) keyboard.closed();
        if (bound) unbindService(this);
        super.onDestroy();
    }
}
