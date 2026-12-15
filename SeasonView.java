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
    final Handler ui=new Handler(Looper.getMainLooper());
    int tab=0;
    String query="";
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
    void close(){work.shutdownNow();posters.shutdownNow();ui.removeCallbacksAndMessages(null);}
    void update(boolean manual){
        if(busy||a.isDestroyed())return;
        busy=true;
        if(shown()&&refresh!=null)refresh.setText("更新中");
        work.execute(()->{
            try{Series.load(a);ui.post(()->{if(shown()&&visible.isEmpty())render();});}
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
        LinearLayout top=a.box(a.root,false);a.pad(top,16,8);
        LinearLayout header=a.box(top,true);
        a.grow(a.text(header,"Aster",27,FG));
        a.text(header,"哔哩哔哩  ",13,SUB);
        refresh=a.action(header,busy?"更新中":"刷新",false,()->update(true));
        a.gap(top,10);
        EditText input=new EditText(a);input.setSingleLine(true);input.setText(query);input.setHint("搜番名或关键词");input.setHintTextColor(SUB);
        input.setTextSize(15);input.setTextColor(FG);a.pad(input,14,10);a.bg(input,PANEL,14);top.addView(input,W,H);
        a.gap(top,8);
        LinearLayout filters=a.box(top,true);
        String[] labels={"番剧","国创","在追"};
        for(int i=0;i<labels.length;i++){
            final int value=i;
            TextView chip=a.action(filters,labels[i],false,()->{
                tab=value;style(filters);render();list.setSelection(0);
            });
            a.pad(chip,8,6);a.grow(chip);a.gap(filters,4);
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
        list.setAdapter(adapter);list.setOnItemClickListener((p,v,i,id)->details(visible.get(i)));
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence t,int i,int c,int n){}
            public void onTextChanged(CharSequence t,int i,int c,int n){}
            public void afterTextChanged(Editable text){query=text.toString();render();list.setSelection(0);}
        });
        a.root.setFocusableInTouchMode(true);a.root.requestFocus();render();
    }
    void style(LinearLayout bar){
        for(int i=0;i<3;i++){
            TextView t=(TextView)bar.getChildAt(2*i);a.bg(t,i==tab?0xff352b51:BG,12);
            t.setTextColor(i==tab?LILAC:SUB);t.setSelected(i==tab);
        }
    }
    boolean following(Series.Entry e){return prefs.contains("follow"+e.id);}
    boolean unread(Series.Entry e){return following(e)&&!e.info.equals(prefs.getString("follow"+e.id,""));}
    void render(){
        Series.Snapshot snap=Series.current;
        if(snap==null){if(Series.error)status.setText("目录读取失败，请刷新");return;}
        visible.clear();
        String q=query.trim().toLowerCase(Locale.ROOT);
        Set<Long> seen=new HashSet<>();
        for(int type:new int[]{1,4}){
            if(tab!=2&&q.isEmpty()&&type!=(tab==0?1:4))continue;
            for(Series.Entry e:snap.group(type)){
                if(tab==2&&!following(e))continue;
                if(e.key.contains(q)&&seen.add(e.id))visible.add(e);
            }
        }
        if(tab==2)Collections.sort(visible,(x,y)->Boolean.compare(unread(y),unread(x)));
        String when=new java.text.SimpleDateFormat("MM-dd HH:mm",Locale.ROOT).format(new Date(snap.time));
        String count=visible.isEmpty()?(tab==2&&q.isEmpty()?"点开番剧即可追番":"没有匹配的番剧"):visible.size()+" 条";
        status.setText((Series.error?"同步失败，显示缓存  ":!q.isEmpty()&&tab!=2? "番剧与国创  ":"")+count+"   /   "+when);
        adapter.notifyDataSetChanged();
    }
    final class Card {
        final LinearLayout line=a.box(null,true);
        final ImageView cover=new ImageView(a);
        final TextView title,sub,meta;
        Card(){
            line.setTag(this);a.pad(line,0,8);a.bg(cover,PANEL,9);cover.setClipToOutline(true);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);line.addView(cover,a.dp(72),a.dp(96));a.gap(line,14);
            LinearLayout col=a.box(line,false);a.grow(col);
            title=a.text(col,"",16,FG);title.setTypeface(Typeface.DEFAULT_BOLD);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
            sub=a.text(col,"",13,SUB);sub.setSingleLine(true);sub.setEllipsize(TextUtils.TruncateAt.END);
            a.gap(col,6);meta=a.text(col,"",13,LIME);meta.setSingleLine(true);
        }
        void bind(Series.Entry e){
            title.setText(e.title);sub.setText(e.sub);sub.setVisibility(e.sub.isEmpty()?View.GONE:View.VISIBLE);
            meta.setText((unread(e)?"有更新   ":following(e)?"在追   ":"")+e.info+"   "+e.badge);
            String url=e.cover;
            if(url.equals(cover.getTag())&&cover.getDrawable()!=null)return;
            cover.setTag(url);Bitmap hit=covers.get(url);cover.setImageBitmap(hit);
            if(hit!=null||!url.matches("https://i[0-9]+[.]hdslb[.]com/bfs/[^?#]+"))return;
            posters.execute(()->{

                HttpURLConnection c=null;
                try{
                    c=(HttpURLConnection)new URL(url+"@180w_240h_1c.webp").openConnection();
                    c.setInstanceFollowRedirects(false);c.setConnectTimeout(5000);c.setReadTimeout(6000);
                    if(c.getResponseCode()!=200||c.getContentLength()>500000)return;
                    Bitmap image;
                    try(InputStream in=c.getInputStream()){image=BitmapFactory.decodeStream(in);}
                    if(image!=null){
                        covers.put(url,image);
                        ui.post(()->{if(shown()&&url.equals(cover.getTag()))cover.setImageBitmap(image);});
                    }
                }catch(IOException ignored){}finally{if(c!=null)c.disconnect();}
            });
        }
    }
    volatile Map<Long,LinkedHashMap<String,String>> links;
    synchronized Map<String,String> alternatives(long season,long media)throws IOException{
        if(links==null)links=SourceLinks.load(a.getAssets().open("sources.tsv"));
        Map<String,String> matched=links.get(media>0?media:-season);
        return matched==null?Collections.emptyMap():matched;
    }
    void playInside(Series.Entry e,long ep,String label,long media,JSONArray episodes){
        work.execute(()->{
            try{
                JSONArray choices=new JSONArray();
                for(Map.Entry<String,String> item:alternatives(e.id,media).entrySet()){
                    Uri u=Uri.parse(item.getKey());
                    if(!"www.youtube.com".equals(u.getHost())||!"/playlist".equals(u.getPath()))continue;
                    String list=u.getQueryParameter("list");
                    if(list!=null&&list.matches("[a-zA-Z0-9_-]{20,100}"))
                        choices.put(new JSONObject().put("name",item.getValue()+"（整季）").put("list",list));
                }
                if(ep<=0&&choices.length()==0){
                    ui.post(()->a.toast("暂无可用内嵌源，请重试选集"));return;
                }
                String payload=new JSONArray().put(e.title).put(e.id).put(ep).put(label).put(choices).put(episodes).toString();
                ui.post(()->{
                    if(a.isDestroyed()||!a.active)return;
                    a.startActivity(new Intent(a,AsterPlayer.class).putExtra("data",payload));
                    if(ep>0)prefs.edit().putLong("lastEp"+e.id,ep).putString("lastTitle"+e.id,label).apply();
                });
            }catch(Exception ex){ui.post(()->a.toast("加载失败，请重试"));}
        });
    }
    void details(Series.Entry e){
        long[] media={prefs.getLong("media"+e.id,0)};
        JSONArray playlist=new JSONArray();
        boolean followed=following(e);
        LinearLayout body=a.box(null,false);a.pad(body,20,6);
        TextView info=a.text(body,e.info+"  "+e.badge+"\n正在读取选集…",14,SUB);
        ListView episodes=new ListView(a);body.addView(episodes,W,a.dp(245));
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(e.title).setView(body)
          .setPositiveButton("继续播放",null)
          .setNeutralButton(followed?"取消追番":"追番",(d,w)->{
              SharedPreferences.Editor edit=prefs.edit();
              if(followed)edit.remove("follow"+e.id);else edit.putString("follow"+e.id,e.info);
              edit.apply();render();
          }).setNegativeButton("关闭",null).show();
        Button resume=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        boolean prior=prefs.getLong("lastEp"+e.id,0)>0;
        if(!prior)resume.setText("备用源");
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
                    info.setText("选集  /  最新在前");
                    episodes.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_list_item_1,labels){
                        @Override public View getView(int i,View recycled,ViewGroup parent){
                            TextView t=(TextView)super.getView(i,recycled,parent);
                            t.setTextColor(FG);t.setTextSize(14);t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);return t;
                        }
                    });
                    episodes.setOnItemClickListener((p,v,i,id)->playInside(e,ids.get(i),labels.get(i),media[0],playlist));
                });
            }catch(Exception ex){ui.post(()->{if(dialog.isShowing())info.setText("选集暂时不可用，可尝试已有来源");});}
        });
    }
}
