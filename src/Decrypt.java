package local.selectpgp;

import android.content.Intent;
import android.widget.*;
import org.openintents.openpgp.OpenPgpDecryptionResult;
import org.openintents.openpgp.OpenPgpSignatureResult;
import static org.openintents.openpgp.OpenPgpSignatureResult.*;
import static org.openintents.openpgp.util.OpenPgpApi.*;

public final class Decrypt extends Encrypt {
    void preview(Intent result,String text,boolean readOnly) {
        OpenPgpDecryptionResult dec=result.getParcelableExtra(RESULT_DECRYPTION);
        if (dec==null || dec.getResult()!=OpenPgpDecryptionResult.RESULT_ENCRYPTED
                || result.hasExtra(RESULT_INSECURE_DETAIL_INTENT)) {
            fail("未通过安全检查，请在 OpenKeychain 中查看详情"); return;
        }
        if (text==null || text.isEmpty() || text.indexOf(0)>=0) {
            fail("明文为空、过长或含二进制数据"); return;
        }
        OpenPgpSignatureResult sig=result.getParcelableExtra(RESULT_SIGNATURE);
        String verification;
        switch (sig==null ? RESULT_NO_SIGNATURE : sig.getResult()) {
            case RESULT_VALID_KEY_CONFIRMED:
                verification=String.format("签名有效 · 已确认密钥 %016X",sig.getKeyId()); break;
            case RESULT_VALID_KEY_UNCONFIRMED:
                verification=String.format("签名有效 · 密钥身份未确认 %016X",sig.getKeyId()); break;
            case RESULT_KEY_MISSING:
                verification="缺少签名公钥，无法验证发送者"; break;
            case RESULT_NO_SIGNATURE:
                verification="消息未签名，无法验证发送者"; break;
            default:
                fail("签名或密钥无效，请在 OpenKeychain 中检查"); return;
        }
        int p=(int)(16*getResources().getDisplayMetrics().density);
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p,p,p,p);
        TextView header=new TextView(this);
        header.setText("解密结果\n"+verification);
        header.setTextSize(15);
        header.setTextColor(sig!=null && sig.getResult()==RESULT_VALID_KEY_CONFIRMED ? 0xff075958 : 0xff914500);
        box.addView(header);
        ScrollView scroll=new ScrollView(this);
        TextView body=new TextView(this);
        body.setTextSize(18);
        body.setTextColor(0xff192828);
        body.setPadding(0,p,0,p);
        body.setText(text);
        scroll.addView(body);
        box.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if (!readOnly) {
            TextView warning=new TextView(this);
            warning.setText("替换后，以下应用将收到明文\n"+getCallingPackage());
            box.addView(warning);
            Button replace=new Button(this);
            replace.setText("用明文替换选区");
            replace.setFilterTouchesWhenObscured(true);
            replace.setEnabled(false);
            replace.postDelayed(() -> replace.setEnabled(true),500);
            replace.setOnClickListener(v -> {
                setResult(RESULT_OK,new Intent().putExtra(Intent.EXTRA_PROCESS_TEXT,text));
                finish();
            });
            box.addView(replace);
        }
        Button close=new Button(this);
        close.setText("关闭");
        close.setOnClickListener(v -> finish());
        box.addView(close);
        setContentView(box);
        getWindow().setLayout((int)(getResources().getDisplayMetrics().widthPixels*0.93),
                (int)(getResources().getDisplayMetrics().heightPixels*0.78));
    }
}
