package local.selectpgp;

import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

public final class Pad extends Activity {
    private EditText input;
    private Button copy;
    private String cipher;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        int p=(int)(22*getResources().getDisplayMetrics().density);
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p,p,p,p);
        box.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(p,p+i.getSystemWindowInsetTop(),p,p+i.getSystemWindowInsetBottom());
            return i;
        });
        TextView title=new TextView(this);
        title.setText("选文加密");
        title.setTextColor(0xff075958);
        title.setTextSize(28);
        box.addView(title);
        TextView note=new TextView(this);
        note.setText("\n在输入框选中文字，点「加密」或在 ⋮ 中查找。需要先在 OpenKeychain 中准备好收件人公钥和自己的签名私钥。\n\n没有菜单时，可在下方输入并加密全文。\n");
        note.setTextSize(16);
        box.addView(note);
        input=new EditText(this);
        input.setHint("在此输入文字");
        input.setGravity(Gravity.TOP);
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        box.addView(input,new LinearLayout.LayoutParams(-1,0,1));
        Button start=new Button(this);
        start.setText("加密全文");
        start.setOnClickListener(v->{
            if(input.length()<1 || input.length()>32000) {input.setError("请输入 1 至 32000 个字符");return;}
            startActivityForResult(new Intent(this,Encrypt.class).setAction(Intent.ACTION_PROCESS_TEXT)
                .setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT,input.getText().toString())
                .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,false),7);
        });
        box.addView(start);
        copy=new Button(this);
        copy.setText("复制密文");
        copy.setEnabled(false);
        copy.setOnClickListener(v->{
            if(cipher!=null) getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("PGP",cipher));
        });
        input.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(android.text.Editable e){copy.setEnabled(cipher!=null && cipher.contentEquals(e));}
        });
        box.addView(copy);
        setContentView(box);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==7 && result==RESULT_OK && data!=null) {
            cipher=data.getStringExtra(Intent.EXTRA_PROCESS_TEXT);
            if(cipher!=null) input.setText(cipher);
        }
    }
}
