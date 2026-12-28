package com.aftts.tts.tinyvoca;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import java.util.zip.InflaterInputStream;
import org.json.*;
import static com.aftts.tts.tinyvoca.TinyVocaPhones.*;

/** Dialect text preparation adapted from Fasih v3.2 tinyvoca_text.py (GPL-3.0-or-later).
 * The publisher's compressed dialect tables are read directly and searched without a per-word object cache. */
public final class TinyVocaDialects {
    public interface Assets { InputStream open(String name)throws IOException; }
    static final class Word {
        final List<String> phones;
        final int stress;
        Word(List<String> p,int s){phones=p;stress=s;}
    }
    private static final Pattern IPA=Pattern.compile("dʒ|[bdfhjklmnpqrstvwxzħɡɣʃʒʔʕθð]ˤ?|[aeiouɑ]ː?|ː|ˈ");
    private static final Pattern SUFFIX=Pattern.compile("(?:ات|ها|هم|نا|كم|وا|ون|ين|تي|ته|تك|تها|[ةهكيتا])$");
    private static final Pattern CLITIC=Pattern.compile("^[وف]?(?:لل|[بكل]?ال|[بلك])?");
    private static final Set<String> ROOT_H=set("وجه فقه شبه كره نبه اتجاه مياه انتباه رفاه شفاه اله تنزيه تشبيه توجيه ترفيه شبيه نزيه فقيه وجوه تافه الله لله والله بالله فالله تنبيه");
    private static final Set<String> AN=set("شكرا عفوا اهلا سهلا مرحبا ابدا طبعا مثلا دائما دايما جدا تقريبا فعلا احيانا غالبا حاليا اصلا حقا فورا اولا ثانيا ثالثا اخيرا سابقا لاحقا معا تماما خصوصا عموما قريبا كثيرا قليلا يوميا مباشرة عادة صباحا مساء ليلا نهارا غدا");
    private static final Set<String> Q=set("قال قلت قول اقول يقول تقول نقول قالت قالو قلب قلوب قهوة قهو قبل قدام وقت اوقات دقيقة دقيق دقائق دقايق قريب قعد قاعد يقعد قام قوم يقوم قلم اقلام سوق اسواق طريق طرق فوق قديم قصير قوي قليل ورق ورقة اوراق رقبة قميص قمر بقي بقى يبقى تبقى لقى لقي يلقى شقة سرق يسرق حلق قطع يقطع قطة قفل يقفل قدر يقدر تقدر نقدر اقدر بقرة قرش قشر معلقة ملعقة ضيق عتيق قرد طبق فرق قلق يقلق رقص يرقص قرب يقرب حقيبة وقف يوقف يقف واقف ساق يسوق سواق قماش عقل عرق قاس قص قلي ازرق زرقاء دق يدق صدق يصدق ذاق ذوق قمح برق مقص احمق غرق يغرق حرق يحرق لصق");
    private static final Set<String> HEAVY=set("sˤ dˤ tˤ zˤ ðˤ");
    private static final Map<String,String> LEV_SUFFIX=defs("ها:h a,هم:h o n,نا:n a,كم:k o n,كن:k o n,ك:a k,ي:i");
    private static final Map<String,String> EGY_SUFFIX=defs("ها:h a,هم:h u m,نا:n a,ك:a k,ي:i");
    private static final Map<String,String> SAU_SUFFIX=defs("ها:h a,هم:h u m,نا:n a,كم:k u m,ك:i k,ي:i");
    private static final Map<String,String> SHORT=defs("إلى:ʔ i l a,الى:ʔ i l a,إل:ʔ i l a,عل:ʕ a l a,حت:ħ a t t a");
    private static final Map<String,String> OWN=defs("ق:qʔɡ,ج:dʒɡʒ,ث:θst,ذ:ðzd,ظ:ðzd,ض:dz,ط:t,ص:sz,س:sz,ء:ʔj,أ:ʔ,إ:ʔ,ؤ:ʔw,ئ:ʔj,ة:t,ز:zs,ت:t,د:dt");
    private static final String SHARPS="اٱىآ";
    private static final Set<String> DIGIT_H=set("واحده ثلاثه اربعه أربعه خمسه سته سبعه ثمانيه تسعه عشره");
    private final TinyVocaPhones frontend;
    private final Map<String,Words> lookup=new HashMap<>();
    private final Map<String,Map<String,String>> lexical=new HashMap<>();
    private final Map<String,Set<String>> formalQ=new HashMap<>();
    private final Assets assets;
    public TinyVocaDialects(TinyVocaPhones frontend,Assets assets)throws IOException,JSONException {
        this.frontend=frontend;this.assets=assets;
        String text=new String(read(assets.open("dialects.json"),128*1024),StandardCharsets.UTF_8);
        JSONObject d=new JSONObject(text),w=d.getJSONObject("words"),q=d.getJSONObject("q");
        for(String lang:new String[]{"arz","apc","ars"}){
            Map<String,String> entries=new HashMap<>();JSONObject wd=w.getJSONObject(lang);
            for(Iterator<String> it=wd.keys();it.hasNext();){String key=it.next();entries.put(key,wd.getString(key));}
            lexical.put(lang,entries);
            Set<String> named=new HashSet<>();JSONArray arr=q.optJSONArray(lang);
            if(arr!=null)for(int i=0;i<arr.length();i++)named.add(arr.getString(i));
            formalQ.put(lang,named);
        }
    }
    private static byte[] read(InputStream e,int max)throws IOException{
        try(InputStream in=e;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[16384];int n;
            while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("Tiny-voca dictionary exceeds its limit");out.write(b,0,n);}
            return out.toByteArray();
        }
    }
    private Words dictionary(String name){
        Words w=lookup.get(name);if(w==null){
            try{w=new Words(read(new InflaterInputStream(assets.open(name+".dat")),7*1024*1024));lookup.put(name,w);}
            catch(IOException e){throw new IllegalStateException("Cannot open the "+name+" Tiny-voca dictionary",e);}
        }
        return w;
    }
    private static final class Words {
        final byte[] data; final int[] at;
        Words(byte[] data){this.data=data;int n=1;for(byte c:data)if(c=='\n')n++;
            at=new int[n];int i=1;for(int j=0;j<data.length;j++)if(data[j]=='\n')at[i++]=j+1;
        }
        String get(String word){
            byte[] key=word.getBytes(StandardCharsets.UTF_8);int lo=0,hi=at.length;
            while(lo<hi){int mid=(lo+hi)/2,start=at[mid],end=start;
                while(end<data.length&&data[end]!=' '&&data[end]!='\n')end++;
                int cmp=0,count=end-start;
                for(int i=0;i<Math.min(key.length,count);i++){int x=(data[start+i]&255)-(key[i]&255);if(x!=0){cmp=x;break;}}
                if(cmp==0)cmp=count-key.length;
                if(cmp==0&&end<data.length&&data[end]==' '){int j=end+1;while(j<data.length&&data[j]!='\n')j++;return new String(data,end+1,j-end-1,StandardCharsets.UTF_8);}
                if(cmp<0)lo=mid+1;else hi=mid;
            }
            return null;
        }
    }
    private static Set<String> set(String s){return new HashSet<>(Arrays.asList(s.split(" ")));}
    private static Map<String,String> defs(String s){Map<String,String> r=new LinkedHashMap<>();for(String item:s.split(",")){int i=item.indexOf(':');r.put(item.substring(0,i),item.substring(i+1));}return r;}
    private static List<String> list(String... p){return new ArrayList<>(Arrays.asList(p));}
    private static List<String> seq(String p){return list(p.split(" "));}
    @SafeVarargs private static List<String> join(List<String>... p){List<String> r=new ArrayList<>();for(List<String>x:p)r.addAll(x);return r;}
    private static boolean in(String choices,char value){return choices.indexOf(value)>=0;}
    private static boolean in(String v,String... a){for(String x:a)if(x.equals(v))return true;return false;}
    private static boolean v(String p){return VOWELS.contains(p);}
    private static String skel(String s){return s.replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ٱ','ا').replace('ى','ي').replace('ؤ','و').replace('ئ','ي');}
    private static List<String> sub(List<String> p,int first){return p.subList(Math.min(first,p.size()),p.size());}
    private static boolean shortMark(Letter x){return x.has(F)||x.has(D)||x.has(K);}
    private static char fromVowel(String s){return in(s,"i","e")?K:in(s,"u","o")?D:F;}
    private static void strip(Letter x){x.marks.remove(F);x.marks.remove(D);x.marks.remove(K);}
    private static void stripTan(Letter x){x.marks.remove('\u064b');x.marks.remove('\u064c');x.marks.remove('\u064d');}
    private static String lettersText(List<Letter> u){StringBuilder out=new StringBuilder();for(Letter x:u){out.append(x.ch);for(char m:new TreeSet<>(x.marks))out.append(m);}return out.toString();}
    private static Word phones(String text){
        List<String> out=new ArrayList<>();int stress=-1;boolean pending=false;Matcher m=IPA.matcher(text);
        while(m.find()){
            String p=m.group();if(p.equals("ˈ")){pending=true;continue;}
            if(p.equals("ː")){if(!out.isEmpty())out.add(last(out));continue;}
            out.add(p);if(pending&&v(p)){stress=out.size()-1;pending=false;}
        }
        return new Word(out,stress);
    }
    private static Word shift(List<String> head,Word tail){return new Word(join(head,tail.phones),tail.stress<0?-1:tail.stress+head.size());}
    private static Word article(Word w,boolean start,boolean after){
        List<String> p=new ArrayList<>(w.phones);int s=w.stress;
        if(p.size()>2&&p.get(0).equals("ʔ")&&in(p.get(1),"a","i","e")){p.remove(0);if(s>0)s--;}
        if(p.isEmpty())return new Word(p,s);
        if(start){p.add(0,"ʔ");if(s>=0)s++;}
        else if(after){p.remove(0);if(s>=0)s--;}
        else p.set(0,"i");
        return new Word(p,s);
    }
    private static boolean sun(char c){return in(SUN,c);}
    private static boolean beginsV(Word w){return !w.phones.isEmpty()&&v(w.phones.get(0));}
    private Word lex(Words d,String w){String data=d.get(w);if(data==null)data=d.get(skel(w));if(data==null)return null;Word p=phones(data);return p.phones.isEmpty()?null:p;}
    private Word egyptian(String w,int depth){
        if(depth>8||w.length()<1)return null;Words dict=dictionary("arz");Word q=lex(dict,w);if(q!=null)return q;
        if(w.length()>4&&w.startsWith("ال")){
            q=lex(dict,w.substring(2));if(q!=null)return shift(list("i",sun(w.charAt(2))?q.phones.get(0):"l"),q);
        }
        if(w.length()>4&&w.startsWith("لل")){
            q=egyptian(w.substring(2),depth+1);if(q!=null&&!beginsV(q))return shift(list("l","i",sun(w.charAt(2))?q.phones.get(0):"l"),q);
        }
        if(w.length()>3&&in("وفبلك",w.charAt(0))){
            q=egyptian(w.substring(1),depth+1);if(q!=null){
                List<String> lead=seq(defs("و:w i,ف:f a,ب:b i,ل:l i,ك:k a").get(w.substring(0,1)));
                if(beginsV(q)){lead=lead.subList(0,1);if(q.phones.get(0).equals("i")){lead=new ArrayList<>(lead);lead.add("i");q=new Word(sub(q.phones,1),q.stress>0?q.stress-1:q.stress);}}
                return shift(lead,q);
            }
        }
        return null;
    }
    private Word levantine(String w,int depth){
        if(depth>8||w.length()<1)return null;Words dict=dictionary("apc");Word q=lex(dict,w);if(q!=null)return new Word(q.phones,-1);
        if(w.length()>4&&(w.startsWith("ال")||w.startsWith("لل"))){
            q=levantine(w.substring(2),depth+1);if(q==null||beginsV(q))return null;
            List<String> prefix=w.startsWith("لل")?list("l","i"):list("a");prefix.add(sun(w.charAt(2))?q.phones.get(0):"l");return shift(prefix,q);
        }
        if(w.length()>5&&in(w.substring(0,3),"وال","بال","هال","عال","فال","كال")){
            q=levantine(w.substring(3),depth+1);if(q==null||beginsV(q))return null;
            List<String> head=seq(defs("و:w i,ب:b i,ه:h a,ع:ʕ a,ف:f a,ك:k a").get(w.substring(0,1)));head.add(sun(w.charAt(3))?q.phones.get(0):"l");return shift(head,q);
        }
        Map<String,String> suffix=new LinkedHashMap<>(LEV_SUFFIX);suffix.put("ه","o");
        for(Map.Entry<String,String> e:suffix.entrySet()){
            int cancel=w.length()-e.getKey().length();if(cancel<3||!w.endsWith(e.getKey()))continue;
            String stem=w.substring(0,cancel);String raw=dict.get(stem);List<String> said=seq(e.getValue());
            if(raw!=null){q=phones(raw);if(!q.phones.isEmpty()&&!v(last(q.phones)))return new Word(join(q.phones,said),-1);}
            else if(stem.endsWith("ت")&&(raw=dict.get(stem.substring(0,stem.length()-1)+"ة"))!=null){
                q=phones(raw);if(q.phones.isEmpty())continue;List<String> p=q.phones.subList(0,q.phones.size()-1);
                boolean linked=v(said.get(0))&&p.size()>1&&v(p.get(p.size()-2));return new Word(join(p,linked?list("t"):list("i","t"),said),-1);
            }
        }
        if(w.length()>3&&in("وفبل",w.charAt(0))){
            q=levantine(w.substring(1),depth+1);if(q!=null){
                List<String> head=seq(defs("و:w,ف:f,ب:b,ل:l").get(w.substring(0,1)));
                if(!beginsV(q))head.add(in("بل",w.charAt(0))?"i":"a");
                return new Word(join(head,q.phones.get(0).equals("ʔ")&&w.charAt(1)=='ا'?sub(q.phones,1):q.phones),-1);
            }
        }
        return null;
    }
    private List<Letter> formalWord(String w,int depth){
        if(depth>8||w.length()<1)return null;Words d=dictionary("msa");String x=d.get(w);if(x==null)x=d.get(skel(w));
        if(x!=null)return frontend.letters(x);
        if(w.length()>4&&(w.startsWith("ال")||w.startsWith("لل"))){
            List<Letter> t=formalWord(w.substring(2),depth+1);if(t!=null){Letter a=new Letter(w.charAt(0));if(a.ch=='ل')a.marks.add(K);t.add(0,new Letter('ل'));t.add(0,a);return t;}
        }
        if(w.length()>3&&in("وفبلك",w.charAt(0))){
            List<Letter> t=formalWord(w.substring(1),depth+1);if(t!=null){Letter a=new Letter(w.charAt(0));a.marks.add(in("بل",a.ch)?K:F);t.add(0,a);return t;}
        }
        return null;
    }
    private static boolean put(List<Letter> u,List<Letter> other){
        if(other.size()!=u.size())return false;
        for(int i=0;i<u.size();i++){
            Letter a=u.get(i),b=other.get(i);
            if(a.has(DD)&&!b.has(DD))return false;
            if(i<u.size()-1&&!b.marks.isEmpty())for(char m:a.marks)if(m!=DD&&m!=S&&!b.has(m))return false;
        }
        for(int i=0;i<u.size();i++){
            Letter a=u.get(i),b=other.get(i);
            if(a.ch=='ا'&&in("أإآ",b.ch))a.ch=b.ch;
            if(a.marks.isEmpty()||a.marks.size()==1&&a.has(DD))a.marks.addAll(b.marks);
        }
        return true;
    }
    private static List<String> plain(List<String> p){List<String> r=new ArrayList<>();for(String x:p)r.add(x.equals("ɑ")?"a":x.equals("ɑː")?"aː":x.equals("e")?"i":x.equals("o")?"u":x);return r;}
    private static boolean containsSet(Set<Character> a,char... b){for(char c:b)if(a.contains(c))return true;return false;}
    private static String at(List<String> p,int i){return i>=0&&i<p.size()?p.get(i):"";}
    private boolean vowelFromSounds(List<Letter> u,List<String> p){
        int k=0,n=p.size();List<Set<Character>> got=new ArrayList<>();
        for(int i=0;i<u.size();i++){
            char c=u.get(i).ch;Set<Character> m=new HashSet<>();String x=at(p,k);String nxt=i+1<u.size()?String.valueOf(u.get(i+1).ch):"";
            if(i==1&&in("اٱ",c)&&in("وفبلك",u.get(0).ch)&&u.size()>3&&u.get(2).ch=='ل'){}
            else if(i>0&&in("اٱى",c)){
                if(!x.isEmpty()&&in("aɑ",x.charAt(0)))k++;
                else if(!got.isEmpty()&&got.get(got.size()-1).contains(F)){}
                else if(i!=u.size()-1)return false;
            }else if(in("اٱ",c)){
                if(x.equals("ʔ")){k++;x=at(p,k);}
                if(in(x,"a","i","u")){m.add(fromVowel(x));k++;}
            }else if(in("وي",c)&&!got.isEmpty()&&(c=='و'?in(x,"uː","oː","o"):in(x,"iː","eː","i","e"))){
                boolean wide=x.length()>1&&in("oe",x.charAt(0));got.get(got.size()-1).add(wide?F:c=='و'?D:K);if(wide)m.add(S);k++;
            }else if(c=='آ'){
                if(!x.equals("ʔ")||!at(p,k+1).equals("aː"))return false;k+=2;
            }else if(c=='ة'){
                if(!got.isEmpty())got.get(got.size()-1).add(F);if(x.equals("a"))k++;
            }else if(c=='ه'&&i==u.size()-1&&in(x,"u","a","o")){m.add(D);k++;}
            else{
                if(c=='ل'&&(i==1||i==2)&&in("اٱ",u.get(i-1).ch)&&!x.isEmpty()&&x.equals(at(p,k+1))){got.add(m);k++;continue;}
                String want=OWN.getOrDefault(String.valueOf(c),frontend.consonant(c));
                if(x.isEmpty()||!in(want,x.charAt(0)))return false;
                k++;String y=at(p,k);if(!y.isEmpty()&&y.equals(x)){m.add(DD);k++;y=at(p,k);}else if(u.get(i).has(DD))return false;
                if(in(nxt,"ا","ى")&&!y.isEmpty()&&in("aɑ",y.charAt(0)))m.add(F);
                else if(in(y,"a","i","u","e","o","ɑ")&&!(in(nxt,"ا","ى","ة")&&y.equals("a"))&&!(nxt.equals("ه")&&i+2==u.size()&&k==n-1)){
                    String z=at(p,k+1);
                    if(!(in(nxt,"و","ي")&&(k+1==n||!z.isEmpty()&&!in("wj",z.charAt(0)))&&in(y,"u","o","i","e"))){m.add(fromVowel(y));k++;}
                }else if(!nxt.isEmpty()&&!in(nxt,"ا","ى","ة","و","ي"))m.add(S);
                else if(!nxt.isEmpty()&&!y.isEmpty()&&!in("aeiouɑ",y.charAt(0)))m.add(S);
            }
            got.add(m);
        }
        if(k==n-1&&at(p,k).equals("n")&&at(p,k-1).equals("a")&&u.get(u.size()-1).ch=='ا'&&got.size()>1){Set<Character> a=got.get(got.size()-2);a.remove(F);a.add('\u064b');k++;}
        if(k<n)return false;
        for(int i=0;i<u.size();i++){Letter x=u.get(i);Set<Character> a=got.get(i);if(x.marks.isEmpty())x.marks.addAll(a);else if(x.marks.size()==1&&x.has(DD)){a.remove(S);x.marks.addAll(a);}}
        return true;
    }
    private static boolean longAt(List<Letter> u,int first,int j){
        if(j<=first||j>=u.size()||!u.get(j).marks.isEmpty())return false;char c=u.get(j).ch;
        return in("اى",c)||in("وي",c)&&(j==u.size()-1||!in("اىةوي",u.get(j+1).ch));
    }
    private static void shape(List<Letter> u){
        int n=u.size(),i=0;
        if(n>4&&in("وفبلك",u.get(0).ch)&&in("اٱ",u.get(1).ch)&&u.get(2).ch=='ل'){
            if(u.get(0).marks.isEmpty())u.get(0).marks.add(in("بل",u.get(0).ch)?K:F);i=3;
        }else if(n>4&&in("اٱ",u.get(0).ch)&&u.get(1).ch=='ل')i=2;
        else if(n>4&&in("وف",u.get(0).ch)){if(u.get(0).marks.isEmpty())u.get(0).marks.add(F);i=1;}
        final int first=i;
        if(n-first>4&&u.get(first).ch=='م'&&u.get(first+1).ch=='ت'&&u.get(first).marks.isEmpty()&&u.get(first+1).marks.isEmpty()&&!longAt(u,first,first+2)){
            u.get(first).marks.add(D);u.get(first+1).marks.add(F);
            if(n-first==5&&u.get(n-2).marks.isEmpty()&&!longAt(u,first,n-2)){u.get(n-2).marks.add(DD);u.get(n-2).marks.add(K);}
        }
        int prior=0;
        for(;i<n;i++){
            Letter l=u.get(i);char c=l.ch;
            if(longAt(u,first,i)||c=='آ'){prior=2;continue;}
            if(shortMark(l)||tanween(l)!=null||l.has(DA))prior=1;
            else if(l.has(S))prior=0;
            else if(i!=n-1&&c!='ة'){
                char nxt=u.get(i+1).ch;
                if(longAt(u,first,i+1)||in("ةآ",nxt)){l.marks.add(in("اىةآ",nxt)?F:nxt=='و'?D:K);prior=1;}
                else if(prior==1&&i+2<n&&!l.has(DD)&&!u.get(i+1).has(DD)&&(longAt(u,first,i+2)||u.get(i+2).ch=='ة'||i+3<n)){l.marks.add(S);prior=0;}
                else{
                    boolean w=false;for(int j=0;j<n;j++)if(u.get(j).ch=='و'&&longAt(u,first,j))w=true;
                    l.marks.add(prior==2?K:i==first&&c=='م'&&n-first>4&&!w?D:c=='إ'?K:F);prior=1;
                }
            }
        }
    }
    private void fill(List<Letter> u,String dialect){
        String b=bare(u,0);boolean needed=false;
        for(int i=0;i+1<u.size();i++){
            Letter a=u.get(i);char c=a.ch;
            if((a.marks.isEmpty()||a.marks.size()==1&&a.has(DD))&&!in("اٱىآة",c)&&!in("اىآ",u.get(i+1).ch)&&!(i>0&&in("وي",c))&&!(c=='ل'&&i>0&&in("اٱ",u.get(i-1).ch)))needed=true;
        }
        if(!needed)return;
        for(String x:(dialect.equals("arz")?new String[]{"arz","msa"}:dialect.equals("apc")?new String[]{"apc","msa","arz"}:new String[]{"msa","apc","arz"})){
            if(x.equals("msa")){
                List<Letter> a=formalWord(b,0);
                if(a!=null&&put(u,a)){
                    int n=u.size();Letter last=u.get(n-1);
                    if(last.ch=='ه'&&last.marks.isEmpty()&&n>2&&!ROOT_H.contains(b)&&!in("اوي",u.get(n-2).ch)){
                        List<Letter> feminine=formalWord(b.substring(0,b.length()-1)+"ة",0);Word cairo=egyptian(b,0);
                        if(feminine!=null&&(formalWord(b.substring(0,b.length()-1),0)==null||cairo!=null&&in(last(cairo.phones),"a","ɑ"))){
                            List<Letter> fem=frontend.letters(b.substring(0,b.length()-1)+"ة");put(fem,feminine);u.clear();u.addAll(fem);
                        }else last.marks.add(D);
                    }
                    return;
                }
            }else{
                Word got=x.equals("apc")?levantine(b,0):egyptian(b,0);
                if(got!=null&&vowelFromSounds(u,plain(got.phones)))return;
            }
        }
        shape(u);
    }
    private static boolean retainsQ(String w,Set<String> listed){
        for(String x:new String[]{w,CLITIC.matcher(w).replaceFirst("")})if(listed.contains(x)||listed.contains(x+"ة")||listed.contains(SUFFIX.matcher(x).replaceFirst("")))return true;
        return false;
    }
    private static boolean everydayQ(String w){
        for(String x:new String[]{w,CLITIC.matcher(w).replaceFirst("")})for(int i=0;i<3;i++){
            if(Q.contains(x)||Q.contains(x+"ة"))return true;String t=SUFFIX.matcher(x).replaceFirst("");if(t.length()<2||t.equals(x))break;x=t;
        }
        return false;
    }
    private static Word cairene(Word result){
        List<String> p=result.phones;List<String> o=new ArrayList<>();boolean heavy=false;for(String s:p)if(HEAVY.contains(s))heavy=true;
        for(int k=0;k<p.size();k++){
            String x=p.get(k),prev=at(p,k-1),next=at(p,k+1);
            if(heavy&&in(x,"a","aː"))x="ɑ"+x.substring(1);
            else if(in(x,"i","u")&&k<p.size()-1&&(HEAVY.contains(prev)||HEAVY.contains(next)||in(prev,"ħ","ʕ")||in(next,"ħ","ʕ")))x=x.equals("i")?"e":"o";
            o.add(x);
        }
        if(result.stress>=0)return new Word(o,result.stress);
        List<Integer> pos=new ArrayList<>(),weights=new ArrayList<>();for(int i=0;i<o.size();i++)if(v(o.get(i)))pos.add(i);
        int n=pos.size();if(n==0)return new Word(o,-1);
        for(int i=0;i<n;i++){int k=pos.get(i);int c=i+1<n?pos.get(i+1)-k-2:o.size()-k-1;weights.add(1+(o.get(k).endsWith("ː")?1:0)+Math.min(2,Math.max(0,c)));}
        int s;
        if(n==1||weights.get(n-1)>=3)s=pos.get(n-1);
        else if(n==2||weights.get(n-2)>=2)s=pos.get(n-2);
        else{int h=-1;for(int i=0;i<n-2;i++)if(weights.get(i)>=2)h=i;s=pos.get((n-3-h)%2==0?n-2:n-3);}
        return new Word(o,s);
    }
    Word say(String word,String dialect,boolean first,boolean afterVowel){
        Word p=word(word,dialect,first,afterVowel);return dialect.equals("arz")&&!p.phones.isEmpty()?cairene(p):p;
    }
    private Word word(String word,String dialect,boolean first,boolean afterVowel){
        List<Letter> u=frontend.letters(word);if(u.isEmpty())return new Word(list(),-1);
        if(DIGIT_H.contains(bare(u,0)))u.set(u.size()-1,new Letter('ة'));
        String exact=bare(u,0),bare=skel(exact);boolean apc=dialect.equals("apc"),arz=dialect.equals("arz");
        Map<String,String> lex=lexical.get(dialect);boolean typed=false;for(Letter l:u)if(!l.marks.isEmpty())typed=true;boolean typedEnd=typed&&!u.get(u.size()-1).marks.isEmpty();
        if(SHORT.containsKey(exact))return new Word(seq(SHORT.get(exact)),-1);
        if(exact.equals("ال"))return new Word(first?list("ʔ",arz?"i":"a","l"):afterVowel?list("l"):list("i","l"),-1);
        boolean al=exact.startsWith("ال");String raw=lex.get(bare);
        if(raw!=null&&!typed){
            Word w=phones(raw);List<String> p=w.phones;
            if(al&&!p.isEmpty()&&(in(p.get(0),"a","e","ʔ","i")&&in("l",at(p,1),at(p,2))||in(p.get(0),"a","e")&&at(p,1).equals(at(p,2))))return article(w,first,afterVowel);
            return w;
        }
        if(!typed){
            if(bare.length()>3&&in("وفبلك",bare.charAt(0))&&!bare.substring(1).startsWith("ال")&&lex.containsKey(bare.substring(1))){
                Word w=phones(lex.get(bare.substring(1)));List<String> p=w.phones;
                List<String> h=seq(defs("و:w a,ف:f a,ك:k a,ب:b i,ل:l i").get(bare.substring(0,1)));
                if(at(p,0).equals("ʔ")&&in(at(p,1),"i","e"))p=sub(p,1);
                return new Word(join(v(at(p,0))?h.subList(0,1):h,p),-1);
            }
            if(bare.length()>5&&bare.startsWith("عال"))return new Word(join(list("ʕ","a"),say(word.substring(1),dialect,false,true).phones),-1);
            if(bare.length()>4&&al&&lex.containsKey(bare.substring(2))&&!arz){Word w=phones(lex.get(bare.substring(2)));return article(shift(list("a",sun(bare.charAt(2))?at(w.phones,0):"l"),w),first,afterVowel);}
            if(arz){
                Word q=egyptian(exact,0);if(q!=null){
                    List<String> p=q.phones;String head=at(p,0);
                    if(al&&(in(head,"i","e")||head.equals("ʔ")&&in(at(p,1),"i","e"))&&((exact.length()>2&&exact.charAt(2)!='ت')||!in("l",at(p,0),at(p,1),at(p,2))))return article(q,first,afterVowel);
                    return first&&in(head,"i","a","u","e")?shift(list("ʔ"),q):q;
                }
            }
            for(Map.Entry<String,String> e:(arz?EGY_SUFFIX:apc?LEV_SUFFIX:SAU_SUFFIX).entrySet()){
                int n=bare.length()-e.getKey().length();if(n<=2||!bare.endsWith(e.getKey()))continue;String stem=bare.substring(0,n);
                if(lex.containsKey(stem)&&!in("اويىةه",stem.charAt(n-1))){Word p=phones(lex.get(stem));if(!v(last(p.phones)))return new Word(join(p.phones,seq(e.getValue())),-1);}
            }
            if(apc){Word q=levantine(exact,0);if(q!=null)return al&&at(q.phones,0).equals("a")?article(q,first,afterVowel):q;}
        }
        fill(u,dialect);
        int n=u.size();List<String> end=new ArrayList<>();boolean allah=ROOT_H.contains(bare)&&bare.contains("لل");
        if(!typed&&n>4){Letter before=u.get(n-3),tail=u.get(n-2);String suff=""+tail.ch+u.get(n-1).ch;
            if(in(suff,"ها","هم","كم","هن","كن","نا")&&!in("اوي",before.ch)&&shortMark(before)&&!before.has(DD)&&!ROOT_H.contains(bare)&&tail.ch!='ن'){strip(before);before.marks.add(S);}
        }
        if(n>1&&!allah&&!typedEnd){
            Letter x=u.get(n-1),prev=u.get(n-2);String vx=vowel(x);boolean tan=tanween(x)!=null||tanween(prev)!=null;
            if(tan&&AN.contains(bare)){}
            else if(tan&&in("اى",x.ch)){
                if(x.ch=='ا'){u.remove(n-1);stripTan(prev);}
                else{stripTan(x);stripTan(prev);prev.marks.add(F);}
            }else if(tan)stripTan(x);
            else if(x.ch=='ه'&&vx!=null&&!ROOT_H.contains(bare)&&n>2){
                if(in("اوي",prev.ch)&&!shortMark(prev))x.marks.clear();
                else{u.remove(n-1);strip(prev);end=arz?list("u"):apc?list("o"):list("a","h");}
            }else if(x.ch=='ك'&&vx!=null&&in(vx,"a","i")&&n>2&&!in(bare,"ذلك","كذلك","لذلك","بذلك")&&!in("اوي",prev.ch)){
                String prior=vowel(prev);if("a".equals(prior)||"u".equals(prior)||prior==null&&prev.has(S)||vx.equals("i")){
                    u.remove(n-1);strip(prev);end=list(vx,"k");
                }else x.marks.clear();
            }else if(vx!=null)strip(x);
        }
        Letter endLetter=u.get(u.size()-1);
        boolean nisba=end.isEmpty()&&!typedEnd&&u.size()>2&&endLetter.ch=='ي'&&endLetter.has(DD);
        if(nisba)endLetter.marks.clear();
        boolean marbuta=endLetter.ch=='ة'&&end.isEmpty()&&!typedEnd;
        String read=lettersText(u);boolean isArticle=u.size()>3&&in("اٱ",u.get(0).ch)&&u.get(1).ch=='ل';
        List<String> out=frontend.arWord(read,isArticle||first);if(out.isEmpty())return new Word(end,-1);
        if(isArticle&&!allah&&out.size()>1){out.set(1,first&&!arz?"a":"i");if(!first)out=new ArrayList<>(sub(out,afterVowel?2:1));}
        else if(!first&&in("اٱ",u.get(0).ch)&&!afterVowel&&out.size()>1&&!v(at(out,0))&&!v(at(out,1)))out.add(0,"i");
        if(out.isEmpty())return new Word(end,-1);
        if(out.contains("q")&&(arz?everydayQ(bare):!retainsQ(bare,formalQ.get(dialect))))Collections.replaceAll(out,"q",arz||apc?"ʔ":"ɡ");
        if(arz||apc){Collections.replaceAll(out,"dʒ",arz?"ɡ":"ʒ");Collections.replaceAll(out,"θ","s");Collections.replaceAll(out,"ð","z");Collections.replaceAll(out,"ðˤ","zˤ");}
        if(!in(bare,"او","اي","كي","لكي","لو")){
            List<String> r=new ArrayList<>();
            for(int k=0;k<out.size();k++){
                String a=out.get(k),b=at(out,k+1),c=at(out,k+2);
                if(a.equals("a")&&in(b,"j","w")&&!v(c)&&!c.equals(b)&&(!c.isEmpty()||end.isEmpty())){r.add(b.equals("j")?"eː":"oː");k++;}else r.add(a);
            }
            out=r;
        }
        if(nisba&&last(out).equals("iː"))out.set(out.size()-1,"i");
        if(marbuta&&apc&&last(out).equals("a")&&out.size()>1){
            String c=at(out,out.size()-2),v=at(out,out.size()-3);
            if(!(in(c,"ʕ","ħ","x","ɣ","h","ʔ","q","sˤ","dˤ","tˤ","zˤ","w")||c.equals("r")&&!in(v,"i","iː","e","eː")))out.set(out.size()-1,"e");
        }
        if(arz&&end.isEmpty()&&!marbuta&&!typedEnd&&in(last(out),"aː","iː","uː")){
            int count=0;for(String p:out)if(v(p))count++;if(count>1)out.set(out.size()-1,last(out).substring(0,1));
        }
        return new Word(join(out,end),-1);
    }
}
