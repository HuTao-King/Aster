package app.hutaoking.mellow;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import static app.hutaoking.mellow.MainActivity.*;

final class SeasonView {
    final MainActivity a;
    final SharedPreferences prefs;
    final ExecutorService work=Executors.newFixedThreadPool(2);
    final ThreadPoolExecutor posters=new ThreadPoolExecutor(3,3,20,TimeUnit.SECONDS,
        new ArrayBlockingQueue<Runnable>(40),new ThreadPoolExecutor.DiscardOldestPolicy());
    final LruCache<String,Bitmap> covers=new LruCache<String,Bitmap>(6*1024*1024){
        protected int sizeOf(String key,Bitmap b){return b.getByteCount();}
    };
    final List<Series.Entry> visible=new ArrayList<>();
    volatile JSONObject backups=new JSONObject(),first=new JSONObject();
    final ExecutorService launch=Executors.newSingleThreadExecutor();
    final Handler ui=new Handler(Looper.getMainLooper());
    int tab=3;
    LinearLayout feature;
    volatile Set<Long> multiple;
    String query="";
    final List<JSONObject> extra=new ArrayList<>();
    void openSearch(String text,JSONObject item){
        JSONArray options=new JSONArray();
        if(item!=null)options.put(item);
        String payload=new JSONArray().put(text).put(-1).put(0).put("").put(options).put(new JSONArray()).toString();
        a.startActivity(new Intent(a,AsterPlayer.class).putExtra("data",payload));
    }
    ListView list;
    TextView status,refresh;
    BaseAdapter adapter;
    boolean busy;
    final Runnable tick=new Runnable(){
        public void run(){update(false);ui.postDelayed(this,Series.PERIOD);}
    };
    SeasonView(MainActivity activity){a=activity;prefs=a.getSharedPreferences("series",0);}
    boolean shown(){return a.section.equals("追番")&&!a.playingPage&&!a.isDestroyed();}
    void resume(){ui.removeCallbacks(tick);ui.post(tick);}
    void pause(){ui.removeCallbacks(tick);}
    void close(){launch.shutdownNow();work.shutdownNow();posters.shutdownNow();ui.removeCallbacksAndMessages(null);}
    void update(boolean manual){
        if(busy||a.isDestroyed())return;
        busy=true;
        if(shown()&&refresh!=null)refresh.setText("更新中");
        work.execute(()->{
            try{Series.load(a);
                if(backups.length()==0)backups=new JSONObject(a.read(a.getAssets().open("covers.json")));
                if(first.length()==0)first=new JSONObject(a.read(a.getAssets().open("first.json")));
                if(multiple==null){
                    Set<Long> ids=new HashSet<>();
                    alternatives(0,0);
                    for(Map.Entry<Long,LinkedHashMap<String,String>> entry:links.entrySet()){
                        if(entry.getKey()>=0)continue;
                        for(String url:entry.getValue().keySet())
                            if(supported(url))ids.add(-entry.getKey());
                    }
                    multiple=ids;
                }
ui.post(()->{if(shown()&&visible.isEmpty())render();});}
            catch(Exception ignored){}
            Series.sync(a.getApplicationContext(),manual,false);
            ui.post(()->{
                busy=false;
                if(shown()){
                    refresh.setText("刷新");
                    render();
                    if(manual&&!Series.error)a.toast(Series.updating.get()?"正在核对目录":"目录已更新");
                }
            });
        });
    }
    void show(){
        if(extra.isEmpty())try{
            JSONArray rows=new JSONArray(a.read(a.getAssets().open("directory-index.json")));
            for(int n=0;n<rows.length();n++)extra.add(rows.getJSONObject(n));
        }catch(Exception ignored){}
        LinearLayout top=a.box(a.root,false);a.pad(top,16,8);
        LinearLayout header=a.box(top,true);
        ImageView icon=new ImageView(a);icon.setImageDrawable(a.getApplicationInfo().loadIcon(a.getPackageManager()));
        header.addView(icon,a.dp(38),a.dp(38));a.gap(header,9);
        TextView brand=a.text(header,"Aster",23,FG);brand.setSingleLine(true);a.grow(brand);
        
        a.pad(a.action(header,"检查更新",false,()->Updates.check(a,true)),8,6);a.gap(header,6);
        refresh=a.action(header,busy?"更新中":"刷新",false,()->update(true));a.pad(refresh,8,6);
        a.gap(top,10);
        EditText input=new EditText(a);input.setSingleLine(true);input.setText(query);input.setHint("搜番名或关键词");input.setHintTextColor(SUB);
        input.setTextSize(15);input.setTextColor(FG);a.pad(input,14,10);a.bg(input,PANEL,16);LinearLayout searchRow=a.box(top,true);searchRow.addView(input);a.grow(input);a.gap(searchRow,8);
        Runnable search=()->{
            String text=input.getText().toString().trim();
            if(text.isEmpty()){a.toast("请输入番名");return;}
            if(text.length()>180){a.toast("番名过长");return;}
            openSearch(text,null);
        };
        a.action(searchRow,"在线搜",true,search);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v,action,event)->{
            if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)return false;
            search.run();return true;
        });
        a.gap(top,8);
        LinearLayout filters=a.box(top,true);
        String[] labels={"首页","番剧","国创","在追","多源"};
        for(int i=0;i<labels.length;i++){
            final int value=new int[]{3,0,1,2,4}[i];
            TextView chip=a.action(filters,labels[i],false,()->{
                tab=value;style(filters);render();list.setSelection(0);
            });
            chip.setTag(value);a.pad(chip,1,6);a.grow(chip);a.gap(filters,4);
        }
        style(filters);a.gap(top,6);
        status=a.text(top,"读取目录中…",12,SUB);
        list=new ListView(a);list.setDivider(null);list.setVerticalScrollBarEnabled(false);a.pad(list,16,0);
        a.root.addView(list,new LinearLayout.LayoutParams(W,0,1));
        adapter=new BaseAdapter(){
            public int getCount(){return visible.size();}
            public Series.Entry getItem(int i){return visible.get(i);}
            public long getItemId(int i){return getItem(i).id;}
            public View getView(int i,View reuse,ViewGroup parent){
                Card card=reuse==null?new Card():(Card)reuse.getTag();card.bind(getItem(i));return card.line;
            }
        };
        feature=a.box(null,false);
        list.addHeaderView(feature,null,false);
        list.setAdapter(adapter);list.setOnItemClickListener((p,v,i,id)->{if(i>0&&i<=visible.size())details(visible.get(i-1));});
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence t,int i,int c,int n){}
            public void onTextChanged(CharSequence t,int i,int c,int n){}
            public void afterTextChanged(Editable text){query=text.toString();render();list.setSelection(0);}
        });
        a.root.setFocusableInTouchMode(true);a.root.requestFocus();render();
    }
    void style(LinearLayout bar){
        for(int i=0;i<5;i++){
            TextView t=(TextView)bar.getChildAt(2*i);a.bg(t,(int)t.getTag()==tab?0xff532930:BG,14);
            t.setTextColor((int)t.getTag()==tab?LILAC:SUB);t.setSelected((int)t.getTag()==tab);
        }
    }
    boolean following(Series.Entry e){return prefs.contains("follow"+e.id);}
    boolean unread(Series.Entry e){return following(e)&&!e.info.equals(prefs.getString("follow"+e.id,""));}
    void render(){
        Series.Snapshot snap=Series.current;
        if(snap==null){if(Series.error)status.setText("目录读取失败，请刷新");return;}
        visible.clear();
        String q=Series.searchKey(query);
        Set<Long> seen=new HashSet<>();
        for(int type:new int[]{1,4}){
            if(tab<2&&q.isEmpty()&&type!=(tab==0?1:4))continue;
            for(Series.Entry e:snap.group(type)){
                if(q.isEmpty()&&tab==2&&!following(e))continue;
                if(q.isEmpty()&&tab==4&&(multiple==null||!multiple.contains(e.id)))continue;
                if(e.key.contains(q)&&seen.add(e.id))visible.add(e);
            }
        }
        if(q.isEmpty()&&tab==2)Collections.sort(visible,(x,y)->Boolean.compare(unread(y),unread(x)));
        String when=new java.text.SimpleDateFormat("MM-dd HH:mm",Locale.ROOT).format(new Date(snap.time));
        String count=visible.isEmpty()?(tab==2&&q.isEmpty()?"点开番剧即可追番":q.isEmpty()?"没有匹配的番剧":"本地未找到，试试在线搜"):visible.size()+" 条";
        status.setText((Series.error?"同步失败，显示缓存  ":!q.isEmpty()&&tab!=2? "番剧与国创  ":"")+count+"   /   "+when);
        feature.removeAllViews();
        if(!q.isEmpty()){
            int countExtra=0;
            for(JSONObject item:extra){
                String name=item.optString("name");
                boolean match=Series.searchKey(name).contains(q);
                JSONArray aliases=item.optJSONArray("aliases");
                if(aliases!=null)for(int n=0;n<aliases.length();n++)match|=Series.searchKey(aliases.optString(n)).contains(q);
                if(!match)continue;
                countExtra++;
                TextView hit=a.action(feature,name+"    全 "+item.optInt("episodes")+" 集",false,()->openSearch(name,item));
                hit.setLayoutParams(new LinearLayout.LayoutParams(W,H));a.gap(feature,8);
            }
            if(countExtra>0)status.setText("本地片库  "+(visible.size()+countExtra)+" 条");
        }
        if(tab==3&&q.isEmpty()){
            status.setText((Series.error?"同步失败，显示缓存  ":"更新于  ")+when);
            drawHome(snap);
        }
        adapter.notifyDataSetChanged();
    }
    void rail(String title,List<Series.Entry> rows){
        if(rows.isEmpty())return;
        a.text(feature,title,19,FG);a.gap(feature,10);
        HorizontalScrollView scroll=new HorizontalScrollView(a);
        scroll.setHorizontalScrollBarEnabled(false);feature.addView(scroll,W,H);
        LinearLayout strip=a.box(null,true);strip.setGravity(Gravity.TOP);scroll.addView(strip,H,H);
        for(Series.Entry e:rows.subList(0,Math.min(rows.size(),10))){
            LinearLayout col=a.box(null,false);strip.addView(col,a.dp(120),H);
            ImageView poster=new ImageView(a);a.bg(poster,PANEL,12);poster.setClipToOutline(true);
            poster.setScaleType(ImageView.ScaleType.CENTER_CROP);col.addView(poster,W,a.dp(160));loadPoster(poster,e);
            a.gap(col,6);TextView name=a.text(col,e.title,14,FG);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);
            TextView sub=a.text(col,e.info,12,LILAC);sub.setSingleLine(true);
            col.setOnClickListener(v->details(e));a.gap(strip,12);
        }
        a.gap(feature,16);
    }
    void drawHome(Series.Snapshot snap){
        if(a.builtIns>0){
            JSONObject pick=a.films.get((int)(((System.currentTimeMillis()+28800000)/86400000)%a.builtIns));
            FrameLayout frame=new FrameLayout(a);feature.addView(frame,W,a.dp(188));a.bg(frame,PANEL,18);frame.setClipToOutline(true);
            a.cover(frame,pick,W);
            View shade=new View(a);shade.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0,0x30101020,0xf5101020}));frame.addView(shade,W,W);
            LinearLayout label=a.box(null,false);a.pad(label,16,14);
            a.text(label,"今日短片    /    "+pick.optString("tag"),13,LIME);
            a.text(label,pick.optString("title")+"   ▶",22,FG).setSingleLine(true);
            frame.addView(label,new FrameLayout.LayoutParams(W,H,Gravity.BOTTOM));
            frame.setOnClickListener(v->a.watch(pick,true));a.gap(feature,16);
        }
        Map<String,?> saved=prefs.getAll();
        List<Series.Entry> recent=new ArrayList<>(),news=new ArrayList<>();
        for(Series.Entry e:visible){
            if(saved.containsKey("played"+e.id))recent.add(e);
            if(saved.containsKey("follow"+e.id)&&unread(e))news.add(e);
        }
        Collections.sort(recent,(x,y)->Long.compare(prefs.getLong("played"+y.id,0),prefs.getLong("played"+x.id,0)));
        rail("最近观看",recent);rail("追番有更新",news);
        List<Series.Entry> other=new ArrayList<>();
        if(multiple!=null)for(Series.Entry e:visible)if(multiple.contains(e.id)){other.add(e);if(other.size()==10)break;}
        rail("多平台可选",other);rail("国创更新",snap.china);
        a.text(feature,"番剧更新",19,FG);
        visible.clear();visible.addAll(snap.anime);
    }
    final class Card {
        final LinearLayout line=a.box(null,true);
        final ImageView cover=new ImageView(a);
        final TextView title,sub,meta;
        Card(){
            line.setTag(this);a.pad(line,0,8);a.bg(cover,PANEL,13);cover.setClipToOutline(true);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);line.addView(cover,a.dp(80),a.dp(108));a.gap(line,14);
            LinearLayout col=a.box(line,false);a.grow(col);
            title=a.text(col,"",16,FG);title.setTypeface(Typeface.DEFAULT_BOLD);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
            sub=a.text(col,"",13,SUB);sub.setSingleLine(true);sub.setEllipsize(TextUtils.TruncateAt.END);
            a.gap(col,6);meta=a.text(col,"",13,LIME);meta.setSingleLine(true);
        }
        void bind(Series.Entry e){
            title.setText(e.title);sub.setText(e.sub);sub.setVisibility(e.sub.isEmpty()?View.GONE:View.VISIBLE);
            meta.setText((unread(e)?"有更新   ":following(e)?"在追   ":"")+e.info+"   "+e.badge);
            loadPoster(cover,e);
        }
    }
    static boolean supported(String url){
        return url.startsWith("https://www.youtube.com/playlist?")||url.startsWith("https://www.youtube.com/watch?");
    }
    Bitmap decode(byte[] raw){
        BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(raw,0,raw.length,opt);
        if(opt.outWidth<30||opt.outHeight<30||opt.outWidth>10000||opt.outHeight>10000)return null;
        opt.inJustDecodeBounds=false;opt.inSampleSize=1;
        while(opt.outWidth/opt.inSampleSize>540||opt.outHeight/opt.inSampleSize>720)opt.inSampleSize*=2;
        return BitmapFactory.decodeByteArray(raw,0,raw.length,opt);
    }
    Bitmap fetchPoster(Series.Entry e){
        String offline=backups.optString(String.valueOf(e.id),"");
        if(!offline.isEmpty())try{
            Bitmap b=decode(android.util.Base64.decode(offline,0));if(b!=null)return b;
        }catch(Exception ignored){}
        String url=e.cover.replaceFirst("^http:","https:").split("@",2)[0];
        if(!url.matches("https://i[0-9]+[.]hdslb[.]com/bfs/[^?#]+"))return null;
        File disk=new File(a.getCacheDir(),"poster-"+Math.floorMod(url.hashCode(),160));
        try(DataInputStream in=new DataInputStream(new FileInputStream(disk))){
            if(in.readUTF().equals(url)){
                Bitmap b=decode(Delta.read(in,2000000));if(b!=null)return b;
            }
        }catch(IOException ignored){}
        for(String end:new String[]{"@240w_320h_1c.webp","@240w_320h.jpg",""}){
            if(Thread.currentThread().isInterrupted())break;
            HttpURLConnection c=null;
            try{
                c=(HttpURLConnection)new URL(url+end).openConnection();
                c.setConnectTimeout(4000);c.setReadTimeout(5500);c.setInstanceFollowRedirects(false);
                if(c.getResponseCode()!=200)continue;
                byte[] raw=Delta.read(c.getInputStream(),2000000);
                Bitmap image=decode(raw);if(image==null)continue;
                if(raw.length<180000)try(DataOutputStream out=new DataOutputStream(new FileOutputStream(disk))){
                    out.writeUTF(url);out.write(raw);
                }catch(IOException ignored){}
                return image;
            }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
        }
        return null;
    }
    void loadPoster(ImageView cover,Series.Entry e){
        String key=e.id+"|"+e.cover;
        cover.setTag(key);cover.setContentDescription(e.title);
        Bitmap hit=covers.get(key);cover.setImageBitmap(hit);if(hit!=null)return;
        cover.setImageDrawable(a.getApplicationInfo().loadIcon(a.getPackageManager()));
        posters.execute(()->{
            Bitmap b=covers.get(key);if(b==null)b=fetchPoster(e);
            if(b==null)return;
            final Bitmap image=b;covers.put(key,image);
            ui.post(()->{if(shown()&&key.equals(cover.getTag()))cover.setImageBitmap(image);});
        });
    }
    volatile Map<Long,LinkedHashMap<String,String>> links;
    synchronized Map<String,String> alternatives(long season,long media)throws IOException{
        if(links==null)links=SourceLinks.load(Updates.asset(a,"sources.tsv"));
        Map<String,String> matched=links.get(media>0?media:-season);if(matched==null)matched=links.get(-season);
        return matched==null?Collections.emptyMap():matched;
    }
    void playInside(Series.Entry e,long ep,String label,long media,JSONArray episodes){
        JSONArray snapshot=new JSONArray();
        for(int i=0;i<episodes.length();i++)snapshot.put(episodes.opt(i));
        launch.execute(()->{
            try{
                JSONArray choices=new JSONArray();
                try{
                    for(Map.Entry<String,String> item:alternatives(e.id,media).entrySet()){
                        if(supported(item.getKey()))choices.put(new JSONObject().put("name",item.getValue()).put("page",item.getKey()));
                    }
                }catch(IOException ignored){}
                if(first.length()==0)try{first=new JSONObject(a.read(a.getAssets().open("first.json")));}catch(Exception ignored){}
                choices.put(new JSONObject().put("first",first.optLong(String.valueOf(e.id),0)));
                String payload=new JSONArray().put(e.title).put(e.id).put(ep).put(label).put(choices).put(snapshot).toString();
                ui.post(()->{
                    if(a.isDestroyed()||!a.active)return;
                    a.startActivity(new Intent(a,AsterPlayer.class).putExtra("data",payload));
                    if(ep>0)prefs.edit().putLong("played"+e.id,System.currentTimeMillis()).putLong("lastEp"+e.id,ep).putString("lastTitle"+e.id,label).apply();
                });
            }catch(Exception ex){ui.post(()->a.toast("加载失败，请重试"));}
        });
    }
    void details(Series.Entry e){
        long[] media={prefs.getLong("media"+e.id,0)};
        JSONArray playlist=new JSONArray();
        boolean followed=following(e);
        LinearLayout body=a.box(null,false);a.pad(body,18,10);body.setBackgroundColor(BG);
        LinearLayout intro=a.box(body,true);ImageView art=new ImageView(a);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);a.bg(art,PANEL,12);art.setClipToOutline(true);
        intro.addView(art,a.dp(80),a.dp(108));loadPoster(art,e);a.gap(intro,14);
        LinearLayout meta=a.box(intro,false);a.grow(meta);
        TextView name=a.text(meta,e.title,19,FG);name.setMaxLines(3);name.setEllipsize(TextUtils.TruncateAt.END);a.gap(meta,4);
        TextView info=a.text(meta,e.info+"  "+e.badge+"\n正在读取选集…",14,SUB);
        a.gap(body,12);TextView go=a.action(body,"播放与换源",true,()->playInside(e,0,e.title,media[0],playlist));go.setLayoutParams(new LinearLayout.LayoutParams(W,H));
        a.gap(body,8);
        ListView episodes=new ListView(a);episodes.setDivider(null);
        body.addView(episodes,W,Math.min(a.dp(260),a.getResources().getDisplayMetrics().heightPixels/3));
        AlertDialog dialog=new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert).setView(body)
          .setPositiveButton("继续播放",null)
          .setNeutralButton(followed?"取消追番":"追番",(d,w)->{
              SharedPreferences.Editor edit=prefs.edit();
              if(followed)edit.remove("follow"+e.id);else edit.putString("follow"+e.id,e.info);
              edit.apply();render();
          }).setNegativeButton("关闭",null).show();
        Button resume=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        boolean prior=prefs.getLong("lastEp"+e.id,0)>0;
        if(!prior)resume.setVisibility(View.GONE);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(LILAC);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(SUB);resume.setTextColor(LIME);
        dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        if(a.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE){
            intro.setVisibility(View.GONE);
        }
        resume.setOnClickListener(v->playInside(e,prefs.getLong("lastEp"+e.id,0),prefs.getString("lastTitle"+e.id,""),media[0],playlist));
        work.execute(()->{
            try{
                JSONObject data=Series.request("view/web/season?season_id="+e.id).getJSONObject("result");
                JSONArray array=data.getJSONArray("episodes");
                ArrayList<String> labels=new ArrayList<>();
                ArrayList<Long> ids=new ArrayList<>();

                for(int i=array.length()-1;i>=0;i--){
                    JSONObject v=array.optJSONObject(i);if(v==null)continue;
                    long key=v.optLong("ep_id",v.optLong("id"));if(key<=0)continue;
                    String t=v.optString("title");if(t.matches("[0-9]+"))t="第 "+t+" 话";
                    labels.add(t+"  "+v.optString("long_title")+"  "+v.optString("badge"));ids.add(key);
                }
                if(ids.isEmpty())throw new IOException();
                ui.post(()->{
                    if(!dialog.isShowing()||a.isDestroyed())return;
                    if(unread(e)){prefs.edit().putString("follow"+e.id,e.info).apply();render();}
                    media[0]=data.optLong("media_id",media[0]);
                    prefs.edit().putLong("media"+e.id,media[0]).apply();
                    for(int i=0;i<labels.size()&&i<1500;i++){
                        String text=labels.get(i);
                        playlist.put(new JSONArray().put(ids.get(i).longValue()).put(text.substring(0,Math.min(text.length(),90))));
                    }
                    info.setText(e.info+"  "+e.badge+"\n最新在前");
                    episodes.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_list_item_1,labels){
                        @Override public View getView(int i,View recycled,ViewGroup parent){
                            TextView t=(TextView)super.getView(i,recycled,parent);
                            a.pad(t,10,12);t.setMinHeight(a.dp(48));t.setTextColor(FG);t.setTextSize(14);t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);return t;
                        }
                    });
                    episodes.setOnItemClickListener((p,v,i,id)->playInside(e,ids.get(i),labels.get(i),media[0],playlist));
                });
            }catch(Exception ex){ui.post(()->{if(dialog.isShowing())info.setText("选集暂时不可用，仍可换源");});}
        });
    }
}
