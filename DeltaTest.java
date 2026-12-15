package app.hutaoking.mellow;
import java.nio.file.*;
import java.util.*;
import java.io.*;
public class DeltaTest {
    public static void main(String[] args)throws Exception{
        byte[] old=Files.readAllBytes(Paths.get(args[0])),diff=Files.readAllBytes(Paths.get(args[1])),target=Files.readAllBytes(Paths.get(args[2]));
        if(!Arrays.equals(Delta.apply(old,diff),target))throw new AssertionError();
        System.out.println("reconstructed signed APK "+target.length+" from "+diff.length+" bytes");
        for(int index:new int[]{0,7,36,68,diff.length-1}){
            diff[index]^=1;
            try{Delta.apply(old,diff);throw new AssertionError();}catch(IOException expected){}
            diff[index]^=1;
        }
        try{Delta.apply(target,diff);throw new AssertionError();}catch(IOException expected){}
        if(!Delta.git("test\n".getBytes()).equals("9daeafb9864cf43055ae93beb0afd6c7d144bfa4"))throw new AssertionError();
        System.out.println("tampering, wrong base, git hash checks passed");
    }
}
