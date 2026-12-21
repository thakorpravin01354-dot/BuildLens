package dev.buildlens.offline;

import android.app.*;
import android.content.*;
import android.content.ClipboardManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.nio.charset.CharacterCodingException;
import java.util.List;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private static final int OPEN = 12, EDIT_LIMIT = 32768;
    private static final int INK=0xff15382e, GREEN=0xff196349, SOFT=0xffe1eee6, MUTED=0xff50695f;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Future<?> job;
    private int revision;
    private ScrollView page;
    private LinearLayout body, results;
    private EditText editor;
    private TextView status;
    private String imported;
    private boolean updating;
    private boolean hindi;
    private Analyzer.Result current;
    private Button export;
    private String pendingReport;
    private static final int SAVE=13;
    private final ExecutorService writer=Executors.newSingleThreadExecutor();
    private final java.util.ArrayList<android.text.style.BackgroundColorSpan> highlights=new java.util.ArrayList<>();
    private void removeHighlights() {
        for (android.text.style.BackgroundColorSpan span:highlights) editor.getText().removeSpan(span);
        highlights.clear();
    }
    private void highlight(List<Analyzer.Hit> hits) {
        removeHighlights();
        if(imported!=null || hits.isEmpty()) return;
        Editable value=editor.getText();
        int row=1, start=0, index=0;
        for(int i=0;i<=value.length() && index<hits.size();i++) {
            if(i<value.length() && value.charAt(i)!='\n' && value.charAt(i)!='\r') continue;
            if(hits.get(index).line==row && start<i) {
                android.text.style.BackgroundColorSpan mark=new android.text.style.BackgroundColorSpan(0xff775119);
                highlights.add(mark);
                value.setSpan(mark,start,i,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                while(index<hits.size() && hits.get(index).line==row) index++;
            }
            if(i+1<value.length() && value.charAt(i)=='\r' && value.charAt(i+1)=='\n') i++;
            start=i+1;
            row++;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
    private LinearLayout column() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        return col;
    }
    private void add(LinearLayout parent, View v, int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1,-2);
        params.topMargin = dp(margin);
        parent.addView(v,params);
    }
    private TextView text(LinearLayout parent, String value, int size, int color, boolean bold, int gap) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setText(value);
        add(parent,t,gap);
        return t;
    }
    private Button button(String label, boolean primary, View.OnClickListener action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(15);
        b.setTextColor(primary ? Color.WHITE : INK);
        b.setBackground(round(primary ? GREEN : SOFT,12));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(4),dp(10),dp(4),dp(10));
        b.setMinimumHeight(dp(48));
        b.setOnClickListener(action);
        return b;
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        page = new ScrollView(this);
        page.setFitsSystemWindows(true);
        page.setFillViewport(true);
        body = column();
        body.setPadding(dp(18),dp(22),dp(18),dp(36));
        body.setFocusableInTouchMode(true);
        page.addView(body);
        setContentView(page);
        text(body,"BUILDLENS     /     OFFLINE     0.3.0",13,GREEN,true,0);
        text(body,"Check a build log",28,INK,true,9);
        text(body,"Long-press to paste, or open a UTF-8 log up to 2 MiB.",15,MUTED,false,5);
        editor = new EditText(this);
        editor.setSaveEnabled(false);
        editor.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE |
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setHint("Paste build output here");
        editor.setHintTextColor(0xffb6cdc3);
        editor.setBackground(round(INK,15));
        editor.setTextColor(Color.WHITE);
        editor.setTextSize(14);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setPadding(dp(13),dp(13),dp(13),dp(13));
        editor.setLines(5);
        editor.setVerticalScrollBarEnabled(true);
        editor.setFilters(new InputFilter[]{(src,start,end,dest,a,b) -> {
            if(dest.length()-(b-a)+end-start <= EDIT_LIMIT) return null;
            Toast.makeText(this,"Paste limit is 32,768 characters. Use Open file for longer logs.",Toast.LENGTH_LONG).show();
            return dest.subSequence(a,b);
        }});
        add(body,editor,14);
        add(body,button("Analyze log",true,v -> analyze(null)),10);
        LinearLayout actions = new LinearLayout(this);
        Button[] buttons = {
            button("Open file",false,v -> pick()),
            button("Sample",false,v -> {
                if (imported==null && (editor.length()==0 || Analyzer.SAMPLE.equals(editor.getText().toString()))) sample();
                else new AlertDialog.Builder(this).setMessage("Replace this log with the example?")
                        .setNegativeButton("Cancel",null).setPositiveButton("Replace",(d,i)->sample()).show();
            }),
            button("Clear",false,v -> {
                reset();
                setLog("");
                status.setText("Ready for a new log.");
                page.scrollTo(0,0);
                editor.requestFocus();
            })
        };
        for (int i=0;i<buttons.length;i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,-2, i==0 ? 1.25f : 1f);
            p.leftMargin = i==0 ? 0 : dp(7);
            actions.addView(buttons[i],p);
        }
        add(body,actions,9);
        hindi=getPreferences(MODE_PRIVATE).getBoolean("hindi",false);
        Switch language=new Switch(this);
        language.setText("हिन्दी में सुझाव  ·  Hindi advice");
        language.setChecked(hindi);
        language.setMinHeight(dp(48));
        language.setOnCheckedChangeListener((view,enabled) -> {
            hindi=enabled;
            getPreferences(MODE_PRIVATE).edit().putBoolean("hindi",enabled).apply();
            if(current!=null) render(current,true);
        });
        add(body,language,6);
        export=button("Save report · No raw log",false,v->saveReport());
        export.setVisibility(View.GONE);
        add(body,export,4);
        status = text(body,"",15,GREEN,true,18);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        results = column();
        add(body,results,0);
        text(body,"Local matching only. Check the evidence before changing your build. Clear sensitive logs after use.",13,MUTED,false,16);
        editor.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s) {
                if(!updating) {
                    reset();
                    status.setText("Tap Analyze log to check this text.");
                }
            }
        });
        body.requestFocus();
        Object prior = getLastNonConfigurationInstance();
        if (prior instanceof String) {
            setLog((String)prior);
            if (!((String)prior).isEmpty()) analyze(null);
        } else if(saved==null) sample();
        else status.setText("Session restored without log content. Reopen your file.");
    }

    @Override public Object onRetainNonConfigurationInstance() {
        return imported==null ? editor.getText().toString() : imported;
    }
    private void reset() {
        revision++;
        current=null;
        status.setTextColor(GREEN);
        export.setVisibility(View.GONE);
        if(job!=null) job.cancel(true);
        removeHighlights();
        results.removeAllViews();
    }
    private void setLog(String log) {
        updating=true;
        imported=log.length()>EDIT_LIMIT ? log : null;
        editor.setEnabled(imported==null);
        editor.setText(imported==null ? log : "Full file loaded. Preview only. Clear to edit.\n"+log.substring(0,500)+"…");
        updating=false;
    }
    private void sample() {
        setLog(Analyzer.SAMPLE);
        analyze(null);
    }
    private void pick() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try { startActivityForResult(intent, OPEN); }
        catch(ActivityNotFoundException e) { status.setText("No document picker available. Paste a short log."); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==SAVE) {
            final String report=pendingReport;
            pendingReport=null;
            if(result!=RESULT_OK || data==null || data.getData()==null) return;
            if(report==null) { notifyUser("Please save again after rotation."); return; }
            final Uri dest=data.getData();
            writer.execute(()->{
                try(OutputStream out=getContentResolver().openOutputStream(dest,"wt")) {
                    if(out==null) throw new IOException();
                    out.write(report.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                } catch(Exception e) {notifyUser("Save failed. Choose a writable folder.");return;}
                notifyUser("Report saved.");
            });
            return;
        }
        if(request==OPEN && result==RESULT_OK && data!=null && data.getData()!=null)
            analyze(data.getData());
    }
    private void analyze(Uri file) {
        reset();
        final int token=revision;
        final String original=imported!=null ? imported : editor.getText().toString();
        InputMethodManager ime = getSystemService(InputMethodManager.class);
        if(ime!=null) ime.hideSoftInputFromWindow(editor.getWindowToken(),0);
        body.requestFocus();
        status.setText(file==null ? "Checking log…" : "Reading file…");
        job=worker.submit(() -> {
            try {
                final String log;
                if(file!=null) {
                    try(InputStream stream=getContentResolver().openInputStream(file)) {
                        log=Analyzer.read(stream);
                    }
                } else log=original;
                Analyzer.Result analysis=Analyzer.analyze(log);
                runOnUiThread(() -> {
                    if(token!=revision) return;
                    if(file!=null) setLog(log);
                    render(analysis,Analyzer.SAMPLE.equals(log));
                });
            } catch(Exception e) {
                String message=e instanceof CharacterCodingException ? "Choose a UTF-8 text file." :
                        e instanceof IllegalArgumentException && e.getMessage()!=null ? e.getMessage() :
                        "Cannot read this file. Choose a local text log.";
                runOnUiThread(() -> {if(token==revision) status.setText(message);});
            }
        });
    }
    private void notifyUser(String msg) {
        runOnUiThread(()->Toast.makeText(getApplicationContext(),msg,Toast.LENGTH_SHORT).show());
    }
    private void saveReport() {
        if(current==null) return;
        pendingReport=current.report(hindi);
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/plain").putExtra(Intent.EXTRA_TITLE,"BuildLens-report.txt");
        try { startActivityForResult(intent,SAVE); }
        catch(ActivityNotFoundException ex) {pendingReport=null;notifyUser("No document picker available.");}
    }
    private void render(Analyzer.Result analysis,boolean example) {
        removeHighlights();
        results.removeAllViews();
        current=analysis;
        export.setVisibility(View.VISIBLE);
        List<Analyzer.Hit> hits=analysis.hits;
        highlight(hits);
        String prefix=example ? "Sample  ·  " : "";
        status.setText(prefix+analysis.summary());
        status.setTextColor(analysis.outcome.equals("FAILED") ? 0xff92351c : GREEN);
        List<Analyzer.Hit> ordered=new java.util.ArrayList<>(hits);
        if(analysis.lead!=null) {ordered.remove(analysis.lead);ordered.add(0,analysis.lead);}
        for(Analyzer.Hit hit:ordered) {
            LinearLayout card=column();
            card.setBackground(round(Color.WHITE,16));
            card.setPadding(dp(15),dp(14),dp(15),dp(16));
            String severity=analysis.severity(hit);
            int accent=severity.equals("Info") ? GREEN : hit.warning ? 0xff815000 : 0xff94351b;
            text(card,"LINE "+hit.line+"   /   "+severity+"  ·  "+analysis.level(hit),13,accent,true,0);
            text(card,hit.title,20,INK,true,4);
            TextView evidence=text(card,hit.evidence,14,0xff543604,false,10);
            evidence.setTypeface(Typeface.MONOSPACE);
            evidence.setBackground(round(0xffffedbe,8));
            evidence.setPadding(dp(10),dp(9),dp(10),dp(9));
            evidence.setTextIsSelectable(true);
            String advice=hit.solution(hindi);
            text(card,advice,16,INK,false,10).setTextIsSelectable(true);
            add(card,button(hindi ? "सुझाव कॉपी करें" : "Copy solution",false,v->{
                ClipboardManager manager=getSystemService(ClipboardManager.class);
                if(manager!=null) {
                    manager.setPrimaryClip(ClipData.newPlainText("BuildLens",advice));
                    notifyUser(hindi ? "कॉपी हो गया" : "Solution copied");
                }
            }),12);
            add(results,card,12);
        }
        if(!example) page.post(() -> page.smoothScrollTo(0,Math.max(0,status.getTop()-dp(40))));
    }
    @Override protected void onDestroy() {
        revision++;
        worker.shutdownNow();
        writer.shutdown();
        super.onDestroy();
    }
}
