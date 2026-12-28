package local.selectpgp;

import android.content.*;
import android.inputmethodservice.InputMethodService;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;

public final class CryptoIme extends InputMethodService {
    // These two activities are private. No draft or result goes into an Intent.
    public static final class Sign extends Encrypt {}
    public static final class Read extends Decrypt {}

    private static final Handler main=new Handler(Looper.getMainLooper());
    private static Job current;
    private static long sequence;
    private static CryptoIme active;
    private TextView hint;
    private boolean editing;

    static final class Job {
        final Draft draft;
        final boolean decrypt;
        final long id=++sequence;
        final long expires=SystemClock.elapsedRealtime()+180000;
        boolean claimed;
        String output;
        final Runnable timeout=() -> clear(this);
        Job(Draft d,boolean read) { draft=d; decrypt=read; }
        void complete(Context context,String value) {
            if(current!=this || SystemClock.elapsedRealtime()>=expires) {
                Toast.makeText(context,"请求已失效，未替换文字",Toast.LENGTH_LONG).show();
                return;
            }
            output=value;
            if(active==null) Toast.makeText(context,"请回到原输入框，30 秒内切回选文加密",Toast.LENGTH_LONG).show();
            main.removeCallbacks(timeout);
            main.postDelayed(timeout,30000);
            schedule();
        }
        void closed() {
            if(output==null) clear(this);
            else schedule();
        }
    }

    static Job claim(Intent intent,boolean decrypt) {
        Job j=current;
        if(j==null || j.claimed || j.decrypt!=decrypt || j.id!=intent.getLongExtra("request",-1)
                || SystemClock.elapsedRealtime()>=j.expires) return null;
        j.claimed=true;
        return j;
    }
    private static void clear(Job j) {
        if(j==null || j!=current) return;
        main.removeCallbacks(j.timeout);
        current=null;
        j.output=null;
    }
    private static void schedule() {
        Job j=current;
        if(j==null || j.output==null) return;
        main.postDelayed(() -> {
            if(current==j && active!=null && active.editing && active.isInputViewShown())
                active.applyResult(j);
        },180);
    }
    @Override public void onCreate() {
        super.onCreate();
        active=this;
    }
    @Override public void onDestroy() {
        // OpenKeychain may require the regular keyboard for a passphrase.
        if(active==this) active=null;
        super.onDestroy();
    }
    @Override public boolean onEvaluateFullscreenMode() { return false; }
    @Override public boolean onEvaluateInputViewShown() { return true; }

