package app.hutaoking.mellow;

import android.content.Context;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.zip.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.nio.charset.StandardCharsets;

final class Series {
    static final String API="https://api.bilibili.com/pgc/";
    static final long PERIOD=5*60_000L, WEEK=7*86400000L;
    static final AtomicBoolean updating=new AtomicBoolean();
    static volatile Snapshot current;
    static volatile long attempted;
    static volatile boolean error;
    static String searchKey(String text){
        return java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[\\s·・：:._()（）《》!！-]","");
    }
    static final class Entry {
        final long id;
        final String title,info,badge,cover,sub,key;
        Entry(JSONArray row)throws JSONException{
            id=row.getLong(0);title=row.getString(1);info=row.optString(2);badge=row.optString(3);
            cover=row.optString(4);sub=row.optString(5);key=searchKey(title+" "+sub);
            if(id<=0||title.trim().isEmpty())throw new JSONException("Invalid title");
        }
        JSONArray json(){return new JSONArray().put(id).put(title).put(info).put(badge).put(cover).put(sub);}
    }
    static final class Snapshot {
        final List<Entry> anime,china;
        final long time,full;
        Snapshot(List<Entry> a,List<Entry> b,long t,long f){anime=a;china=b;time=t;full=f;}
        List<Entry> group(int type){return type==1?anime:china;}
        int count(){return anime.size()+china.size();}
    }
    static String read(InputStream source,int max)throws IOException{
        try(InputStream in=source;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] bytes=new byte[16384];int n;
            while((n=in.read(bytes))!=-1){
                if(out.size()+n>max)throw new IOException("Response too large");
                out.write(bytes,0,n);
            }
            return out.toString("UTF-8");
        }
    }
    static JSONObject request(String path)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection();
        try{
            c.setConnectTimeout(7000);c.setReadTimeout(10000);c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","Aster/0.3.0 Android");
            if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
            JSONObject obj=new JSONObject(read(c.getInputStream(),12_000_000));
            if(obj.getInt("code")!=0)throw new IOException("Index unavailable");
            return obj;
        }finally{c.disconnect();}
    }
    static List<Entry> parse(JSONArray items)throws Exception{
        List<Entry> list=new ArrayList<>();
        for(int i=0;i<items.length();i++)list.add(new Entry(items.getJSONArray(i)));
        if(list.isEmpty())throw new IOException("Empty index");
        return list;
    }
    static Snapshot decode(InputStream src)throws Exception{
        try(InputStream in=src){
            JSONObject root=new JSONObject(read(new GZIPInputStream(in),12000000));
            long t=root.getLong("time");
            return new Snapshot(parse(root.getJSONArray("1")),parse(root.getJSONArray("4")),t,root.optLong("full",t));
        }
    }
    static AtomicFile file(Context c){return new AtomicFile(new File(c.getFilesDir(),"bili-v3.gz"));}
    static synchronized Snapshot load(Context c)throws Exception{
        if(current==null){
            try{
                current=decode(file(c).openRead());
                if(Updates.prefs(c).contains("bangumi.gz")){
                    Snapshot fresh=decode(Updates.asset(c,"bangumi.gz"));
                    if(fresh.time>current.time)current=fresh;
                }
            }
            catch(Exception e){current=decode(Updates.asset(c,"bangumi.gz"));}
        }
        return current;
    }
    static void store(Context c,Snapshot data)throws Exception{
        JSONObject root=new JSONObject().put("time",data.time).put("full",data.full);
        for(int kind:new int[]{1,4}){
            JSONArray list=new JSONArray();
            for(Entry e:data.group(kind))list.put(e.json());
            root.put(String.valueOf(kind),list);
        }
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(GZIPOutputStream zip=new GZIPOutputStream(buf)){zip.write(root.toString().getBytes(StandardCharsets.UTF_8));}
        AtomicFile disk=file(c);FileOutputStream stream=disk.startWrite();
        try{stream.write(buf.toByteArray());disk.finishWrite(stream);}
        catch(IOException e){disk.failWrite(stream);throw e;}
    }
    static List<Entry> pull(int kind,List<Entry> old,boolean full)throws Exception{
        LinkedHashMap<Long,Entry> result=new LinkedHashMap<>();
        int p=1;
        while(true){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            JSONObject d=request("season/index/result?season_type="+kind+"&order=0&sort=0&page="+p+"&pagesize=100&type=1").getJSONObject("data");
            JSONArray list=d.getJSONArray("list");
            if(list.length()==0||d.getInt("num")!=p||list.length()!=Math.min(100,d.getInt("total")-100*(p-1)))throw new IOException("Page mismatch");
            for(int i=0;i<list.length();i++){
                JSONObject v=list.getJSONObject(i);
                Entry e=new Entry(new JSONArray().put(v.getLong("season_id")).put(v.getString("title"))
                    .put(v.optString("index_show")).put(v.optString("badge")).put(v.optString("cover").replace("http:","https:")).put(v.optString("subTitle")));
                result.put(e.id,e);
            }
            if(!full){
                for(Entry e:old)if(!result.containsKey(e.id))result.put(e.id,e);
                break;
            }
            if(d.getInt("has_next")==0){
                if(result.size()!=d.getInt("total"))throw new IOException("Incomplete index");
                break;
            }
            if(++p>150)throw new IOException("Page limit");
            Thread.sleep(1300);
        }
        return new ArrayList<>(result.values());
    }
    static void sync(Context c,boolean manual,boolean maintenance){
        if(!updating.compareAndSet(false,true))return;
        try{
            Snapshot previous=load(c);
            long now=System.currentTimeMillis();
            boolean full=maintenance&&now-previous.full>WEEK;
            if(!manual&&!full&&now-attempted<PERIOD&&now>=attempted)return;
            attempted=now;
            List<Entry> a=pull(1,previous.anime,full);
            List<Entry> b=pull(4,previous.china,full);
            Snapshot next=new Snapshot(a,b,System.currentTimeMillis(),full?System.currentTimeMillis():previous.full);
            boolean changed=full||!sameHead(a,previous.anime)||!sameHead(b,previous.china);
            if(changed||now-c.getSharedPreferences("sync",0).getLong("stored",0)>86400000L){
                store(c,next);c.getSharedPreferences("sync",0).edit().putLong("stored",now).apply();
            }
            current=next;error=false;
        }catch(Exception e){error=true;}
        finally{updating.set(false);}
    }
    static boolean sameHead(List<Entry> a,List<Entry> b){
        if(a.size()!=b.size())return false;
        for(int i=0;i<Math.min(a.size(),100);i++){
            Entry x=a.get(i),y=b.get(i);
            if(x.id!=y.id||!x.info.equals(y.info)||!x.title.equals(y.title)||!x.badge.equals(y.badge)||!x.cover.equals(y.cover)||!x.sub.equals(y.sub))return false;
        }
        return true;
    }
}
