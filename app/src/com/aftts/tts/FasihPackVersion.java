package com.aftts.tts;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Keeps same-version publisher revisions distinguishable without forcing a download. */
final class FasihPackVersion {
    private static String expected(String sha,String md5){
        return sha!=null&&sha.matches(FasihFeed.SHA)?"sha256:"+sha.toLowerCase(Locale.ROOT):
            md5!=null&&md5.matches(FasihFeed.MD5)?"md5:"+md5:"";
    }
    static boolean refreshNeeded(File dir,String wantedVersion,String installedVersion,String sha,String md5){
        if(wantedVersion!=null&&!wantedVersion.isEmpty()&&!wantedVersion.equals(installedVersion))return true;
        String want=expected(sha,md5);if(want.isEmpty())return false;
        File f=new File(dir,".catalog-digest");if(f.length()!=want.length())return true;
        try(InputStream in=new FileInputStream(f)){
            byte[] b=new byte[want.length()];int count=0,n;
            while(count<b.length&&(n=in.read(b,count,b.length-count))>0)count+=n;
            return count!=b.length||in.read()!=-1||!want.equals(new String(b,StandardCharsets.US_ASCII));
        }catch(IOException e){return true;}
    }
    static void recordVerified(File dir,String sha,String md5)throws IOException{
        String s=expected(sha,md5);if(s.isEmpty())return;
        try(FileOutputStream out=new FileOutputStream(new File(dir,".catalog-digest"))){out.write(s.getBytes(StandardCharsets.US_ASCII));out.getFD().sync();}
    }
}
