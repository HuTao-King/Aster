package app.hutaoking.mellow;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

final class SourceLinks {
    static final String BUS="https://m.dm84.tv";
    static String encode(String text){
        try{return URLEncoder.encode(text,"UTF-8").replace("+","%20");}
        catch(UnsupportedEncodingException ex){throw new AssertionError(ex);}
    }
    static String search(String title){return BUS+"/s----------.html?wd="+encode(title);}
    static String number(String title){
        String t=title.trim();
        return t.matches("[0-9]{1,5}")?String.valueOf(Integer.parseInt(t)):"";
    }
    static String normalized(String text){
        return text.replace("&amp;","&").replaceAll("[\\s　]+","").toLowerCase(Locale.ROOT);
    }
    static final Pattern LINK=Pattern.compile("<a\\s+([^>]{1,2400})>",Pattern.CASE_INSENSITIVE);
    static final Pattern SHOW=Pattern.compile("\\bhref=[\"']/v/([0-9]+)\\.html[\"']");
    static final Pattern TITLE=Pattern.compile("\\btitle=[\"']([^\"']{1,300})[\"']");
    static String findShow(String html,String title){
        Set<String> matches=new HashSet<>();
        Matcher links=LINK.matcher(html);
        while(links.find()){
            Matcher path=SHOW.matcher(links.group(1)),label=TITLE.matcher(links.group(1));
            if(path.find()&&label.find()&&normalized(label.group(1)).equals(normalized(title)))matches.add(path.group(1));
        }
        return matches.size()==1?matches.iterator().next():null;
    }
    static String findEpisode(String html,String show,String episode){
        if(!show.matches("[0-9]+")||number(episode).isEmpty())return null;
        Pattern pattern=Pattern.compile("<a\\s+[^>]{0,250}?href=[\"'](/p/"+show+"-[0-9]+-[0-9]+\\.html)[\"'][^>]{0,250}>\\s*(?:第\\s*)?([0-9]{1,5})\\s*[集话]?\\s*</a>",Pattern.CASE_INSENSITIVE);
        Matcher links=pattern.matcher(html);
        while(links.find())if(number(links.group(2)).equals(number(episode)))return BUS+links.group(1);
        return null;
    }
    static String directory(String kind,String value)throws IOException{
        if(value.isEmpty()||value.length()>180)throw new IOException();
        if("sakuraSearch".equals(kind))return "https://yhdmm.cc/search?search="+encode(value);
        if("busSearch".equals(kind))return search(value);
        if(value.matches("[0-9]{1,9}-[0-9]{1,4}-[0-9]{1,6}")){
            if("sakuraEpisode".equals(kind))return "https://yhdmm.cc/play/"+value+".html";
            if("sakuraMedia".equals(kind))return "https://yhdmm.cc/yzmplay/"+value;
            if("busEpisode".equals(kind))return BUS+"/p/"+value+".html";
        }
        if(value.matches("[0-9]{1,9}")){
            if("sakuraShow".equals(kind))return "https://yhdmm.cc/vod/"+value+".html";
            if("busShow".equals(kind))return BUS+"/v/"+value+".html";
        }
        throw new IOException();
    }
    static String readPage(String url)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        try{
            c.setConnectTimeout(6000);c.setReadTimeout(7500);c.setInstanceFollowRedirects(false);
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream in=c.getInputStream();ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){
                    if(n+bytes.size()>4000000)throw new IOException();
                    bytes.write(buf,0,n);
                }
                return new String(bytes.toByteArray(),StandardCharsets.UTF_8);
            }
        }finally{c.disconnect();}
    }
    static Map<Long,LinkedHashMap<String,String>> load(InputStream source)throws IOException{
        Map<Long,LinkedHashMap<String,String>> entries=new HashMap<>();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(source,StandardCharsets.UTF_8))){
            String line;
            while((line=r.readLine())!=null){
                String[] parts=line.split("\\t");
                if(parts.length==3&&parts[0].matches("-[0-9]+")&&parts[2].matches("[0-9]+")){
                    LinkedHashMap<String,String> links=entries.get(Long.valueOf(parts[2]));
                    if(links!=null)entries.put(Long.valueOf(parts[0]),links);
                    continue;
                }
                if(parts.length!=3||!parts[0].matches("[0-9]+")||!parts[2].startsWith("https://"))continue;
                entries.computeIfAbsent(Long.valueOf(parts[0]),k->new LinkedHashMap<>()).put(parts[2],parts[1]);
            }
        }
        return entries;
    }
}
