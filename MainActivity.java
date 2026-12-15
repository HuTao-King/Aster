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
    String section="发现", query="";
    JSONObject selected;
    VideoView video;
    TextView state,playButton;
    boolean ready,ended,playingPage,fullscreen,syncing;
    int generation;
    final Handler main=new Handler(Looper.getMainLooper());
    final Runnable checkpoint=new Runnable(){public void run(){
        if(video!=null){save();main.postDelayed(this,4000);}
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("shelf",MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        try{
            JSONArray a=new JSONArray(read(getAssets().open("catalog.json")));
            for(int i=0;i<a.length();i++){
                JSONObject f=a.getJSONObject(i);
                films.add(f);
                byte[] data=Base64.decode(f.getString("cover"),Base64.DEFAULT);
                art.put(id(f),BitmapFactory.decodeByteArray(data,0,data.length));
            }
        }catch(Exception e){toast("片库读取失败");}
        home();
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
    void home(){
        playingPage=false;selected=null;page();
        LinearLayout p=scroller();
        LinearLayout bar=box(p,true);
        grow(text(bar,"帧屿",28,FG));
        action(bar,syncing?"采集中…":"更新片源",false,this::refresh);
        gap(p,14);
        EditText input=new EditText(this);input.setText(query);input.setSingleLine(true);
        input.setTextColor(FG);input.setHintTextColor(SUB);input.setHint("搜索中文名、英文名或类型");
        input.setTextSize(15);bg(input,PANEL,14);pad(input,16,12);p.addView(input,W,H);
        input.addTextChangedListener(new TextWatcher(){
            public void afterTextChanged(Editable e){query=e.toString();render();}
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
        });
        content=box(p,false);
        LinearLayout nav=box(root,true);pad(nav,12,10);
        for(String s:new String[]{"发现","收藏","历史"}){
            grow(action(nav,s,section.equals(s),()->{section=s;query="";home();}));gap(nav,4);
        }
        root.setFocusableInTouchMode(true);root.requestFocus();render();
    }
    int pos(JSONObject f){return prefs.getInt("p"+id(f),0);}
    long stamp(JSONObject f){return prefs.getLong("t"+id(f),0);}
    boolean favorite(JSONObject f){return prefs.getBoolean("f"+id(f),false);}
    void render(){
        content.removeAllViews();gap(content,18);
        ArrayList<JSONObject> list=new ArrayList<>();
        for(JSONObject f:films){
            if(section.equals("收藏")&&!favorite(f)||section.equals("历史")&&stamp(f)==0)continue;
            if(!(f.optString("title")+f.optString("en")+f.optString("tag")).toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT)))continue;
            list.add(f);
        }
        if(section.equals("历史"))Collections.sort(list,(a,b)->Long.compare(stamp(b),stamp(a)));
        boolean hero=section.equals("发现")&&query.trim().isEmpty()&&!list.isEmpty();
        if(hero){
            JSONObject current=list.get(0);
            for(JSONObject f:list)if(pos(f)>0&&(pos(current)==0||stamp(f)>stamp(current)))current=f;
            final JSONObject pick=current;
            FrameLayout frame=new FrameLayout(this);content.addView(frame,W,dp(204));bg(frame,PANEL,20);frame.setClipToOutline(true);
            cover(frame,pick,W);
            View shade=new View(this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00111122,0x40111122,0xfa141224}));frame.addView(shade,W,W);
            LinearLayout caption=box(null,false);pad(caption,16,14);
            text(caption,pos(pick)>0?"继续观看   "+time(pos(pick)/1000):"今日推荐",13,LIME);
            text(caption,pick.optString("title")+"   ▶",24,FG);
            frame.addView(caption,new FrameLayout.LayoutParams(W,H,Gravity.BOTTOM));
            frame.setOnClickListener(v->watch(pick,true));
            gap(content,20);
        }
        text(content,(query.trim().isEmpty()?section.equals("发现")?"开放动画":section:"搜索结果")+"  "+list.size(),19,FG);
        gap(content,10);
        if(list.isEmpty())text(content,query.trim().isEmpty()?"这里还没有影片":"没有找到相关影片",15,SUB);
        LinearLayout row=null;
        for(int i=0;i<list.size();i++){
            JSONObject f=list.get(i);
            if(i%2==0)row=box(content,true);else gap(row,12);
            LinearLayout card=box(row,false);grow(card);
            cover(card,f,102);gap(card,6);
            text(card,f.optString("title"),16,FG).setSingleLine(true);
            text(card,(pos(f)>0?"上次 "+time(pos(f)/1000):f.optString("tag"))+"  /  "+time(f.optInt("seconds")),12,SUB);
            gap(card,18);card.setOnClickListener(v->watch(f,false));
        }
        if(list.size()%2==1){gap(row,12);grow(box(row,false));}
        text(content,"Blender 开放电影  /  Internet Archive",12,SUB);
    }
    void cover(ViewGroup p,JSONObject f,int h){
        ImageView img=new ImageView(this);img.setImageBitmap(art.get(id(f)));img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg(img,PANEL,14);img.setClipToOutline(true);p.addView(img,W,h<0?W:dp(h));
    }
    FrameLayout screen;
    LinearLayout controls;
    boolean active;
    void watch(JSONObject f,boolean start){
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
        selected=f;playingPage=true;page();
        screen=new FrameLayout(this);screen.setBackgroundColor(Color.BLACK);root.addView(screen,W,dp(225));
        cover(screen,f,W);
        controls=box(root,true);pad(controls,8,6);
        action(controls,"‹ 返回",false,this::back);
        state=text(controls,"",13,SUB);grow(state);state.setGravity(Gravity.CENTER);
        action(controls,"全屏",false,()->{if(video==null)play(true);setFull(true);});
        LinearLayout p=scroller();
        text(p,f.optString("title"),26,FG);text(p,f.optString("en")+"   /   "+time(f.optInt("seconds")),14,LILAC);
        gap(p,14);TextView summary=text(p,f.optString("desc"),15,FG);summary.setLineSpacing(dp(4),1);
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
        gap(p,24);text(p,"影片出处",18,FG);gap(p,6);
        text(p,f.optString("creator"),14,SUB);
        text(p,"影片由 Internet Archive 提供，封面取自影片截图并裁切展示。",13,SUB);
        gap(p,8);
        LinearLayout links=box(p,true);
        action(links,"查看原片 ↗",false,()->open("https://archive.org/details/"+id(f)));gap(links,8);
        action(links,"署名许可 ↗",false,()->open(f.optString("license")));
        gap(p,22);text(p,"接着看",18,FG);
        for(JSONObject other:films)if(other!=f){
            gap(p,8);
            TextView item=action(p,other.optString("title")+"   /   "+time(other.optInt("seconds")),false,()->{release();watch(other,false);});
            item.setLayoutParams(new LinearLayout.LayoutParams(W,H));
        }
        if(start)play(true);
    }
    void open(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(ActivityNotFoundException e){toast("未找到浏览器");}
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
            busy.setVisibility(View.GONE);ready=true;
            state.setText("轻触画面控制");playButton.setText("播放 / 暂停");
            prefs.edit().putLong("t"+id(f),System.currentTimeMillis()).apply();
            if(from>0&&from<mp.getDuration()-2000)player.seekTo(from);
            if(active)player.start();
            main.removeCallbacks(checkpoint);main.postDelayed(checkpoint,4000);
        });
        player.setOnCompletionListener(mp->{
            if(token!=generation)return;
            ended=true;playButton.setText("重新播放");state.setText("已播完");prefs.edit().remove("p"+id(f)).apply();
            setFull(false);main.removeCallbacks(checkpoint);
        });
        player.setOnErrorListener((mp,a,b)->{if(token==generation)failed();return true;});
        String src=prefs.getString("url"+id(f),f.optString("url"));
        player.setVideoURI(Uri.parse(src));
        main.postDelayed(()->{if(token==generation&&!ready)failed();},35000);
    }
    void failed(){
        release();setFull(false);screen.removeAllViews();cover(screen,selected,W);
        playButton.setText("重试");state.setText("加载失败，请重试");
        toast("请检查网络或更新片源，也可打开原片");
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
        video=null;ready=false;
    }
    @Override protected void onResume(){super.onResume();active=true;}
    @Override protected void onPause(){
        active=false;save();if(video!=null&&video.isPlaying())video.pause();super.onPause();
    }
    @Override protected void onStop(){if(video!=null)release();super.onStop();}
    @Override protected void onRestart(){
        super.onRestart();if(playingPage){setFull(false);watch(selected,false);}
    }
    @Override protected void onDestroy(){release();super.onDestroy();}
    void back(){
        if(fullscreen){setFull(false);return;}
        if(playingPage){release();home();return;}
        if(!query.isEmpty()||!section.equals("发现")){query="";section="发现";home();return;}
        finish();
    }
    @Override public void onBackPressed(){back();}
    void refresh(){
        if(syncing)return;
        syncing=true;home();
        new Thread(()->{
            int n=0;
            for(JSONObject f:films){
                if(isFinishing()||isDestroyed())return;
                HttpURLConnection c=null;
                try{
                    c=(HttpURLConnection)new URL("https://archive.org/metadata/"+id(f)).openConnection();
                    c.setConnectTimeout(7000);c.setReadTimeout(9000);c.setInstanceFollowRedirects(false);
                    c.setRequestProperty("User-Agent","MellowAnime/0.1 (Android open film catalog)");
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
                toast("已核对 "+count+" / "+films.size()+" 部，未更新的保留原地址");
            });
        }).start();
    }
}
