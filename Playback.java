package app.hutaoking.mellow;

import java.util.Locale;

final class Playback {
    // Compare numeric runs without parsing long IDs as integers.
    static int compare(String a,String b){
        a=a.toLowerCase(Locale.ROOT); b=b.toLowerCase(Locale.ROOT);
        int i=0,j=0;
        while(i<a.length()&&j<b.length()){
            char x=a.charAt(i),y=b.charAt(j);
            if(digit(x)&&digit(y)){
                int u=i,v=j;
                while(i<a.length()&&digit(a.charAt(i)))i++;
                while(j<b.length()&&digit(b.charAt(j)))j++;
                while(u<i-1&&a.charAt(u)=='0')u++;
                while(v<j-1&&b.charAt(v)=='0')v++;
                int d=(i-u)-(j-v);
                if(d!=0)return d;
                d=a.substring(u,i).compareTo(b.substring(v,j));
                if(d!=0)return d;
            }else{
                if(x!=y)return x-y;
                i++;j++;
            }
        }
        return (a.length()-i)-(b.length()-j);
    }
    static boolean digit(char c){return c>='0'&&c<='9';}
    static String status(boolean done,int at,long stamp){
        return done?"已看完":at>0||stamp>0?"在看":"未看";
    }
    static int percent(int at,int seconds,boolean done){
        if(done)return 100;
        if(at<=0||seconds<=0)return 0;
        return (int)Math.min(99,Math.max(1,100L*at/(1000L*seconds)));
    }
    static boolean advance(boolean enabled,boolean active,boolean hasNext,boolean stopAfter,long deadline,long now){
        return enabled&&active&&hasNext&&!stopAfter&&(deadline==0||now<deadline);
    }
}
