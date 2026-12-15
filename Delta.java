package app.hutaoking.mellow;
import java.io.*;
import java.security.*;
import java.util.*;

final class Delta {
    static final int MAX=16*1024*1024;
    static String hex(byte[] b){
        StringBuilder s=new StringBuilder();
        for(byte v:b)s.append(Integer.toHexString((v&255)+256).substring(1));
        return s.toString();
    }
    static String hash(byte[] b)throws Exception{return hex(MessageDigest.getInstance("SHA-256").digest(b));}
    static String git(byte[] b)throws Exception{
        MessageDigest d=MessageDigest.getInstance("SHA-1");
        d.update(("blob "+b.length+"\0").getBytes("US-ASCII"));return hex(d.digest(b));
    }
    static byte[] read(InputStream source,int limit)throws IOException{
        try(InputStream input=source;ByteArrayOutputStream buf=new ByteArrayOutputStream()){
            byte[] b=new byte[16384];int n;
            while((n=input.read(b))!=-1){if(buf.size()+n>limit)throw new IOException();buf.write(b,0,n);}
            return buf.toByteArray();
        }
    }
    static byte[] apply(byte[] old,byte[] patch)throws Exception{
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(patch));
        if(in.readInt()!=0x41535431)throw new IOException();
        byte[] from=new byte[32],to=new byte[32];in.readFully(from);in.readFully(to);
        if(!hash(old).equals(hex(from)))throw new IOException("base mismatch");
        int len=in.readInt();
        if(len<=0||len>MAX)throw new IOException();
        byte[] out=new byte[len];int pos=0;
        while(pos<len){
            int n=in.readInt();
            if(n==0||n>len-pos||n<pos-len)throw new IOException();
            if(n<0)in.readFully(out,pos,-n);
            else{
                int offset=in.readInt();
                if(offset<0||offset>old.length-n)throw new IOException();
                System.arraycopy(old,offset,out,pos,n);
            }
            pos+=Math.abs(n);
        }
        if(in.available()!=0||!hash(out).equals(hex(to)))throw new IOException("target mismatch");
        return out;
    }
}
