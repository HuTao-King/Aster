package app.hutaoking.mellow;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.*;
import android.util.Base64;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

public class MainActivity extends Activity {
    static final int BG=0xff11111c,PANEL=0xff212133,FG=0xfffaf9ff,SUB=0xffb3b1c9,LIME=0xffd8ff84,LILAC=0xffc1aaff;
    static final int W=-1,H=-2;
    SharedPreferences prefs;
    final ArrayList<JSONObject> films=new ArrayList<>();
    final Map<String,Bitmap> art=new HashMap<>();
    LinearLayout root,content;
    ScrollView scroll;
    String section="追番", query="";
    SeasonView seasons;
    JSONObject selected;
    VideoView video;
    TextView state,playButton;
    boolean ready,ended,playingPage,fullscreen,syncing;
    int generation;
    final Handler main=new Handler(Looper.getMainLooper());
    final Runnable checkpoint=new Runnable(){public void run(){
        if(video!=null){save();timerButton.setText(timerLabel());main.postDelayed(this,4000);}
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("shelf",MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        try{
            mirrors=new JSONObject(read(Updates.asset(this,"mirrors.json")));
            JSONArray a=new JSONArray(read(Updates.asset(this,"catalog.json")));
            for(int i=0;i<a.length();i++){
                JSONObject f=a.getJSONObject(i);
                films.add(f);
                byte[] data=Base64.decode(f.getString("cover"),Base64.DEFAULT);
                art.put(id(f),BitmapFactory.decodeByteArray(data,0,data.length));
            }
        }catch(Exception e){toast("片库读取失败");}
        builtIns=films.size();
        if(prefs.contains("online"))try{mergeOnline(new JSONArray(prefs.getString("online","[]")),false);}
        catch(Exception e){toast("附加片单读取失败");}
        seasons=new SeasonView(this);
        loadLocal();sortLocal();home();
        try{IndexJob.schedule(this);}catch(RuntimeException ignored){/* Foreground updates still work. */}
    }
    String read(InputStream s)throws IOException{
        try(InputStream in=s;ByteArrayOutputStream b=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){if(b.size()+n>3000000)throw new IOException();b.write(buf,0,n);}
            return b.toString("UTF-8");
        }
    }
    String id(JSONObject f){return f.optString("id");}
    String time(int seconds){return String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);}
    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    void bg(View v,int c,int r){GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(r));g.setColor(c);v.setBackground(g);}
    LinearLayout box(ViewGroup p,boolean horizontal){
        LinearLayout v=new LinearLayout(this);v.setOrientation(horizontal?0:1);
        if(horizontal)v.setGravity(Gravity.CENTER_VERTICAL);
        if(p!=null)p.addView(v,W,H);return v;
    }
    void grow(View v){v.setLayoutParams(new LinearLayout.LayoutParams(0,H,1));}
    void gap(ViewGroup p,int h){p.addView(new Space(this),dp(h),dp(h));}
    TextView text(ViewGroup p,String s,int size,int c){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);
        if(size>=18)t.setTypeface(Typeface.DEFAULT_BOLD);
        p.addView(t);return t;
    }
    TextView action(ViewGroup p,String s,boolean hot,Runnable r){
        TextView t=text(p,s,14,hot?BG:FG);bg(t,hot?LIME:PANEL,18);pad(t,14,10);
        t.setGravity(Gravity.CENTER);t.setMinHeight(dp(44));t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setOnClickListener(v->r.run());return t;
    }
    void page(){
        root=box(null,false);root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        setContentView(root);
    }
    LinearLayout scroller(){
        scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(W,0,1));
        LinearLayout p=box(scroll,false);pad(p,18,12);return p;
    }
    int builtIns;
    String filter="全部";
    String seriesFilter=null;
    final Map<String,Integer> episodeNumbers=new HashMap<>();
    int listOffset;
    android.media.MediaPlayer media;
    TextView speedButton,timerButton;
    long sleepAt;
    boolean stopAfter;
    boolean importing;
    boolean local(JSONObject f){return f.has("series");}
    boolean done(JSONObject f){return prefs.getBoolean("done"+id(f),false);}
    String status(JSONObject f){return Playback.status(done(f),pos(f),stamp(f));}
    int duration(JSONObject f){return prefs.getInt("duration"+id(f),f.optInt("seconds"));}
    String length(JSONObject f){return duration(f)>0?time(duration(f)):"本地视频";}
    void loadLocal(){
        try{
            JSONArray a=new JSONArray(prefs.getString("local","[]"));
            for(int i=0;i<a.length();i++)films.add(a.getJSONObject(i));
        }catch(JSONException e){toast("本地片单读取失败");}
    }
    void storeLocal(){
        JSONArray data=new JSONArray();
        for(JSONObject f:films)if(local(f))data.put(f);
        prefs.edit().putString("local",data.toString()).apply();
    }
    void sources(){
        new AlertDialog.Builder(this).setTitle("在线片库").setItems(
            new String[]{"导入采集片单","更新已有播放地址"},(dialog,index)->{
                if(index==1){refresh();return;}
                Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                        .addCategory(Intent.CATEGORY_OPENABLE);
                try{startActivityForResult(picker,72);}catch(ActivityNotFoundException e){toast("未找到文件选择器");}
            }).show();
    }
    JSONObject checked(JSONObject f)throws JSONException{
        String key=f.getString("id"),url=f.getString("url"),license=f.getString("license");
        String prefix="https://archive.org/download/"+key+"/";
        if(!key.matches("[A-Za-z0-9_][A-Za-z0-9_.-]{1,149}")||key.startsWith("local-")
            ||!url.startsWith(prefix)||url.length()>1800||url.contains("?")||url.contains("#")
            ||!license.matches("https://creativecommons[.]org/licenses/(by|by-sa)/(3[.]0|4[.]0)/(us/)?"))return null;
        String filename=Uri.decode(url.substring(prefix.length()));
        if(!filename.endsWith(".mp4")||filename.contains("/")||filename.contains("\\")||filename.contains(".."))return null;
        int seconds=f.getInt("seconds");
        if(seconds<45||seconds>7200)return null;
        JSONObject safe=new JSONObject();
        for(String k:new String[]{"id","title","en","creator","tag","desc","license","url","cover"}){
            String value=f.getString(k);
            if(value.length()>(k.equals("cover")?140000:k.equals("url")?1800:500))return null;
            safe.put(k,value);
        }
        if(safe.getString("title").trim().isEmpty())return null;
        return safe.put("seconds",seconds);
    }
    void mergeOnline(JSONArray input,boolean persist)throws Exception{
        if(input.length()>60)throw new IOException();
        Set<String> ids=new HashSet<>(),names=new HashSet<>();
        for(int i=0;i<builtIns;i++){
            JSONObject f=films.get(i);ids.add(id(f));names.add(f.optString("title").toLowerCase(Locale.ROOT));
        }
        JSONArray saved=new JSONArray(prefs.getString("online","[]"));
        List<JSONObject> fresh=new ArrayList<>();
        Map<String,Bitmap> pictures=new HashMap<>();
        int skipped=0;
        for(int i=0;i<input.length();i++){
            try{
                JSONObject f=checked(input.getJSONObject(i));
                if(f==null){skipped++;continue;}
                String title=f.optString("title").toLowerCase(Locale.ROOT);
                if(ids.contains(id(f))||names.contains(title))continue;
                if(ids.size()>=60){skipped++;continue;}
                byte[] b=Base64.decode(f.getString("cover"),Base64.DEFAULT);
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(b,0,b.length,opts);
                if(!"image/jpeg".equals(opts.outMimeType)||opts.outWidth<1||opts.outHeight<1||opts.outWidth>4096||opts.outHeight>4096){skipped++;continue;}
                opts.inJustDecodeBounds=false;
                for(opts.inSampleSize=1;Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>400;opts.inSampleSize*=2){}
                Bitmap bitmap=BitmapFactory.decodeByteArray(b,0,b.length,opts);
                if(bitmap==null){skipped++;continue;}
                ids.add(id(f));names.add(title);fresh.add(f);pictures.put(id(f),bitmap);
                if(persist)saved.put(f);
            }catch(JSONException|IllegalArgumentException e){skipped++;}
        }
        if(persist&&!fresh.isEmpty())prefs.edit().putString("online",saved.toString()).apply();
        films.addAll(builtIns,fresh);builtIns+=fresh.size();art.putAll(pictures);
        if(persist){
            if(!playingPage){section="发现";filter="全部";query="";home();}
            toast("新增 "+fresh.size()+" 部，重复 "+(input.length()-fresh.size()-skipped)+" 部，无效或超限 "+skipped+" 部");
        }
    }
    void importOnline(Uri file){
        if(file==null||!"content".equals(file.getScheme())){toast("请选择采集脚本生成的 JSON 文件");return;}
        syncing=true;home();
        new Thread(()->{
            try{
                JSONArray data=new JSONArray(read(getContentResolver().openInputStream(file)));
                main.post(()->{
                    syncing=false;if(isFinishing()||isDestroyed())return;
                    try{mergeOnline(data,true);}catch(Exception e){home();toast("片单格式错误或超过 60 部");}
                });
            }catch(Exception e){main.post(()->{syncing=false;if(!isDestroyed()&&!isFinishing()){if(!playingPage)home();toast("无法读取片单，请选择脚本生成的 JSON 文件");}});}
        }).start();
    }
    void choose(){
        if(importing){toast("正在读取视频");return;}
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(intent,71);}catch(ActivityNotFoundException e){toast("请安装系统文件选择器");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==72&&result==RESULT_OK&&data!=null){importOnline(data.getData());return;}
        if(request!=71||result!=RESULT_OK||data==null)return;
        Set<Uri> uris=new LinkedHashSet<>();
        ClipData clip=data.getClipData();
        if(clip!=null)for(int i=0;i<clip.getItemCount();i++)uris.add(clip.getItemAt(i).getUri());
        else if(data.getData()!=null)uris.add(data.getData());
        uris.remove(null);
        if(uris.isEmpty())return;
        EditText name=new EditText(this);name.setSingleLine(true);name.setHint("例如：第一季");
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(48)});
        new AlertDialog.Builder(this).setTitle("片单名称（"+uris.size()+" 个视频）").setView(name)
          .setPositiveButton("导入",(d,w)->{
            String s=name.getText().toString().trim();
            importVideos(uris,s.isEmpty()?"片单 "+new java.text.SimpleDateFormat("MM-dd HH:mm:ss",Locale.ROOT).format(new Date()):s);
          }).setNegativeButton("取消",null).show();
    }
    void importVideos(Set<Uri> uris,String name){
        Set<String> used=new HashSet<>();
        for(JSONObject f:films)if(local(f))used.add(f.optString("url"));
        importing=true;
        new Thread(()->{
            ArrayList<JSONObject> incoming=new ArrayList<>();
            for(Uri uri:uris){
                if(!"content".equals(uri.getScheme())||used.contains(uri.toString()))continue;
                try{
                    String title=null;
                    try(android.database.Cursor c=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
                        if(c!=null&&c.moveToFirst())title=c.getString(0);
                    }
                    if(title==null||title.trim().isEmpty())title="视频 "+(incoming.size()+1);
                    getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    incoming.add(new JSONObject().put("title",title.replaceFirst("\\.[^.]{1,5}$",""))
                      .put("tag","本地").put("series",name).put("en",name).put("url",uri.toString())
                      .put("id","local-"+UUID.randomUUID()));
                }catch(Exception ignored){/* Some providers only grant temporary access. */}
            }
            main.post(()->{
                importing=false;
                if(isFinishing()||isDestroyed())return;
                films.addAll(incoming);
                sortLocal();storeLocal();
                if(!playingPage){seriesFilter=incoming.isEmpty()?null:name;section="本地";query="";filter="全部";home();}
                toast("已导入 "+incoming.size()+" 个，跳过重复或无权限的视频 "+(uris.size()-incoming.size())+" 个");
            });
        }).start();
    }
    void indexEpisodes(){
        episodeNumbers.clear();
        String last=null;int number=0;
        for(int i=builtIns;i<films.size();i++){
            JSONObject film=films.get(i);String name=film.optString("series");
            if(!name.equals(last)){last=name;number=0;}
            episodeNumbers.put(id(film),++number);
        }
    }
    void sortLocal(){
        Collections.sort(films.subList(builtIns,films.size()),(a,b)->{
            int cmp=a.optString("series").compareTo(b.optString("series"));
            return cmp!=0?cmp:Playback.compare(a.optString("title"),b.optString("title"));
        });
        indexEpisodes();
    }
    void forget(JSONObject f){
        new AlertDialog.Builder(this).setTitle("从片单移除？").setMessage("仅移除这条记录及其进度，手机里的原视频会保留。")
          .setNegativeButton("取消",null).setPositiveButton("移除",(d,w)->{
            release();films.remove(f);indexEpisodes();seriesFilter=null;storeLocal();
            SharedPreferences.Editor editor=prefs.edit();
            for(String key:new String[]{"p","t","f","duration","done"})editor.remove(key+id(f));
            editor.apply();
            try{getContentResolver().releasePersistableUriPermission(Uri.parse(f.optString("url")),Intent.FLAG_GRANT_READ_URI_PERMISSION);}
            catch(SecurityException ignored){}
            home();
          }).show();
    }
    List<JSONObject> playlist(JSONObject f){
        ArrayList<JSONObject> group=new ArrayList<>();
        for(JSONObject other:films)if(local(other)==local(f)&&other.optString("series").equals(f.optString("series")))group.add(other);
        return group;
    }
    JSONObject next(JSONObject f){
        List<JSONObject> group=playlist(f);int i=group.indexOf(f);
        return i>=0&&i+1<group.size()?group.get(i+1):null;
    }
    void jump(JSONObject f){
        boolean full=fullscreen;
        release();watch(f,true);
        if(full)setFull(true);
    }
    String speedLabel(){return prefs.getFloat("speed",1f)+"×";}
    void speed(){
        String[] labels={"0.75×","1.0×","1.25×","1.5×","2.0×"};
        new AlertDialog.Builder(this).setTitle("播放速度").setItems(labels,(d,i)->{
            float value=new float[]{.75f,1f,1.25f,1.5f,2f}[i];
            prefs.edit().putFloat("speed",value).apply();speedButton.setText(speedLabel());applySpeed();
        }).show();
    }
    void applySpeed(){
        if(media==null||!ready||ended)return;
        try{
            boolean running=video.isPlaying();
            media.setPlaybackParams(media.getPlaybackParams().setSpeed(prefs.getFloat("speed",1f)));
            if(!running&&media.isPlaying())media.pause();
        }catch(RuntimeException e){
            prefs.edit().remove("speed").apply();speedButton.setText(speedLabel());toast("当前视频不支持该倍速");
        }
    }
    final Runnable sleeper=()->{
        sleepAt=0;
        if(video!=null&&ready&&video.isPlaying()){video.pause();save();}
        if(video!=null&&!ready)failedForSleep();
        if(timerButton!=null)timerButton.setText("定时");
        toast("已定时暂停");
    };
    void failedForSleep(){
        release();setFull(false);screen.removeAllViews();cover(screen,selected,W);
        state.setText("定时暂停");playButton.setText("播放");
    }
    String timerLabel(){
        if(stopAfter)return "本集后停";
        if(sleepAt==0)return "定时";
        return Math.max(1,(sleepAt-SystemClock.elapsedRealtime()+59999)/60000)+" 分钟";
    }
    void timer(){
        new AlertDialog.Builder(this).setTitle("定时暂停").setItems(new String[]{"关闭","本集结束","15 分钟","30 分钟","60 分钟"},(d,i)->{
            main.removeCallbacks(sleeper);stopAfter=i==1;sleepAt=0;
            if(i>=2){
                long delay=new int[]{15,30,60}[i-2]*60000L;
                sleepAt=SystemClock.elapsedRealtime()+delay;main.postDelayed(sleeper,delay);
            }
            timerButton.setText(timerLabel());
        }).show();
    }
    void tools(LinearLayout p,JSONObject f){
        gap(p,10);
        LinearLayout row=box(p,true);
        speedButton=action(row,speedLabel(),false,this::speed);grow(speedButton);gap(row,6);
        timerButton=action(row,timerLabel(),false,this::timer);grow(timerButton);gap(row,6);
        JSONObject upcoming=next(f);
        TextView skip=action(row,local(f)?"下一集":"下一部",false,()->{if(upcoming!=null)jump(upcoming);});grow(skip);
        if(upcoming==null){skip.setEnabled(false);skip.setAlpha(.4f);}
        gap(p,8);
        Switch auto=new Switch(this);auto.setText("自动连播");auto.setTextColor(FG);auto.setMinHeight(dp(44));
        auto.setChecked(prefs.getBoolean("auto",false));p.addView(auto,W,H);
        auto.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("auto",on).apply());
    }
    void home(){
        playingPage=false;selected=null;page();
        if(section.equals("追番")){seasons.show();navigation();return;}
        LinearLayout p=scroller();
        LinearLayout bar=box(p,true);
        grow(text(bar,"Aster",28,FG));
        action(bar,importing?"导入中":"导入",true,this::choose);gap(bar,6);
        action(bar,syncing?"更新中…":"片源",false,()->{if(!syncing)sources();});
        gap(p,14);
        EditText input=new EditText(this);input.setText(query);input.setSingleLine(true);
        input.setTextColor(FG);input.setHintTextColor(SUB);input.setHint("搜索中文名、英文名或类型");
        input.setTextSize(15);bg(input,PANEL,14);pad(input,16,12);p.addView(input,W,H);
        input.addTextChangedListener(new TextWatcher(){
            public void afterTextChanged(Editable e){query=e.toString();render();}
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
        });
        gap(p,12);
        HorizontalScrollView strip=new HorizontalScrollView(this);strip.setHorizontalScrollBarEnabled(false);p.addView(strip,W,H);
        LinearLayout filters=box(strip,true);
        for(String option:new String[]{"全部","未看","在看","已看完"}){
            TextView chip=action(filters,option,false,()->{
                filter=option;
                for(int i=0;i<filters.getChildCount();i++){
                    View child=filters.getChildAt(i);
                    if(child instanceof TextView)markFilter((TextView)child);
                }
                render();
            });
            markFilter(chip);gap(filters,6);
        }
        content=box(p,false);
        navigation();
        root.setFocusableInTouchMode(true);root.requestFocus();render();
    }
    void navigation(){
        LinearLayout nav=box(root,true);pad(nav,8,10);
        for(String s:new String[]{"追番","发现","本地","收藏","历史"}){
            TextView item=action(nav,s,section.equals(s),()->{
                if(section.equals(s))return;
                section=s;query="";filter="全部";home();
                if(section.equals("追番"))seasons.update(false);
            });pad(item,2,8);grow(item);gap(nav,3);
        }
    }
    void markFilter(TextView chip){
        boolean on=filter.contentEquals(chip.getText());
        chip.setTextColor(on?LILAC:SUB);bg(chip,on?0xff352b51:BG,12);pad(chip,12,6);chip.setSelected(on);
    }
    int pos(JSONObject f){return prefs.getInt("p"+id(f),0);}
    long stamp(JSONObject f){return prefs.getLong("t"+id(f),0);}
    boolean favorite(JSONObject f){return prefs.getBoolean("f"+id(f),false);}
    void pickSeries(){
        LinkedHashSet<String> groups=new LinkedHashSet<>();
        for(JSONObject film:films)if(local(film))groups.add(film.optString("series"));
        ArrayList<String> options=new ArrayList<>();options.add("全部片单");options.addAll(groups);
        new AlertDialog.Builder(this).setTitle("选择片单").setItems(options.toArray(new String[0]),(d,i)->{
            seriesFilter=i==0?null:options.get(i);query="";filter="全部";home();
        }).show();
    }
    void render(){
        content.removeAllViews();gap(content,18);
        if(section.equals("本地")&&films.size()>builtIns){
            TextView selector=action(content,(seriesFilter==null?"全部片单":seriesFilter)+"  ▾",false,this::pickSeries);
            selector.setSingleLine(true);selector.setEllipsize(TextUtils.TruncateAt.END);gap(content,14);
        }
        ArrayList<JSONObject> list=new ArrayList<>();
        for(JSONObject f:films){
            if(section.equals("本地")&&!local(f)||section.equals("发现")&&local(f))continue;
            if(section.equals("本地")&&seriesFilter!=null&&!seriesFilter.equals(f.optString("series")))continue;
            if(!filter.equals("全部")&&!filter.equals(status(f)))continue;
            if(section.equals("收藏")&&!favorite(f)||section.equals("历史")&&stamp(f)==0)continue;
            if(!(f.optString("title")+f.optString("en")+f.optString("tag")).toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT)))continue;
            list.add(f);
        }
        if(section.equals("历史"))Collections.sort(list,(a,b)->Long.compare(stamp(b),stamp(a)));
        boolean hero=(section.equals("发现")||section.equals("本地"))&&filter.equals("全部")&&query.trim().isEmpty()&&!list.isEmpty();
        if(hero){
            JSONObject current=list.get(section.equals("本地")?0:(int)((System.currentTimeMillis()/86400000)%list.size()));
            for(JSONObject f:list)if(pos(f)>0&&(pos(current)==0||stamp(f)>stamp(current)))current=f;
            final JSONObject pick=current;
            FrameLayout frame=new FrameLayout(this);content.addView(frame,W,dp(204));bg(frame,PANEL,20);frame.setClipToOutline(true);
            cover(frame,pick,W);
            View shade=new View(this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00111122,0x40111122,0xfa141224}));frame.addView(shade,W,W);
            LinearLayout caption=box(null,false);pad(caption,16,14);
            text(caption,pos(pick)>0?"继续观看   "+time(pos(pick)/1000):local(pick)?pick.optString("series"):"今日推荐",13,LIME).setSingleLine(true);
            text(caption,pick.optString("title")+"   ▶",24,FG).setSingleLine(true);
            frame.addView(caption,new FrameLayout.LayoutParams(W,H,Gravity.BOTTOM));
            frame.setOnClickListener(v->watch(pick,true));
            gap(content,20);
        }
        text(content,(query.trim().isEmpty()?section.equals("发现")?"开放动画":section:"搜索结果")+"  "+list.size(),19,FG);
        gap(content,10);
        if(list.isEmpty()){
            if(section.equals("本地")&&query.isEmpty()&&filter.equals("全部")){
                text(content,"一次选择同一季的视频，按文件名中的集数排序。",15,SUB);
                gap(content,14);action(content,"选择本地视频",true,this::choose);
            }else text(content,"没有符合条件的影片",15,SUB);
        }
        LinearLayout row=null;
        for(int i=0;i<list.size();i++){
            JSONObject f=list.get(i);
            if(i%2==0)row=box(content,true);else gap(row,12);
            LinearLayout card=box(row,false);grow(card);
            cover(card,f,102);gap(card,6);
            text(card,f.optString("title"),16,FG).setSingleLine(true);
            text(card,(done(f)?"已看完":pos(f)>0?"上次 "+time(pos(f)/1000):local(f)?f.optString("series"):f.optString("tag"))+"  /  "+length(f),12,SUB).setSingleLine(true);
            gap(card,5);
            LinearLayout meter=box(card,true);meter.getLayoutParams().height=dp(3);bg(meter,PANEL,2);
            meter.setWeightSum(100);
            View fill=new View(this);bg(fill,done(f)?LILAC:LIME,2);
            meter.addView(fill,new LinearLayout.LayoutParams(0,W,Playback.percent(pos(f),duration(f),done(f))));
            gap(card,18);card.setOnClickListener(v->watch(f,false));
        }
        if(list.size()%2==1){gap(row,12);grow(box(row,false));}
        if(section.equals("发现"))text(content,"开放动画  /  Internet Archive",12,SUB);
    }
    void cover(ViewGroup p,JSONObject f,int h){
        if(local(f)){
            FrameLayout tile=new FrameLayout(this);p.addView(tile,W,h<0?W:dp(h));
            int tint=Color.HSVToColor(new float[]{Math.floorMod(f.optString("series").hashCode(),360),.55f,.5f});
            GradientDrawable fade=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{tint,0xff282240});
            fade.setCornerRadius(dp(14));tile.setBackground(fade);
            String num=String.format(Locale.ROOT,"%02d",episodeNumbers.get(id(f)));
            TextView t=text(tile,"▶   "+num,22,FG);t.setGravity(Gravity.CENTER);
            t.setLayoutParams(new FrameLayout.LayoutParams(W,W));return;
        }
        ImageView img=new ImageView(this);img.setImageBitmap(art.get(id(f)));img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg(img,PANEL,14);img.setClipToOutline(true);p.addView(img,W,h<0?W:dp(h));
    }
    JSONObject mirrors=new JSONObject();
    String manualSource=null;
    void changeLine(){
        if(selected==null||local(selected))return;
        JSONObject movie=selected;
        LinkedHashMap<String,String> options=new LinkedHashMap<>();
        String mainUrl=prefs.getString("url"+id(movie),movie.optString("url"));
        options.put(mainUrl,"默认线路");
        if(!mainUrl.equals(movie.optString("url")))options.put(movie.optString("url"),"原始地址");
        JSONArray nodes=mirrors.optJSONArray(id(movie));
        if(nodes!=null)for(int i=0;i<nodes.length();i++)options.put(nodes.optString(i),"备用节点 "+(i+1));
        String[] urls=options.keySet().toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("选择播放线路").setItems(options.values().toArray(new String[0]),(d,w)->{
            manualSource=urls[w];play(true);
        }).setNegativeButton("取消",null).show();
    }
    FrameLayout screen;
    LinearLayout controls;
    boolean active;
    void together(JSONObject f){
        try{
            release();
            JSONArray options=new JSONArray(),nodes=mirrors.optJSONArray(id(f));
            if(nodes!=null)for(int i=0;i<nodes.length();i++)
                options.put(new JSONObject().put("url",nodes.getString(i)).put("name","备用节点 "+(i+1)));
            options.put(new JSONObject().put("url",f.getString("url")).put("name","原始线路"));
            String by=f.optString("creator")+" / "+f.optString("license")+" / archive.org/details/"+id(f);
            String payload=new JSONArray().put(f.getString("title")).put(0).put(id(f)).put(by).put(options).put(new JSONArray()).toString();
            startActivity(new Intent(this,AsterPlayer.class).putExtra("data",payload).putExtra("position",pos(f)));
        }catch(Exception ex){toast("无法打开一起看");}
    }
    void watch(JSONObject f,boolean start){
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
        if(!playingPage)listOffset=scroll==null||section.equals("追番")?0:scroll.getScrollY();
        if(selected!=f)manualSource=null;
        selected=f;playingPage=true;page();
        screen=new FrameLayout(this);screen.setBackgroundColor(Color.BLACK);root.addView(screen,W,dp(225));
        cover(screen,f,W);
        controls=box(root,true);pad(controls,8,6);
        action(controls,"‹ 返回",false,this::back);
        state=text(controls,"",13,SUB);grow(state);state.setGravity(Gravity.CENTER);
        if(!local(f)){action(controls,"换源",false,this::changeLine);gap(controls,6);}
        action(controls,"全屏",false,()->{if(video==null)play(true);setFull(true);});
        LinearLayout p=scroller();
        text(p,f.optString("title"),26,FG);text(p,f.optString("en")+"   /   "+length(f),14,LILAC);
        if(!local(f)){gap(p,14);TextView summary=text(p,f.optString("desc"),15,FG);summary.setLineSpacing(dp(4),1);}
        gap(p,16);
        LinearLayout buttons=box(p,true);
        playButton=action(buttons,pos(f)>0?"续播 "+time(pos(f)/1000):"▶ 播放",true,()->{
            if(video==null||ended){play(true);return;}
            if(!ready){toast("正在缓冲");return;}
            if(video.isPlaying()){video.pause();save();}else video.start();
        });
        grow(playButton);gap(buttons,6);
        action(buttons,"从头看",false,()->play(false));gap(buttons,6);
        TextView fav=action(buttons,favorite(f)?"已收藏":"收藏",false,()->{});
        fav.setOnClickListener(v->{prefs.edit().putBoolean("f"+id(f),!favorite(f)).apply();fav.setText(favorite(f)?"已收藏":"收藏");});
        screen.setOnClickListener(v->{if(video==null)play(true);});
        if(!local(f)){gap(p,10);TextView group=action(p,"一起看",false,()->together(f));group.setLayoutParams(new LinearLayout.LayoutParams(W,H));}
        tools(p,f);
        if(!local(f)){
        gap(p,24);text(p,"影片出处",18,FG);gap(p,6);
        text(p,f.optString("creator"),14,SUB);
        text(p,"影片由 Internet Archive 提供，封面取自影片截图并裁切展示。",13,SUB);
        gap(p,8);
        text(p,"archive.org/details/"+id(f),12,SUB).setTextIsSelectable(true);
        text(p,f.optString("license"),12,SUB).setTextIsSelectable(true);
        }else{
            gap(p,10);action(p,"从片单移除",false,()->forget(f));
        }
        gap(p,22);text(p,local(f)?"本季选集":"播放列表",18,FG);
        for(JSONObject other:playlist(f)){
            gap(p,8);
            TextView item=action(p,(other==f?"当前  ":done(other)?"已看完  ":"")+other.optString("title"),other==f,()->{if(other!=f)jump(other);});
            item.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            item.setLayoutParams(new LinearLayout.LayoutParams(W,H));
        }
        if(start)play(true);
    }
    void setFull(boolean full){
        fullscreen=full;
        controls.setVisibility(full?View.GONE:View.VISIBLE);scroll.setVisibility(full?View.GONE:View.VISIBLE);
        screen.setLayoutParams(new LinearLayout.LayoutParams(W,full?W:dp(225)));
        getWindow().getDecorView().setSystemUiVisibility(full?View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:0);
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        if(playingPage&&video!=null)setFull(c.orientation==Configuration.ORIENTATION_LANDSCAPE);
    }
    void play(boolean resume){
        release();
        int token=++generation;
        final JSONObject f=selected;
        int from=resume?pos(f):0;
        if(!resume)prefs.edit().remove("p"+id(f)).apply();
        screen.removeAllViews();ended=false;ready=false;
        VideoView player=new VideoView(this);video=player;
        screen.addView(player,new FrameLayout.LayoutParams(W,W,Gravity.CENTER));
        ProgressBar busy=new ProgressBar(this);screen.addView(busy,new FrameLayout.LayoutParams(dp(38),dp(38),Gravity.CENTER));
        MediaController controller=new MediaController(this);
        player.setMediaController(controller);controller.setAnchorView(screen);
        state.setText("加载中…");playButton.setText("加载中…");
        player.setOnPreparedListener(mp->{
            if(token!=generation)return;
            busy.setVisibility(View.GONE);ready=true;media=mp;
            if(mp.getDuration()>0)prefs.edit().putInt("duration"+id(f),mp.getDuration()/1000).apply();
            state.setText("轻触画面控制");playButton.setText("播放 / 暂停");
            prefs.edit().putLong("t"+id(f),System.currentTimeMillis()).remove("done"+id(f)).apply();
            if(from>0&&from<mp.getDuration()-2000)player.seekTo(from);
            if(active){player.start();if(prefs.getFloat("speed",1f)!=1f)applySpeed();}
            main.removeCallbacks(checkpoint);main.postDelayed(checkpoint,4000);
        });
        player.setOnCompletionListener(mp->{
            if(token!=generation)return;
            ended=true;playButton.setText("重新播放");state.setText("已播完");prefs.edit().remove("p"+id(f)).putBoolean("done"+id(f),true).apply();
            main.removeCallbacks(checkpoint);
            JSONObject upcoming=next(f);
            boolean advance=Playback.advance(prefs.getBoolean("auto",false),active,upcoming!=null,stopAfter,sleepAt,SystemClock.elapsedRealtime());
            stopAfter=false;timerButton.setText(timerLabel());
            if(advance)main.post(()->{if(token==generation&&active&&ended&&(sleepAt==0||SystemClock.elapsedRealtime()<sleepAt))jump(upcoming);});
            else setFull(false);
        });
        player.setOnErrorListener((mp,a,b)->{if(token==generation)failed();return true;});
        String src=manualSource==null?prefs.getString("url"+id(f),f.optString("url")):manualSource;
        try{player.setVideoURI(Uri.parse(src));}
        catch(SecurityException|IllegalArgumentException e){failed();return;}
        main.postDelayed(()->{if(token==generation&&!ready)failed();},35000);
    }
    void failed(){
        release();setFull(false);screen.removeAllViews();cover(screen,selected,W);
        playButton.setText("重试");state.setText("加载失败，请重试");
        toast(local(selected)?"视频不可读或格式不支持，请检查原文件":"请点击换源选择其他线路");
    }
    void save(){
        if(video!=null&&ready&&!ended){
            int at=video.getCurrentPosition();
            if(at>0)prefs.edit().putInt("p"+id(selected),at).apply();
        }
    }
    void release(){
        save();generation++;main.removeCallbacks(checkpoint);
        if(video!=null)video.stopPlayback();
        video=null;media=null;ready=false;
    }
    @Override protected void onResume(){super.onResume();active=true;seasons.resume();Updates.check(this,false);}
    @Override protected void onPause(){
        active=false;seasons.pause();save();if(video!=null&&video.isPlaying())video.pause();super.onPause();
    }
    @Override protected void onStop(){if(video!=null)release();super.onStop();}
    @Override protected void onRestart(){
        super.onRestart();if(playingPage){setFull(false);watch(selected,false);}
    }
    @Override protected void onDestroy(){seasons.close();release();main.removeCallbacksAndMessages(null);super.onDestroy();}
    void back(){
        if(!playingPage&&section.equals("追番")){
            if(!seasons.query.isEmpty()){seasons.query="";home();}else finish();
            return;
        }
        if(fullscreen){setFull(false);return;}
        if(playingPage){stopAfter=false;release();home();ScrollView list=scroll;list.post(()->list.scrollTo(0,listOffset));return;}
        if(section.equals("本地")&&seriesFilter!=null){seriesFilter=null;query="";filter="全部";home();return;}
        if(!query.isEmpty()||!filter.equals("全部")||!section.equals("发现")){query="";filter="全部";section="发现";home();return;}
        finish();
    }
    @Override public void onBackPressed(){back();}
    void refresh(){
        if(syncing)return;
        syncing=true;home();
        List<JSONObject> remote=new ArrayList<>(films.subList(0,builtIns));
        new Thread(()->{
            int n=0;
            for(JSONObject f:remote){
                if(isFinishing()||isDestroyed())return;
                HttpURLConnection c=null;
                try{
                    c=(HttpURLConnection)new URL("https://archive.org/metadata/"+id(f)).openConnection();
                    c.setConnectTimeout(7000);c.setReadTimeout(9000);c.setInstanceFollowRedirects(false);
                    c.setRequestProperty("User-Agent","Aster/0.3.0 (Android open film catalog)");
                    if(c.getResponseCode()!=200)continue;
                    JSONObject data=new JSONObject(read(c.getInputStream()));
                    String license=data.getJSONObject("metadata").getString("licenseurl").replace("http:","https:");
                    if(!license.equals(f.optString("license")))continue;
                    JSONArray files=data.getJSONArray("files");long size=Long.MAX_VALUE;String file=null;
                    for(int i=0;i<files.length();i++){
                        JSONObject v=files.getJSONObject(i);String name=v.optString("name");
                        long bytes=v.optLong("size",0);
                        if(!name.endsWith(".mp4")||name.contains("/")||name.contains("surround")||bytes<=0||bytes>size)continue;
                        if(Math.abs(v.optDouble("length",0)-f.optInt("seconds"))>3)continue;
                        if(bytes==size&&!name.endsWith(".ia.mp4"))continue;
                        file=name;size=bytes;
                    }
                    if(file!=null){
                        String src="https://archive.org/download/"+id(f)+"/"+Uri.encode(file);
                        prefs.edit().putString("url"+id(f),src).apply();n++;
                    }
                }catch(Exception ignored){/* 保留上次成功的地址。 */}finally{if(c!=null)c.disconnect();}
            }
            int count=n;
            main.post(()->{syncing=false;if(isDestroyed()||isFinishing())return;
                if(!playingPage)home();
                toast("已核对 "+count+" / "+remote.size()+" 部，未更新的保留原地址");
            });
        }).start();
    }
}
