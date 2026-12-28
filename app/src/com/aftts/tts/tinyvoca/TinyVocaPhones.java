package com.aftts.tts.tinyvoca;

import java.text.Normalizer;
import java.util.*;
import java.util.function.Function;
import java.util.regex.*;
import org.json.*;

/** AF TTS port of the Fasih 3.2 Tiny-voca phone and stress front end (Riad Assoum, GPL-3.0-or-later).
 *  Source: addon_src/synthDrivers/fasih/tinyvoca_text.py at Fasih v3.2. Scope: MSA and US English. */
public final class TinyVocaPhones {
    static final char F='\u064e', D='\u064f', K='\u0650', S='\u0652', DD='\u0651', DA='\u0670';
    static final String SUN="تثدذرزسشصضطظلن", PAUSE="،؛؟۔,;:.?!…";
    static final Set<String> VOWELS=new HashSet<>(Arrays.asList("a","i","u","aː","iː","uː","e","eː","o","oː","ɑ","ɑː"));
    private static final Set<String> EMPHATIC=new HashSet<>(Arrays.asList("sˤ","dˤ","tˤ","ðˤ","zˤ","q","lˤ"));
    private static final Set<String> BACK=new HashSet<>(Arrays.asList("sˤ","dˤ","tˤ","ðˤ","zˤ","q","lˤ","x","ɣ","r"));
    private static final Pattern WORD=Pattern.compile("[\u0621-\u064a\u0671\u067e\u0686\u0698\u06a4\u06a8\u06a9\u06af\u06be\u06c1\u06cc\u064b-\u0652\u0670\u0640]+|[،؛؟۔,;:.?!…]");
    private static final Pattern CLAUSE=Pattern.compile("[,;:.?!…،؛؟。、，？！；：।॥—]+");
    private static final Pattern PREFIX=Pattern.compile("[وفأ]?[بكل]?(?:ال)?");
    private static final Pattern CASE=Pattern.compile("[\u064b-\u0650]\u0651?$|\u064b[اى]$");
    private static final String SIMPLE="aiu";
    static final class Letter {char ch;final Set<Character> marks=new HashSet<>();Letter(char c){ch=c;}boolean has(char c){return marks.contains(c);} }
    static final class Phone {String p;final int stress;Phone(String p,int i){this.p=p;stress=i;}}
    private static final class Piece {
        final String mark; final List<Phone> word;
        Piece(String m,List<Phone> w){mark=m;word=w;}
    }
    public static final class Segment {
        public final long[] ids, stress;
        Segment(List<Long> i,List<Long> s){ids=i.stream().mapToLong(x->x).toArray();stress=s.stream().mapToLong(x->x).toArray();}
    }
    private final Map<String,String> cons, near, joined;
    private final Map<String,Integer> hidden,silent;
    public TinyVocaPhones(JSONObject data)throws JSONException {
        cons=textMap(data.getJSONObject("cons"));near=textMap(data.getJSONObject("near"));joined=textMap(data.getJSONObject("joined"));
        hidden=numberMap(data.getJSONObject("hidden"));silent=numberMap(data.getJSONObject("silent"));
    }
    private static Map<String,String> textMap(JSONObject j)throws JSONException{
        Map<String,String> m=new HashMap<>();for(Iterator<String> it=j.keys();it.hasNext();){String k=it.next();m.put(k,j.getString(k));}return m;
    }
    private static Map<String,Integer> numberMap(JSONObject j)throws JSONException{
        Map<String,Integer> m=new HashMap<>();for(Iterator<String> it=j.keys();it.hasNext();){String k=it.next();m.put(k,j.getInt(k));}return m;
    }
    String clean(String text){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<text.length();i++) {
            char c=text.charAt(i);String v=joined.get(String.valueOf(c));
            if(v!=null)b.append(v);
            else if((c>=0xfb50&&c<=0xfdff)||(c>=0xfe70&&c<=0xfefc))b.append(Normalizer.normalize(String.valueOf(c),Normalizer.Form.NFKC).trim());
            else if(Character.getType(c)!=Character.FORMAT)b.append(c);
        }
        String x=Normalizer.normalize(b,Normalizer.Form.NFC)
            .replace('\u06e1',S).replace('\u08f0','\u064b').replace('\u08f1','\u064c').replace('\u08f2','\u064d');
        x=x.replaceAll("\u0640([\u064b-\u0652\u0670]*)[\u0654\u0655]([\u064b-\u0652\u0670]*)","ئ$1$2")
            .replaceAll("([اٱ])([\u064b-\u0652\u0670]+)\u0655","إ$2").replaceAll("([اٱ])([\u064b-\u0652\u0670]+)\u0654","أ$2")
            .replaceAll("و([\u064b-\u0652\u0670]+)\u0654","ؤ$1").replaceAll("[ىي]([\u064b-\u0652\u0670]+)\u0654","ئ$1")
            .replaceAll("[\u0654\u0655]","ء").replaceAll("[\u064b-\u0652]*\u0656","ِي")
            .replaceAll("[\u064b-\u0652]*\u0657","ُو").replace("ـ","").replace("ىٰ","ى")
            .replaceAll("َ?وٰ","َا").replaceAll("َآ(?=ء|[^\u0621-\u0652]|$)","َا");
        return x;
    }
    String consonant(char c){return cons.getOrDefault(String.valueOf(c), "");}
    List<Letter> letters(String word){
        List<Letter> out=new ArrayList<>();
        for(int k=0;k<word.length();k++){
            char c=word.charAt(k);
            if(c>=0x064b&&c<=0x0652||c==DA){if(!out.isEmpty())out.get(out.size()-1).marks.add(c);}
            else if(cons.containsKey(String.valueOf(c))||"اآٱى".indexOf(c)>=0)out.add(new Letter(c));
        }
        return out;
    }
    static String bare(List<Letter> u,int start){StringBuilder b=new StringBuilder();for(int i=start;i<u.size();i++)b.append(u.get(i).ch=='ٱ'?'ا':u.get(i).ch);return b.toString();}
    static String vowel(Letter l){return l.has(F)?"a":l.has(D)?"u":l.has(K)?"i":null;}
    static String tanween(Letter l){return l.has('\u064b')?"a":l.has('\u064c')?"u":l.has('\u064d')?"i":null;}
    private static boolean verbLam(List<Letter> u,int i){return i+1<u.size()&&u.get(i).has(S)&&SUN.indexOf(u.get(i+1).ch)>=0&&u.get(i+1).ch!='ل'&&!u.get(i+1).has(DD);}
    static String last(List<String> l){return l.isEmpty()?"":l.get(l.size()-1);}
    private static void setLast(List<String> l,String s){l.set(l.size()-1,s);}
    private static void put(List<String> out,String a,String b){out.add(a);out.add(b);}
    List<String> arWord(String word,boolean initial){
        List<Letter> u=letters(word);List<String> out=new ArrayList<>();int n=u.size();if(n==0)return out;
        String flat=bare(u,0);int a=-1,silentAt=-1;
        for(int skip=0;skip<Math.min(4,n);skip++){
            String tail=flat.substring(skip);
            if(skip>0&&!PREFIX.matcher(flat.substring(0,skip)).matches())continue;
            if(a<0&&hidden.containsKey(tail))a=skip+hidden.get(tail);
            if(silentAt<0&&silent.containsKey(tail))silentAt=skip+silent.get(tail);
        }
        int i=0;boolean article=false;Letter first=u.get(0);
        if("اٱ".indexOf(first.ch)>=0){
            if(n==1){put(out,"ʔ",vowel(first)==null?"a":vowel(first));return out;}
            if(initial){String v=vowel(first);if(v==null)v=u.get(1).ch=='ل'&&!verbLam(u,1)?"a":"i";put(out,"ʔ",v);}
            i=1;article=n>2&&u.get(1).ch=='ل';
        }else if(n>3&&"وفبكل".indexOf(first.ch)>=0&&"اٱ".indexOf(u.get(1).ch)>=0&&u.get(2).ch=='ل'){
            String v=vowel(first);if(v==null)v="بل".indexOf(first.ch)>=0?"i":"a";put(out,cons.get(String.valueOf(first.ch)),v);i=2;article=true;
        }else if(n>2&&first.ch=='ل'&&u.get(1).ch=='ل'){
            String v=vowel(first);put(out,"l",v==null?"i":v);i=1;article=true;
        }
        if(article&&i<n-1&&u.get(i).ch=='ل'&&!verbLam(u,i)){
            String tail=bare(u,i);
            if(tail.equals("لله")||tail.equals("للهم")||((tail.equals("له")||tail.equals("لهم"))&&(u.get(i).has(DD)||flat.matches("لله|ولله|فلله")))){
                String lam=last(out).matches("i|iː")?"l":"lˤ";put(out,lam,lam);out.add("aː");
                while(i<n&&u.get(i).ch!='ه')i++;
                a=-1;
            }else if(SUN.indexOf(u.get(i+1).ch)>=0&&(u.get(i+1).ch!='ل'||u.get(i+1).has(DD))){i++;u.get(i).marks.add(DD);}
        }
        while(i<n){
            Letter l=u.get(i);char c=l.ch;String prev=last(out);
            if(i==silentAt&&(l.marks.isEmpty()||l.marks.size()==1&&l.has(S))){i++;continue;}
            if(c=='ا'||c=='ى'){
                if(l.has(DA)||prev.isEmpty()||!VOWELS.contains(prev)){
                    if(tanween(l)!=null)put(out,"a","n");
                    else if(i>0&&tanween(u.get(i-1))!=null){}else if(c=='ا'&&i==n-1&&i>0&&u.get(i-1).ch=='و'){}
                    else if(i>0&&!prev.isEmpty())out.add("aː");
                }else if(prev.equals("a")||prev.equals("aː")){if(tanween(l)==null)setLast(out,"aː");else out.add("n");}
                else if(prev.equals("i")&&c=='ى')setLast(out,"iː");
                i++;continue;
            }
            if(c=='آ'){put(out,"ʔ","aː");i++;continue;}
            String v=vowel(l),tan=tanween(l);
            if((c=='و'||c=='ي')&&v==null&&tan==null&&!l.has(DD)&&!l.has(DA)){
                String want=c=='و'?"u":"i";
                if(prev.equals(want)){setLast(out,want+"ː");i++;if(c=='و'&&i==n-1&&u.get(i).ch=='ا')i++;continue;}
                if(!prev.isEmpty()&&!VOWELS.contains(prev)&&!l.has(S)&&i>0){out.add(want+"ː");i++;continue;}
            }
            if(c=='ة'&&i==n-1&&v==null&&tan==null){if(!prev.equals("a")&&!prev.equals("aː"))out.add("a");i++;continue;}
            String phon=cons.get(String.valueOf(c));if(phon==null){i++;continue;}
            out.add(phon);if(l.has(DD))out.add(phon);
            if(l.has(DA))out.add("aː");else if(tan!=null)put(out,tan,"n");else if(v!=null)out.add(v);else if(c=='إ'&&!l.has(S))out.add("i");
            if(i==a){String end=last(out);if(end.equals("a"))setLast(out,"aː");else if(!VOWELS.contains(end))out.add("aː");}
            i++;
        }
        return out;
    }
    static int stress(List<String> p){
        List<Integer> pos=new ArrayList<>(),weights=new ArrayList<>();
        for(int i=0;i<p.size();i++)if(VOWELS.contains(p.get(i)))pos.add(i);
        int n=pos.size();if(n==0)return -1;if(n==1)return pos.get(0);
        for(int j=0;j<n;j++){
            int k=pos.get(j);int coda=Math.max(0,j+1<n?pos.get(j+1)-k-2:p.size()-k-1);
            weights.add(1+Math.min(2,coda+(p.get(k).endsWith("ː")?1:0)));
        }
        return weights.get(n-1)==3?pos.get(n-1):weights.get(n-2)>=2||n==2?pos.get(n-2):pos.get(n-3);
    }
    private static int spokenStress(List<String> p,String word){
        int n=p.size();
        if(n>4&&CASE.matcher(word).find()){
            String end=p.get(n-1);int cut=end.equals("n")&&SIMPLE.contains(p.get(n-2))?2:SIMPLE.contains(end)?1:0;
            if(cut>0){if(word.replaceAll("[\u064b-\u0650]+$","").endsWith("ة"))cut++;
                List<String> stem=p.subList(0,n-cut);int count=0;for(String s:stem)if(VOWELS.contains(s))count++;if(count>1)return stress(stem);}
        }
        return stress(p);
    }
    private static String mark(char c){switch(c){case '،': return ",";case '؛':return ";";case '؟':return "?";case '۔':return ".";default:return String.valueOf(c);}}
    private void arPieces(List<Piece> out,String text,TinyVocaDialects dialects,String dialect){
        String cleaned=clean(text); Matcher m=WORD.matcher(cleaned);boolean first=out.isEmpty()||out.get(out.size()-1).mark!=null;
        while(m.find()){
            String w=m.group();if(w.length()==1&&PAUSE.indexOf(w.charAt(0))>=0){
                if(!out.isEmpty()){
                    Piece prev=out.get(out.size()-1);String mark=mark(w.charAt(0));
                    if(prev.mark==null)out.add(new Piece(mark,null));
                    else if(",:;".contains(prev.mark)&&".?!".contains(mark))out.set(out.size()-1,new Piece(mark,null));
                }
                first=true;continue;
            }
            List<Phone> before=out.isEmpty()?null:out.get(out.size()-1).word;
            boolean followsVowel=!first&&before!=null&&!before.isEmpty()&&VOWELS.contains(before.get(before.size()-1).p);
            String following=cleaned.substring(m.end()).replaceFirst("^ +", "");
            if(dialects!=null&&dialect!=null&&(following.isEmpty()||"،؛؟.,;:?!…\n".indexOf(following.charAt(0))>=0))
                w=w.replaceFirst("[\u064c-\u0650](?=[\u0651\u0652\u0670]*$)", "");
            TinyVocaDialects.Word dial=dialects==null||dialect==null?null:dialects.say(w,dialect,first,followsVowel);
            List<String> p=dial==null?arWord(w,first):dial.phones;if(p.isEmpty())continue;
            if(!first&&p.get(0).equals("lˤ")&&!out.isEmpty()){
                if(before!=null&&!before.isEmpty()&&before.get(before.size()-1).p.matches("i|iː"))
                    for(int j=0;j<p.size();j++)if(p.get(j).equals("lˤ"))p.set(j,"l");
            }
            int s=dial==null?spokenStress(p,w):dial.stress>=0?dial.stress:stress(p);
            if("apc".equals(dialect)&&!first&&p.size()>2&&p.get(0).equals("i")&&!VOWELS.contains(p.get(1))&&before!=null){before.add(new Phone("i",0));p=p.subList(1,p.size());if(s>0)s--;}
            List<Phone> phones=new ArrayList<>();
            for(int j=0;j<p.size();j++)phones.add(new Phone(p.get(j),j==s?1:0));
            out.add(new Piece(null,phones));first=false;
        }
    }
    private static void ipaPieces(List<Piece> out,String ipa){
        if(ipa==null)return;
        ipa=ipa.replace("\u0361","").replace("\u035c","");
        for(String w:ipa.trim().split("\\s+")){
            List<Phone> ph=new ArrayList<>();
            for(String p:w.split("_")){
                int stress=p.indexOf('ˈ')>=0?1:p.indexOf('ˌ')>=0?2:0;
                String s=p.replaceAll("[ˈˌ()|‖ˑ\\-]","").replaceAll("\\p{Cf}","");
                if(!s.isEmpty())ph.add(new Phone(s,stress));
            }
            if(!ph.isEmpty())out.add(new Piece(null,ph));
        }
    }
    private static List<Piece> enPieces(String text,Function<String,String> ipa){
        String t=Normalizer.normalize(text,Normalizer.Form.NFC).replaceAll("\\s+"," ").trim();
        List<Piece> out=new ArrayList<>();Matcher m=CLAUSE.matcher(t);int start=0;
        while(m.find()){
            String chars=m.group();int l=m.start(),r=m.end();
            if(chars.length()==1&&".,:".contains(chars)&&l>0&&r<t.length()&&Character.isLetterOrDigit(t.charAt(l-1))&&Character.isLetterOrDigit(t.charAt(r)))continue;
            String s=t.substring(start,l);int prior=out.size();if(s.codePoints().anyMatch(Character::isLetterOrDigit))ipaPieces(out,ipa.apply(s));
            if(out.size()>prior){String end=chars.indexOf('.')>=0?".":chars.indexOf('?')>=0?"?":chars.indexOf('!')>=0?"!":mark(chars.charAt(0));out.add(new Piece(end.equals("—")?",":end,null));}
            start=r;
        }
        String tail=t.substring(start);if(tail.codePoints().anyMatch(Character::isLetterOrDigit))ipaPieces(out,ipa.apply(tail));return out;
    }
    private static String nfd(String s){return Normalizer.normalize(s,Normalizer.Form.NFD);}
    private List<String> lookup(String sound,Map<String,Integer> table,Set<String> seen){
        String s=nfd(sound);if(table.containsKey(s))return Collections.singletonList(s);
        if(s.isEmpty()||!seen.add(s))return Collections.emptyList();
        String alt=near.get(Normalizer.normalize(s,Normalizer.Form.NFC));if(alt==null)alt=near.get(s);
        if(alt!=null)for(String opt:alt.split(" ")){
            List<String> got=new ArrayList<>();boolean all=true;
            for(String p:opt.split("\\+")){String x=nfd(p);if(!table.containsKey(x)){all=false;break;}got.add(x);}
            if(all&&!got.isEmpty())return got;
        }
        String plain=s.replaceAll("[\\p{M}ːʲʰˤˠʷ̯ˑ]","");if(!plain.isEmpty()&&!s.equals(plain)){
            List<String> got=lookup(plain,table,new HashSet<>(seen));if(!got.isEmpty())return got;
        }
        if(alt!=null)for(String opt:alt.split(" ")){
            List<String> got=new ArrayList<>();for(String p:opt.split("\\+"))got.addAll(lookup(p,table,new HashSet<>(seen)));if(!got.isEmpty())return got;
        }
        if(s.length()>1){
            List<String> got=new ArrayList<>();int at=0;
            while(at<s.length()){
                int size=Math.min(s.length()-at,s.length()-1);
                while(size>0&&!table.containsKey(s.substring(at,at+size)))size--;
                if(size==0){at++;continue;}got.add(s.substring(at,at+size));at+=size;
            }
            return got;
        }
        return Collections.emptyList();
    }
    public List<Segment> arabic(String text,List<String> vocab){return arabic(text,vocab,null,null,null);}
    private static final Pattern LATIN=Pattern.compile("[A-Za-z\u00c0-\u024f][A-Za-z0-9\u00c0-\u024f'’.&+/\\-]*(?:[ \u00a0]+[A-Za-z0-9\u00c0-\u024f'’.&+/\\-]*)*");
    public List<Segment> arabic(String text,List<String> vocab,Function<String,String> ipa,TinyVocaDialects dialects,String dialect){
        List<Piece> all=new ArrayList<>();
        if(ipa==null){arPieces(all,text,dialects,dialect);return encode(all,vocab,true);}
        Matcher m=LATIN.matcher(text);int start=0;
        while(m.find()){
            arPieces(all,text.substring(start,m.start()),dialects,dialect);
            String run=m.group();String end="";while(!run.isEmpty()&&PAUSE.indexOf(run.charAt(run.length()-1))>=0){end=run.substring(run.length()-1)+end;run=run.substring(0,run.length()-1);}
            if(!run.isEmpty()){
                List<Piece> words=new ArrayList<>();ipaPieces(words,ipa.apply(run));
                if(!all.isEmpty()&&!words.isEmpty()){
                    List<Phone> article=all.get(all.size()-1).word;
                    if(article!=null&&article.size()<=5&&article.get(article.size()-1).p.equals("l")&&(article.size()==1||Arrays.asList("a","i","e").contains(article.get(article.size()-2).p))){
                        List<Phone> first=words.get(0).word;List<Phone> merged=new ArrayList<>(article.subList(0,article.size()-1));
                        String p=first.get(0).p;merged.add(new Phone(Arrays.asList("t","d","s","z","n","l","ɹ","r","ʁ","ʃ","ʒ","θ","ð").contains(p)?p:"l",0));merged.addAll(first);
                        all.remove(all.size()-1);words.set(0,new Piece(null,merged));
                    }
                }
                all.addAll(words);
            }
            if(!end.isEmpty())arPieces(all,end,dialects,dialect);
            start=m.end();
        }
        arPieces(all,text.substring(start),dialects,dialect);return encode(all,vocab,true);
    }
    public List<Segment> english(String text,List<String> vocab,Function<String,String> ipa){return encode(enPieces(text,ipa),vocab,false);}
    private List<Segment> encode(List<Piece> pieces,List<String> vocab,boolean ar){
        Map<String,Integer> t=new HashMap<>();for(int i=0;i<vocab.size();i++)t.put(nfd(vocab.get(i)),i);
        if(!t.containsKey("<bos>")||!t.containsKey("<eos>")||!t.containsKey("<sp>"))throw new IllegalArgumentException("Invalid Tiny-voca vocabulary");
        int bos=t.get("<bos>"),eos=t.get("<eos>"),sp=t.get("<sp>");
        Set<Long> pauses=new HashSet<>();for(char c:",.?!;:…".toCharArray()){Integer k=t.get(String.valueOf(c));if(k!=null)pauses.add(k.longValue());}
        boolean back=ar&&t.containsKey("ɑ")&&t.containsKey("ħ")&&t.containsKey("sˤ"),geminate=ar&&t.containsKey("bː");
        List<Segment> result=new ArrayList<>();List<Long> ids=new ArrayList<>(),s=new ArrayList<>();add(ids,s,bos,0);
        for(Piece p:pieces){
            if(p.mark!=null){Integer k=t.get(p.mark);if(k==null)k=t.get(".");if(ids.size()>1&&k!=null&&ids.get(ids.size()-1)!=k.longValue())add(ids,s,k,0);continue;}
            List<Long> wi=new ArrayList<>(),ws=new ArrayList<>();
            for(int j=0;j<p.word.size();j++){
                Phone ph=p.word.get(j);String sound=ph.p,prior=j>0?p.word.get(j-1).p:"",next=j+1<p.word.size()?p.word.get(j+1).p:"";
                if(back&&(sound.equals("a")||sound.equals("aː"))&&(BACK.contains(prior)||EMPHATIC.contains(next)))sound=sound.equals("a")?"ɑ":"ɑː";
                if(geminate&&!VOWELS.contains(sound)&&sound.equals(next)){
                    String twin=(sound.equals("lˤ")?"l":sound)+"ː";Integer id=t.get(nfd(twin));
                    if(id!=null){add(wi,ws,id,0);j++;continue;}
                }
                int ss=ph.stress;for(String a:lookup(sound,t,new HashSet<>())){add(wi,ws,t.get(a),ss);ss=0;}
            }
            if(wi.isEmpty())continue;
            if(wi.size()>TinyVocaSession.MAX_TOKENS-5)throw new IllegalArgumentException("A word is too long for Tiny-voca");
            if(ids.size()+wi.size()+4>TinyVocaSession.MAX_TOKENS){finish(result,ids,s,t,pauses,eos);ids=new ArrayList<>();s=new ArrayList<>();add(ids,s,bos,0);}
            if(ids.size()>1&&!pauses.contains(ids.get(ids.size()-1)))add(ids,s,sp,0);
            ids.addAll(wi);s.addAll(ws);
        }
        finish(result,ids,s,t,pauses,eos);return result;
    }
    private static void add(List<Long> ids,List<Long> stress,long id,long s){ids.add(id);stress.add(s);}
    private static void finish(List<Segment> result,List<Long> ids,List<Long> stress,Map<String,Integer> t,Set<Long> pauses,int eos){
        if(ids.size()==1)return;
        if(t.containsKey(".")&&!pauses.contains(ids.get(ids.size()-1)))add(ids,stress,t.get("."),0);
        add(ids,stress,eos,0);result.add(new Segment(ids,stress));
    }
}
