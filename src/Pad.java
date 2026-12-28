package local.selectpgp;

import android.app.Activity;
import android.app.StatusBarManager;
import android.graphics.drawable.Icon;
import android.content.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

public final class Pad extends Activity {
    private EditText input;
    private Button copy;
    private String cipher;
    private Updater updater;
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
        LinearLayout top=new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if (android.os.Build.VERSION.SDK_INT>=33) {
            Button add=new Button(this);
            add.setText("添加解密磁贴");
            add.setOnClickListener(v -> requestTile());
            top.addView(add);
        }
        box.addView(top);
        TextView note=new TextView(this);
        note.setText("在微信打好字后，切换到「选文加密」键盘。也可以在下方处理全文。");
        note.setTextSize(16);
        box.addView(note);
        Button ime=new Button(this);
        ime.setText("设置加密输入法");
        ime.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
            .setTitle("启用选文加密键盘")
            .setMessage("先在系统输入法设置中启用「选文加密」。在微信打好字后，用系统输入法切换按钮选择它。点「加密」会处理选区，没有选区则处理全文。\n\n只在点击操作及核对替换结果时读取文本。请先用测试文字试用，确认密文完整再发送。")
            .setPositiveButton("去启用",(d,i)->{
                try { startActivity(new Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)); }
                catch(ActivityNotFoundException e) { Toast.makeText(this,"请在系统设置中搜索输入法",Toast.LENGTH_LONG).show(); }
            })
            .setNeutralButton("切换键盘",(d,i)->getSystemService(android.view.inputmethod.InputMethodManager.class).showInputMethodPicker())
            .setNegativeButton("关闭",null).show());
        box.addView(ime);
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
        LinearLayout actions=new LinearLayout(this);
        actions.addView(start,new LinearLayout.LayoutParams(0,-2,1));
        Button decrypt=new Button(this);
        decrypt.setText("解密全文");
        decrypt.setOnClickListener(v -> {
            if(input.length()<1 || input.length()>160000) {input.setError("请输入完整密文，最多 16 万字符");return;}
            startActivityForResult(new Intent(this,Decrypt.class).setAction(Intent.ACTION_PROCESS_TEXT)
                .setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT,input.getText().toString())
                .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,false),8);
        });
        actions.addView(decrypt,new LinearLayout.LayoutParams(0,-2,1));
        box.addView(actions);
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
        LinearLayout bottom=new LinearLayout(this);
        bottom.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        Button update=new Button(this);
        bottom.addView(update,new LinearLayout.LayoutParams(0,-2,1));
        box.addView(bottom);
        updater=new Updater(this,update);
        setContentView(box);
    }
    @Override protected void onResume() {
        super.onResume();
        updater.resume();
    }
    @android.annotation.TargetApi(33)
    private void requestTile() {
        String manual="请下拉快捷设置，点编辑，添加「解密」";
        try {
            int icon=getResources().getIdentifier("unlock","drawable",getPackageName());
            getSystemService(StatusBarManager.class).requestAddTileService(
                new ComponentName(this,DecryptTile.class),"解密",Icon.createWithResource(this,icon),
                getMainExecutor(),result -> {
                    String msg=result==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
                        ? "已添加。复制密文后下拉，点「解密」"
                        : result==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                        ? "「解密」已在快捷设置中" : manual;
                    Toast.makeText(this,msg,Toast.LENGTH_LONG).show();
                });
        } catch (RuntimeException e) {
            Toast.makeText(this,manual,Toast.LENGTH_LONG).show();
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if((request==7 || request==8) && result==RESULT_OK && data!=null) {
            String output=data.getStringExtra(Intent.EXTRA_PROCESS_TEXT);
            cipher=request==7 ? output : null;
            if(output!=null) input.setText(output);
        }
    }
}
