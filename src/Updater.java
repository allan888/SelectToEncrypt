package local.selectpgp;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.*;
import java.io.*;

final class Updater {
    private final Activity activity;
    private final Button button;
    private final SharedPreferences prefs;
    private final PackageManager pm;
    private final PackageInfo installed;
    private boolean busy;
    private String pending, available;

    Updater(Activity a,Button b) {
        activity=a;
        button=b;
        prefs=a.getSharedPreferences("updates",Context.MODE_PRIVATE);
        pm=a.getPackageManager();
        try { installed=pm.getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNATURES); }
        catch(PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); }
        button.setOnClickListener(v -> {
            if(available!=null) offer(available); else check(true);
        });
        idle();
    }
    private void idle() {
        busy=false;
        button.setEnabled(true);
        button.setText(available==null ? "检查更新 · v"+installed.versionName : "更新至 v"+available);
    }
    private void working(String label) {
        busy=true;
        button.setEnabled(false);
        button.setText(label);
    }
    private void notifyUser(String msg) {
        Toast.makeText(activity,msg,Toast.LENGTH_LONG).show();
    }
    private boolean closed() { return activity.isFinishing() || activity.isDestroyed(); }

    void resume() {
        if(pending!=null) {
            String v=pending;
            pending=null;
            if(pm.canRequestPackageInstalls()) install(v);
            else notifyUser("未允许安装，可稍后重试");
            return;
        }
        if(busy) return;
        long elapsed=System.currentTimeMillis()-prefs.getLong("checked",0);
        if(elapsed<0 || elapsed>=86400000L) check(false);
        else {
            String cache=prefs.getString("latest",installed.versionName);
            if(Release.newer(cache,installed.versionName)) { available=cache; idle(); }
        }
    }
    private void check(boolean manual) {
        if(busy) return;
        working("检查中…");
        new Thread(() -> {
            try {
                String version=Release.latest();
                boolean newer=Release.newer(version,installed.versionName);
                prefs.edit().putLong("checked",System.currentTimeMillis()).putString("latest",version).apply();
                activity.runOnUiThread(() -> {
                    if(closed()) return;
                    available=newer?version:null;
                    idle();
                    if(newer && (manual || activity.hasWindowFocus())) offer(version);
                    else if(manual && !newer) notifyUser("已是最新正式版");
                });
            } catch(Exception e) {
                activity.runOnUiThread(() -> {
                    if(closed()) return;
                    idle();
                    if(manual) problem("无法连接 GitHub，请检查网络后重试。");
                });
            }
        }).start();
    }
    private void problem(String message) {
        new AlertDialog.Builder(activity).setTitle("更新未完成").setMessage(message)
            .setPositiveButton("查看发布页",(d,i)->launch(new Intent(Intent.ACTION_VIEW,Uri.parse(Release.LATEST))))
            .setNegativeButton("关闭",null).show();
    }
    private void offer(String v) {
        new AlertDialog.Builder(activity).setTitle("发现新版本 v"+v)
            .setMessage("当前版本 v"+installed.versionName+"。从 GitHub 下载并验证后，由系统确认安装。更新会重启应用，请先保存输入框中的内容。")
            .setPositiveButton("下载更新",(d,i)->download(v))
            .setNegativeButton("稍后",null)
            .setNeutralButton("发布说明",(d,i)->launch(new Intent(Intent.ACTION_VIEW,Uri.parse(Release.PREFIX+v))))
            .show();
    }
    private void verify(File f,String v) {
        PackageInfo info=pm.getPackageArchiveInfo(f.getAbsolutePath(),PackageManager.GET_SIGNATURES);
        if(info==null || !installed.packageName.equals(info.packageName) || !v.equals(info.versionName)
                || info.versionCode<=installed.versionCode || installed.signatures==null
                || installed.signatures.length!=1 || info.signatures==null || info.signatures.length!=1
                || !installed.signatures[0].equals(info.signatures[0])) throw new SecurityException();
    }
    private void download(String v) {
        if(busy) return;
        working("下载并校验中…");
        new Thread(() -> {
            File tmp=null;
            try {
                tmp=File.createTempFile("release-", ".apk",activity.getCacheDir());
                Release.download(v,tmp);
                verify(tmp,v);
                if(!tmp.renameTo(UpdateProvider.apk(activity))) throw new IOException();
                activity.runOnUiThread(() -> {
                    if(closed()) return;
                    idle();
                    if(!activity.hasWindowFocus()) { notifyUser("请返回主页重新确认更新"); return; }
                    if(pm.canRequestPackageInstalls()) install(v);
                    else new AlertDialog.Builder(activity).setTitle("允许安装更新")
                        .setMessage("请在系统设置中允许「选文加密」安装应用，返回后继续。")
                        .setPositiveButton("去设置",(d,i)->{
                            pending=v;
                            if(!launch(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:"+installed.packageName)))) pending=null;
                        }).setNegativeButton("取消",null).show();
                });
            } catch(Exception e) {
                activity.runOnUiThread(() -> {
                    if(closed()) return;
                    available=null;
                    idle();
                    problem(e instanceof SecurityException ? "文件、签名或版本不匹配，已停止安装。" : "下载失败，请检查网络和可用空间。");
                });
            } finally { if(tmp!=null) tmp.delete(); }
        }).start();
    }
    private void install(String v) {
        try {
            verify(UpdateProvider.apk(activity),v);
            launch(new Intent(Intent.ACTION_VIEW).setDataAndType(UpdateProvider.URI,UpdateProvider.MIME)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch(RuntimeException e) { problem("无法验证安装包，请重新下载。"); }
    }
    private boolean launch(Intent intent) {
        try { activity.startActivity(intent); return true; }
        catch(RuntimeException e) { notifyUser("无法打开系统页面"); return false; }
    }
}
