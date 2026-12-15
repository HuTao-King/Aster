package app.hutaoking.mellow;

import java.util.*;
public class PlaybackTest {
    public static void main(String[] args){
        String[] names={"第10话","第2话","第01话","第11话"};
        Arrays.sort(names,Playback::compare);
        assert Arrays.equals(names,new String[]{"第01话","第2话","第10话","第11话"});
        assert Playback.compare("S01E02","S1E2")==0;
        assert Playback.compare("ep999999999999999999999","ep10")>0;
        assert Playback.status(true,0,1).equals("已看完");
        assert Playback.status(false,100,1).equals("在看");
        assert Playback.status(false,0,0).equals("未看");
        assert Playback.percent(20000,40,false)==50;
        assert Playback.percent(0,0,true)==100;
        assert Playback.percent(40000,40,false)==99;
        assert Playback.advance(true,true,true,false,0,10);
        assert !Playback.advance(true,true,true,true,0,10);
        assert !Playback.advance(true,false,true,false,0,10);
        assert !Playback.advance(true,true,false,false,0,10);
        assert !Playback.advance(true,true,true,false,10,10);
        assert !Playback.advance(false,true,true,false,0,10);
        System.out.println("15 playback checks passed");
    }
}
