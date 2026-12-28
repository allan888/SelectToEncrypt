package local.selectpgp;

import android.content.ClipData;
import android.content.ClipboardManager;

public final class ClipboardDecrypt extends Decrypt {
    private boolean consumed;

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        // Unlocking a key or returning from OpenKeychain must not read the clipboard again.
        if (!focused || consumed || isFinishing() || isDestroyed()) return;
        consumed=true;
        try {
            ClipData clip=getSystemService(ClipboardManager.class).getPrimaryClip();
            CharSequence text=clip!=null && clip.getItemCount()==1 ? clip.getItemAt(0).getText() : null;
            if (text==null || text.length()==0 || text.length()>160000) {
                fail("请先复制一条完整的 PGP 密文，最多 16 万字符"); return;
            }
            String block=MessageText.clipboardBlock(text.toString());
            if (block==null) {
                fail("请只复制一段密文，包含 BEGIN 和 END 两行"); return;
            }
            processText(block,true);
        } catch (SecurityException e) {
            fail("无法读取剪贴板，请在选文加密中粘贴密文");
        }
    }
}