    @Override public void onStartInputView(EditorInfo editor,boolean restart) {
        super.onStartInputView(editor,restart);
        editing=true;
        schedule();
    }
    @Override public void onWindowShown() {
        super.onWindowShown();
        schedule();
    }
    @Override public void onFinishInputView(boolean finishing) {
        editing=false;
        super.onFinishInputView(finishing);
    }
    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private void key(LinearLayout row,String label,boolean primary,Runnable action) {
        Button button=new Button(this);
        button.setText(label);
        button.setTextSize(16);
        button.setTextColor(primary?0xffffffff:0xff075958);
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setCornerRadius(dp(13));
        shape.setColor(primary?0xff075958:0xffffffff);
        button.setBackground(shape);
        button.setFilterTouchesWhenObscured(true);
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,dp(51),1);
        size.setMargins(dp(4),dp(4),dp(4),dp(4));
        row.addView(button,size);
    }
    @Override public View onCreateInputView() {
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xffe8f2ef);
        box.setPadding(dp(10),dp(8),dp(10),dp(12));
        hint=new TextView(this);
        hint.setTextColor(0xff345c56);
        hint.setTextSize(14);
        hint.setGravity(Gravity.CENTER);
        hint.setText("选文加密  ·  未选中文字时处理全文");
        box.addView(hint,-1,dp(34));
        LinearLayout first=new LinearLayout(this), second=new LinearLayout(this);
        key(first,"🔒 加密",true,() -> begin(false,false));
        key(first,"🔓 解密",false,() -> begin(true,false));
        key(second,"加密全文",false,() -> begin(false,true));
        key(second,"返回原输入法",false,this::previous);
        box.addView(first);
        box.addView(second);
        return box;
    }
    private void message(String msg) { Toast.makeText(this,msg,Toast.LENGTH_LONG).show(); }
    private void previous() {
        try {
            if(Build.VERSION.SDK_INT>=28 && switchToPreviousInputMethod()) return;
        } catch(RuntimeException ignored) {}
        getSystemService(InputMethodManager.class).showInputMethodPicker();
    }
    private Draft capture(InputConnection ic,boolean all) {
        EditorInfo e=getCurrentInputEditorInfo();
        InputBinding binding=getCurrentInputBinding();
        if(ic==null || e==null || binding==null ||
                (e.inputType & InputType.TYPE_MASK_CLASS)!=InputType.TYPE_CLASS_TEXT) return null;
        int variation=e.inputType & InputType.TYPE_MASK_VARIATION;
        if(variation==InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation==InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation==InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) return null;
        ExtractedTextRequest req=new ExtractedTextRequest();
        req.hintMaxChars=160001;
        ExtractedText x=ic.getExtractedText(req,0);
        if(x==null || x.text==null || x.startOffset!=0 || x.partialStartOffset>=0
                || x.text.length()>160000) return null;
        return new Draft(e.packageName,e.fieldId,binding.getUid(),binding.getPid(),
                x.text.toString(),x.selectionStart,x.selectionEnd,all);
    }
    private void begin(boolean decrypt,boolean all) {
        if(current!=null && current.output!=null) { applyResult(current); return; }
        try {
            Draft d=capture(getCurrentInputConnection(),all);
            if(d==null) { message("此输入框不支持读取，请使用选文加密主页"); return; }
            if(!decrypt && d.end-d.start>32000) { message("请选中不超过 32000 个字符"); return; }
            clear(current);
            current=new Job(d,decrypt);
            main.postDelayed(current.timeout,180000);
            startActivity(new Intent(this,decrypt?Read.class:Sign.class)
                .putExtra("request",current.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                        | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));
        } catch(IllegalArgumentException ex) { message("请先输入文字并确认选区完整"); }
        catch(RuntimeException ex) { clear(current); message("无法打开，请检查系统的弹出界面权限"); }
    }
    private void applyResult(Job j) {
        if(current!=j || j.output==null) return;
        String value=j.output;
        clear(j);
        try {
            if(SystemClock.elapsedRealtime()>=j.expires) { message("请求已过期"); return; }
            InputConnection ic=getCurrentInputConnection();
            Draft d=j.draft;
            EditorInfo editor=getCurrentInputEditorInfo();
            InputBinding binding=getCurrentInputBinding();
            if(editor==null || binding==null || !d.pkg.equals(editor.packageName)
                    || editor.fieldId!=d.field || binding.getUid()!=d.uid || binding.getPid()!=d.pid) {
                message("输入框已变化，未替换"); return;
            }
            if(!d.matches(capture(ic,false))) {
                message("输入框或草稿已变化，未替换"); return;
            }
            ic.finishComposingText();
            if(!ic.setSelection(d.start,d.end)) { message("当前输入框不支持选择文字"); return; }
            CharSequence selected=ic.getSelectedText(0);
            if(selected==null || !d.selected().contentEquals(selected) || !d.matches(capture(ic,false))) {
                message("无法确认原选区，未替换"); return;
            }
            if(!ic.commitText(value,1)) { message("输入框拒绝替换，请检查内容"); return; }
            Draft after=capture(ic,false);
            if(after==null || !d.replaced(value).equals(after.text)) {
                message("替换结果不完整，请勿发送，检查字数限制"); return;
            }
            previous();
        } catch(RuntimeException ex) { message("无法确认替换结果，请检查输入框"); }
    }
}
