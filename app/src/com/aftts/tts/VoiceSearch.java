package com.aftts.tts;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Build;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.ViewParent;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.WeakHashMap;

/** An empty provider searches the whole catalog. Search navigation never selects a speaking voice. */
final class VoiceSearch {
    static final String GEMINI="Gemini", GEMINI_ID="gemini-search:";
    static final String GEMINI_PICKER_TAG="af.gemini.voice.dropdown";
    static final String EXTRA_VOICE="af.search.voice-id";
    private static final int GLOBAL_FIELD=0x00af1111, PROVIDER_FIELD=0x00af1112;
    private static final int RESULT_LIMIT=100;
    private static final WeakHashMap<LinearLayout, CenterPadding> PADDING = new WeakHashMap<>();
    private VoiceSearch() {}
    static final class Hit {
        final String id,name,provider;
        Hit(String id,String name,String provider) {this.id=id;this.name=name;this.provider=provider;}
    }
    static List<Hit> matching(List<Catalog.Voice> voices,String[] gemini,String provider,String term) {
        String needle=term.trim().toLowerCase(Locale.ROOT);
        List<Hit> out=new ArrayList<>();
        if(needle.isEmpty()) return out;
        if(provider==null||GEMINI.equals(provider))
            for(String v:gemini) if(matches(v,needle)) out.add(new Hit(GEMINI_ID+v,v,GEMINI));
        if(!GEMINI.equals(provider)) for(Catalog.Voice v:voices) {
            String p=Catalog.providerOf(v);
            if(!GEMINI.equals(p) && (provider==null||provider.equals(p)) && v.name!=null && v.id!=null
                    && (matches(v.name,needle)||matches(v.engineName,needle))) out.add(new Hit(v.id,v.name,p));
        }
        out.sort((a,b)->{int n=a.name.compareToIgnoreCase(b.name); if(n==0)n=a.provider.compareToIgnoreCase(b.provider); return n==0?a.id.compareTo(b.id):n;});
        return out;
    }
    static boolean matches(String s,String needle) {return s!=null && s.toLowerCase(Locale.ROOT).contains(needle);}
    static EditText add(Base page,LinearLayout root,String provider) {
        boolean ar="ar".equals(page.uiLang());
        String hint=provider==null ? (ar?"بحث في كل الأصوات بالاسم":"Search all voices by name") : (ar?"بحث في أصوات ":"Search voices in ")+provider;
        EditText field=page.field("",false);
        field.setId(provider==null?GLOBAL_FIELD:PROVIDER_FIELD);
        field.setHint(hint);field.setContentDescription(hint);field.setSingleLine(true);
        field.setMinHeight(page.dp(48));field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setOnEditorActionListener((v,action,event)->{
            boolean enter=event!=null && (event.getKeyCode()==KeyEvent.KEYCODE_ENTER||event.getKeyCode()==KeyEvent.KEYCODE_NUMPAD_ENTER);
            if(action!=EditorInfo.IME_ACTION_SEARCH && !enter) return false;
            if(event==null||event.getAction()==KeyEvent.ACTION_UP) hide(field);
            return true;
        });
        root.addView(field);
        LinearLayout res=new LinearLayout(page);res.setOrientation(LinearLayout.VERTICAL);root.addView(res);
        field.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable e){
                res.removeAllViews();String query=e.toString();if(query.trim().isEmpty())return;
                List<Hit> all=matching(Catalog.stableSnapshot(),MainActivity.VOICES,provider,query);
                if(provider!=null)all.removeIf(h->GEMINI.equals(h.provider) ? root.findViewWithTag(GEMINI_PICKER_TAG)==null : root.findViewWithTag(h.id)==null);
                res.addView(page.text(ar?"نتائج البحث: "+all.size():"Search results: "+all.size(),14,4));
                int count=0;
                for(Hit h:all){
                    if(count++==RESULT_LIMIT)break;
                    Button b=page.button(provider==null?h.name+" ("+h.provider+")":h.name);
                    b.setOnClickListener(v->{
                        hide(field);
                        if(provider==null)page.startActivity(new Intent(page,ProviderActivity.class).putExtra("provider",h.provider).putExtra(EXTRA_VOICE,h.id));
                        else jumpToMatch(root,h.id);
                    });
                    res.addView(b);
                }
                if(all.size()>RESULT_LIMIT)res.addView(page.text(ar?"ضيّق البحث لرؤية بقية النتائج":"Narrow your search to see the other results",14,4));
            }
        });
        return field;
    }
    static void jumpToMatch(LinearLayout root,String id) {
        if(id==null)return;
        if(!id.startsWith(GEMINI_ID)){jump(root.findViewWithTag(id));return;}
        View view=root.findViewWithTag(GEMINI_PICKER_TAG);
        if(!(view instanceof Spinner))return;
        Spinner picker=(Spinner)view;
        String name=id.substring(GEMINI_ID.length());
        for(int i=0;i<picker.getCount();i++) if(name.equals(picker.getItemAtPosition(i))) {
            // No preferences are written; only an explicit Save commits the selected voice.
            picker.setSelection(i);
            jump(picker);
            return;
        }
    }
    static void hide(View v) {
        InputMethodManager ime=(InputMethodManager)v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if(ime!=null && v.getWindowToken()!=null)ime.hideSoftInputFromWindow(v.getWindowToken(),0);
    }
    static void jump(View target) {
        if(target==null)return;
        for(ViewParent up=target.getParent();up!=null;up=up.getParent()) {
            if(!(up instanceof ScrollView))continue;
            ScrollView scroll=(ScrollView)up;
            if(scroll.getChildCount()==0 || !(scroll.getChildAt(0) instanceof LinearLayout))return;
            LinearLayout body=(LinearLayout)scroll.getChildAt(0);
            CenterPadding padding=PADDING.get(body);
            if(padding==null){padding=new CenterPadding(body);PADDING.put(body,padding);}
            new Jump(target,scroll,body,padding,++padding.generation).register();
            return;
        }
        // A provider not using a ScrollView still gets its target focused.
        target.setFocusableInTouchMode(true);target.requestFocus();
        target.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,null);
    }
    private static final class CenterPadding {
        final int top,bottom;
        int before,after,generation;
        CenterPadding(LinearLayout body){top=body.getPaddingTop();bottom=body.getPaddingBottom();}
    }
    private static final class Jump implements ViewTreeObserver.OnPreDrawListener,ViewTreeObserver.OnWindowFocusChangeListener {
        final View target;
        final ScrollView scroll;
        final LinearLayout body;
        final CenterPadding padding;
        final int generation;
        final ViewTreeObserver tree;
        final long ready=SystemClock.uptimeMillis()+120;
        boolean requestedFocus;
        Jump(View target,ScrollView scroll,LinearLayout body,CenterPadding padding,int generation){
            this.target=target;this.scroll=scroll;this.body=body;this.padding=padding;this.generation=generation;
            tree=target.getViewTreeObserver();
        }
        void register(){tree.addOnPreDrawListener(this);tree.addOnWindowFocusChangeListener(this);target.postInvalidateOnAnimation();}
        void remove(){ViewTreeObserver o=tree.isAlive()?tree:target.getViewTreeObserver();o.removeOnPreDrawListener(this);o.removeOnWindowFocusChangeListener(this);}
        public void onWindowFocusChanged(boolean focused){if(focused)target.postInvalidateOnAnimation();}
        private boolean keyboardStillVisible(){
            if(Build.VERSION.SDK_INT<30)return false;
            WindowInsets insets=target.getRootWindowInsets();
            return insets!=null && insets.isVisible(WindowInsets.Type.ime());
        }
        public boolean onPreDraw(){
            if(!target.isAttachedToWindow()||generation!=padding.generation){remove();return true;}
            if(!target.hasWindowFocus()||target.getHeight()<=0||scroll.getHeight()<=0)return true;
            long now=SystemClock.uptimeMillis();
            if(now<ready || (now<ready+420 && keyboardStillVisible())){target.postInvalidateOnAnimation();return true;}
            if(!requestedFocus){target.setFocusableInTouchMode(true);target.requestFocus();requestedFocus=true;}
            Rect bounds=new Rect();target.getDrawingRect(bounds);body.offsetDescendantRectToMyCoords(target,bounds);
            int viewport=scroll.getHeight()-scroll.getPaddingTop()-scroll.getPaddingBottom();
            if(viewport<=0)return true;
            int center=bounds.centerY()-padding.before;
            int originalHeight=body.getHeight()-padding.before-padding.after;
            CenterScroll plan=CenterScroll.plan(viewport,originalHeight,center);
            if(plan.before!=padding.before||plan.after!=padding.after){
                padding.before=plan.before;padding.after=plan.after;
                body.setPaddingRelative(body.getPaddingStart(),padding.top+plan.before,body.getPaddingEnd(),padding.bottom+plan.after);
                target.postInvalidateOnAnimation();
                return true;
            }
            scroll.scrollTo(scroll.getScrollX(),plan.scrollY);
            remove();
            target.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,null);
            return true;
        }
    }
}
