package org.pbt.fasih;

import android.content.Context;
import java.io.*;
import java.util.*;
import org.json.JSONObject;

/** Thin adapter around the version-matched Fasih Android native bridge. */
public final class RawiBridge {
    public static final class Result {
        public final String text;
        public final float[] confidence;
        Result(String t,float[] c){text=t;confidence=c;}
    }
    private static RawiNative model;
    private static final Map<Character,Integer> ids=new HashMap<>();
    private static final Map<Integer,String> marks=new HashMap<>();
    private static final String ASSET="fasih/diacritics/";
    private static int unknown=1;
    private static final long SIZE=2479301L;
    private static void init(Context c) throws Exception {
        if(model!=null)return;
        if(!RawiNative.isAvailable())return;
        File dir=new File(c.getFilesDir(),"fasih-rawi-1.1");dir.mkdirs();
        File file=new File(dir,"rawi.rawn"),tmp=new File(dir,".part");
        if(file.length()!=SIZE){
            try(InputStream in=c.getAssets().open(ASSET+"rawi_fasih.rawn");FileOutputStream os=new FileOutputStream(tmp)){
                byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)os.write(b,0,n);os.getFD().sync();
            }
            if(tmp.length()!=SIZE||!tmp.renameTo(file))throw new IOException("Rawi model setup failed");
        }
        ByteArrayOutputStream bout=new ByteArrayOutputStream();
        try(InputStream in=c.getAssets().open(ASSET+"vocab.json")){
            byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)bout.write(b,0,n);
        }
        JSONObject vocab=new JSONObject(bout.toString("UTF-8"));
        JSONObject t=vocab.getJSONObject("char_to_idx");unknown=t.optInt("<UNK>",1);
        for(Iterator<String> it=t.keys();it.hasNext();){String s=it.next();if(s.length()==1)ids.put(s.charAt(0),t.getInt(s));}
        t=vocab.getJSONObject("diac_to_idx");
        for(Iterator<String> it=t.keys();it.hasNext();){String s=it.next();marks.put(t.getInt(s),s);}
        model=RawiNative.open(file.getAbsolutePath(),Math.max(1,Math.min(3,Runtime.getRuntime().availableProcessors()/2)));
    }
    private static char map(char c){
        if(c=='\u0623'||c=='\u0625'||c=='\u0622'||c=='\u0671')return '\u0627';
        if(c=='\u0624')return '\u0648';if(c=='\u0626')return '\u064a';return c;
    }
    public static synchronized Result run(Context c,String text,boolean confidence){
        try {
            init(c);if(model==null)return null;
            int len=text.length();long[] in=new long[len];int[] out=new int[len];float[] conf=confidence?new float[len]:null;
            for(int i=0;i<len;i++)in[i]=ids.getOrDefault(map(text.charAt(i)),unknown);
            if(!model.run(in,len,out,conf))return null;
            StringBuilder b=new StringBuilder();
            for(int i=0;i<len;i++){
                char ch=text.charAt(i);b.append(ch);
                String m=marks.get(out[i]);if(Character.UnicodeBlock.of(ch)==Character.UnicodeBlock.ARABIC&&Character.isLetter(ch)&&m!=null)b.append(m);
            }
            return new Result(b.toString(),conf);
        }catch(Throwable err){android.util.Log.w("AFTTS","Rawi native inference unavailable",err);return null;}
    }
}
