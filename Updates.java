package app.hutaoking.mellow;
import java.util.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicBoolean;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.app.AlertDialog;
import android.provider.Settings;
import org.json.*;

final class Updates {
    static final String API="https://api.github.com/repos/HuTao-King/mellow-anime/git/";
    static final String[] ASSETS={"catalog.json","mirrors.json","sources.tsv","bangumi.gz","viewer.js","together.js"};
    static final AtomicBoolean busy=new AtomicBoolean();
    static int version(Context c){
        try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode;}
        catch(PackageManager.NameNotFoundException e){throw new IllegalStateException(e);}
    }
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("updates-"+version(c),0);}
    static File path(Context c,String sha){return new File(c.getFilesDir(),"asset-"+sha);}
    static InputStream asset(Context c,String name)throws IOException{
        String sha=prefs(c).getString(name,"");
        if(sha.matches("[a-f0-9]{40}")&&path(c,sha).isFile())return new FileInputStream(path(c,sha));
        return c.getAssets().open(name);
    }
    static byte[] fetch(String location,int limit)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(API+location).openConnection();
        try{
            c.setConnectTimeout(6000);c.setReadTimeout(12000);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Accept",location.startsWith("blobs/")?"application/vnd.github.raw+json":"application/vnd.github+json");
            c.setRequestProperty("User-Agent","Aster-Android");
            if(c.getResponseCode()!=200)throw new IOException();
            return Delta.read(c.getInputStream(),limit);
        }finally{c.disconnect();}
    }
    static byte[] blob(String sha,int max)throws Exception{
        if(sha==null||!sha.matches("[0-9a-f]{40}"))throw new IOException();
        byte[] data=fetch("blobs/"+sha,max);
        if(data.length==0||!Delta.git(data).equals(sha))throw new IOException();
        return data;
    }
    static void write(File f,byte[] b)throws Exception{
        File tmp=new File(f.getParentFile(),f.getName()+".part");
        try(FileOutputStream o=new FileOutputStream(tmp)){o.write(b);o.getFD().sync();}
        if(!tmp.renameTo(f))throw new IOException();
    }
    static void validate(String name,byte[] b)throws Exception{
        if(name.equals("bangumi.gz")){Series.decode(new ByteArrayInputStream(b));return;}
        String s=new String(b,"UTF-8");
        if(name.equals("catalog.json")){
            JSONArray rows=new JSONArray(s);
            if(rows.length()<1||rows.length()>100)throw new IOException();
            for(int i=0;i<rows.length();i++){
                JSONObject r=rows.getJSONObject(i);
                if(r.getString("id").isEmpty()||!r.getString("url").startsWith("https://")||r.getString("title").isEmpty())throw new IOException();
                android.util.Base64.decode(r.getString("cover"),0);
            }
        }else if(name.equals("mirrors.json"))new JSONObject(s);
        else if(name.equals("sources.tsv")&&SourceLinks.load(new ByteArrayInputStream(b)).isEmpty())throw new IOException();
        else if(name.endsWith(".js")&&(!s.contains(name.equals("viewer.js")?"function mountPlayer":"function watchTogether")||s.contains("</script>")))throw new IOException();
    }
    static void check(MainActivity a,boolean manual){
        SharedPreferences p=prefs(a);
        long now=System.currentTimeMillis();
        if(!manual&&now-p.getLong("checked",0)<900000)return;
        if(!busy.compareAndSet(false,true)){if(manual)a.toast("正在检查版本");return;}
        if(manual)a.toast("正在检查 Aster 更新");
        new Thread(()->{
            try{
                JSONArray list=new JSONObject(new String(fetch("trees/main",512000),"UTF-8")).getJSONArray("tree");
                Map<String,String> tree=new HashMap<>();
                for(int i=0;i<list.length();i++){JSONObject f=list.getJSONObject(i);if("blob".equals(f.optString("type")))tree.put(f.getString("path"),f.getString("sha"));}
                String id=tree.get("updates.json");
                JSONObject release=id==null?null:new JSONObject(id.equals(p.getString("releaseId",""))?p.getString("release",""):new String(blob(id,4096),"UTF-8"));
                if(release!=null){
                    int code=release.getInt("code");
                    p.edit().putString("releaseId",id).putString("release",release.toString()).apply();
                    if(code>version(a)){
                        p.edit().putLong("checked",now).apply();
                        a.runOnUiThread(()->{if(a.active&&!a.isDestroyed()&&(manual||!a.playingPage))offer(a,tree,release);});return;
                    }
                    if(code<version(a))throw new IOException();
                }
                SharedPreferences.Editor pending=p.edit();
                int changes=0;
                for(String name:ASSETS){
                    String sha=tree.get(name);
                    if(sha==null)throw new IOException();
                    if(sha.equals(p.getString(name,""))&&path(a,sha).isFile())continue;
                    String base=p.getString("base."+name,null);
                    if(base==null){base=Delta.git(Delta.read(a.getAssets().open(name),3000000));pending.putString("base."+name,base);}
                    if(sha.equals(base)){
                        if(p.contains(name)){pending.remove(name);changes++;}
                        continue;
                    }
                    byte[] data=blob(sha,name.endsWith(".js")?200000:3000000);
                    validate(name,data);write(path(a,sha),data);pending.putString(name,sha);changes++;
                }
                if(!pending.putLong("checked",now).commit())throw new IOException();
                final int count=changes;
                a.runOnUiThread(()->{if(a.active&&!a.isDestroyed()&&(manual||count>0)){
                    if(count>0&&!a.playingPage)new AlertDialog.Builder(a).setTitle("已更新 "+count+" 个文件").setMessage("重新打开首页后生效，观看记录会保留。").setPositiveButton("立即应用",(d,w)->{Series.current=null;a.recreate();}).setNegativeButton("稍后",null).show();
                    else a.toast(count==0?"已是最新版本":"更新已保存，下次启动生效");
                }});
            }catch(Exception e){if(manual)a.runOnUiThread(()->a.toast("暂时无法检查更新，已保留当前版本"));}
            finally{busy.set(false);}
        },"AsterUpdate").start();
    }
    static void offer(MainActivity a,Map<String,String> tree,JSONObject r){
        boolean patch=r.has("delta")&&tree.containsKey("Aster.delta");
        int kb=(r.optInt(patch?"bytes":"size")+1023)/1024;
        new AlertDialog.Builder(a).setTitle("Aster "+r.optString("name"))
          .setMessage((patch?"优先下载差量包":"下载完整安装包")+"，约 "+kb+" KB。覆盖安装保留观看记录。")
          .setPositiveButton("更新",(d,w)->install(a,tree,r,patch)).setNegativeButton("稍后",null).show();
    }
    static void install(MainActivity a,Map<String,String> tree,JSONObject r,boolean patch){
        if(!a.getPackageManager().canRequestPackageInstalls()){
            a.toast("允许安装后，返回 Aster 点检查更新");
            try{a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}catch(Exception ignored){}
            return;
        }
        if(!busy.compareAndSet(false,true))return;
        a.toast("正在准备安装包");
        new Thread(()->{
            try{
                File apk=ApkProvider.file(a);
                byte[] target=null;
                if(apk.isFile()&&apk.length()==r.getInt("size")){
                    byte[] data=Delta.read(new FileInputStream(apk),Delta.MAX);
                    if(Delta.hash(data).equals(r.getString("sha256")))target=data;
                }
                if(target==null&&patch){
                    byte[] old=Delta.read(new FileInputStream(a.getApplicationInfo().sourceDir),Delta.MAX);
                    if(!Delta.hash(old).equals(r.getString("base")))throw new IOException();
                    byte[] diff=blob(tree.get("Aster.delta"),Delta.MAX);
                    if(!Delta.hash(diff).equals(r.getString("delta")))throw new IOException();
                    target=Delta.apply(old,diff);
                }
                if(target==null)target=blob(tree.get("Aster.apk"),Delta.MAX);
                if(!Delta.hash(target).equals(r.getString("sha256")))throw new IOException();
                write(apk,target);
                PackageManager pm=a.getPackageManager();
                PackageInfo fresh=pm.getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_SIGNATURES);
                PackageInfo here=pm.getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNATURES);
                if(fresh==null||!here.packageName.equals(fresh.packageName)||fresh.versionCode!=r.getInt("code")||fresh.versionCode<=here.versionCode||
                   here.signatures==null||here.signatures.length==0||!Arrays.equals(here.signatures,fresh.signatures))throw new SecurityException();
                a.runOnUiThread(()->{
                    if(!a.active||a.isDestroyed())return;
                    try{a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(ApkProvider.URI,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
                    catch(Exception e){a.toast("无法打开系统安装器");}
                });
            }catch(Exception e){
                a.runOnUiThread(()->{
                    if(!a.active||a.isDestroyed())return;
                    if(!patch||e instanceof SecurityException){a.toast("更新失败，未安装");return;}
                    new AlertDialog.Builder(a).setTitle("差量更新不可用").setMessage("改为下载完整包？约 "+(r.optInt("size")/1024)+" KB。")
                      .setPositiveButton("下载完整包",(d,w)->install(a,tree,r,false)).setNegativeButton("取消",null).show();
                });
            }finally{busy.set(false);}
        },"AsterInstall").start();
    }
}
