package com.aftts.tts;

import android.content.Context;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** App-private membership of a data-only imported pack. Shared model data is independent. */
final class ImportedPack {
    private static File location(Context c,String key){
        if(key==null||!key.matches("[a-zA-Z0-9_.-]{1,128}")||key.equals(".")||key.equals(".."))
            throw new IllegalArgumentException("Invalid imported voice key");
        return new File(new File(c.getFilesDir(),"imported-pack-members"),key);
    }
    static boolean present(Context c,String pack){return location(c,pack).isDirectory();}
    static void mark(Context c,String pack)throws IOException{
        File f=location(c,pack);if(!f.isDirectory()&&!f.mkdirs()&&!f.isDirectory())throw new IOException("Could not save imported pack membership");
    }
    private static File item(Context c,String pack,String voice){return new File(location(c,pack),location(c,voice).getName()+".removed");}
    static boolean removed(Context c,String pack,String voice){return item(c,pack,voice).isFile();}
    static void hide(Context c,String pack,String voice){
        try{File f=item(c,pack,voice);if(!f.isFile()&&!f.createNewFile())throw new IOException("Could not save voice removal");}
        catch(IOException e){throw new IllegalStateException("Could not delete imported voice",e);}
    }
    static void restore(Context c,String pack,String voice)throws IOException{
        File f=item(c,pack,voice);if(f.exists()&&!f.delete())throw new IOException("Could not restore voice");
    }
    static List<Catalog.Voice> restoreAll(Context c,String pack,List<Catalog.Voice> rows)throws IOException{
        List<Catalog.Voice> out=new ArrayList<>();
        for(Catalog.Voice v:rows)if(removed(c,pack,v.id)){restore(c,pack,v.id);out.add(v);}
        return out;
    }
}
