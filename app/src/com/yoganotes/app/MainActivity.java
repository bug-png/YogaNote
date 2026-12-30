package com.yoganotes.app;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.*;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.text.*;
import org.json.JSONObject;
import org.json.JSONArray;
import java.net.*;
import java.text.SimpleDateFormat;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** YogaNotes v3.4 — Saber-style interface (layout/icon shapes reimplemented by us; no Saber GPL code or assets copied), plain Java, no AndroidX.
 *  Tailored for Lenovo Yoga Book gen1 Android 6.0.1 (Atom x5, 4GB, Create Pad EMR pen).
 *  Stroke rendering: perfect-freehand-style outline polygon (streamline smoothing,
 *  pressure/velocity thinning, round caps, taper), reimplemented in Java from the
 *  method of perfect-freehand by Steve Ruiz (MIT License). No Saber GPL code copied. */
public class MainActivity extends Activity {
    static final int PW=1600, PH=1000; // legacy blank page (pre-3.6 books)
    // Page sizes at ~150dpi. New notebooks default A4 portrait 210x297mm.
    static final String[][] PAGE_SIZES={
        {"A4","A4（210×297）","1240","1754","595","842"},
        {"A4L","A4 橫向","1754","1240","842","595"},
        {"A5","A5（148×210）","874","1240","420","595"},
        {"Letter","Letter（216×279）","1275","1650","612","792"}};
    static int[] pageSizePx(String key){
        if(key!=null&&key.startsWith("custom:")){
            try{ String[] a=key.substring(7).split("x");
                int w=Integer.parseInt(a[0]),h=Integer.parseInt(a[1]);
                if(w>=50&&w<=600&&h>=50&&h<=600)
                    return new int[]{Math.round(w*150f/25.4f),Math.round(h*150f/25.4f)};
            }catch(Exception e){}
        }
        for(String[] r:PAGE_SIZES) if(r[0].equals(key))
            return new int[]{Integer.parseInt(r[2]),Integer.parseInt(r[3])};
        return null;
    }
    static int[] pageSizePt(String key){
        if(key!=null&&key.startsWith("custom:")){
            try{ String[] a=key.substring(7).split("x");
                int w=Integer.parseInt(a[0]),h=Integer.parseInt(a[1]);
                if(w>=50&&w<=600&&h>=50&&h<=600)
                    return new int[]{Math.round(w*72f/25.4f),Math.round(h*72f/25.4f)};
            }catch(Exception e){}
        }
        for(String[] r:PAGE_SIZES) if(r[0].equals(key))
            return new int[]{Integer.parseInt(r[4]),Integer.parseInt(r[5])};
        return null;
    }
    String bookPageSizeKey(File book){
        if(book==null) return null;
        String k=readText(new File(book,"pagesize.txt"),"").trim();
        return pageSizePx(k)!=null?k:null;
    }
    // Real installed version, read from PackageManager in onCreate.
    // (v4.2 bug: these were hardcoded 24/"4.1" while the manifest said
    // 25/"4.2", so the app installed fine but kept reporting 4.1 and
    // re-prompting for the same update forever.)
    static int VERSION_CODE=33;
    static String VERSION_NAME="5.0";
    void loadInstalledVersion(){
        try{
            android.content.pm.PackageInfo pi=getPackageManager()
                .getPackageInfo(getPackageName(),0);
            if(pi!=null&&pi.versionCode>0){ VERSION_CODE=pi.versionCode;
                if(pi.versionName!=null&&pi.versionName.length()>0)
                    VERSION_NAME=pi.versionName; }
        }catch(Throwable e){}
    }
    static final String UPDATE_URL="https://raw.githubusercontent.com/bug-png/YogaNote/main/version.json";
    static final int REQ_IMPORT_HOME=41, REQ_IMPORT_BOOK=42, REQ_INSERT_IMG=43;
    // pen types stored in stroke file: 0 ballpoint, 1 highlighter, 3 fountain, 4 pencil
    static final int PEN_BALL=0, PEN_HL=1, PEN_FOUNTAIN=3, PEN_PENCIL=4, PEN_TAPE=5;
    static final int LAYER_INK=0, LAYER_TAPE=1;
    static final int PAGE_MAGIC=0x594E3501; // "YN5\1" page format v5 (layer+flags per stroke)
    Handler ui=new Handler(Looper.getMainLooper());
    File root; SharedPreferences prefs;
    File curBook; List<File> pages=new ArrayList<File>(); int pageIdx=0;
    String curBookName="", curNotionLabel=""; int openGen=0;
    CanvasView canvas;
    TextView pageTv, titleTv;
    LinearLayout toolRow; View sheetPanel; TextView sizeLabel;
    int prevPenType=-1; // pen to return to after erasing (v4.4)
    static List<Stroke> clipboard=null; static List<PageImage> clipboardImages=null;
    FrameLayout editorRoot; View paperPanel;
    View editorBar, pagePill, restoreBtn, leftTools, bottomBar; TextView savedTv, zoomTv; boolean toolbarHidden=false;
    LinearLayout colorRow; boolean pageLocked=false, panMode=false;
    // Editor viewport/tool snapshot: settings/dialogs/recreate must return
    // to the exact zoom+pan+page+tool, not refit to 1.0x.
    static class EditorState{ String book; int page,toolMode,penType,color;
        float scale,offX,offY,fitScale,baseSize,centerPageX,centerPageY; int viewW,viewH;
        boolean locked,pan,hidden; }
    EditorState pendingEditor=null;
    EditorState captureEditor(){
        if(canvas==null||curBook==null||!canvas.fitted) return null;
        EditorState e=new EditorState(); e.book=curBook.getAbsolutePath(); e.page=pageIdx;
        e.scale=canvas.scale; e.offX=canvas.offX; e.offY=canvas.offY; e.fitScale=canvas.fitScale;
        e.viewW=canvas.getWidth(); e.viewH=canvas.getHeight();
        e.centerPageX=(e.viewW/2f-e.offX)/e.scale; e.centerPageY=(e.viewH/2f-e.offY)/e.scale;
        e.toolMode=canvas.toolMode; e.penType=canvas.penType; e.color=canvas.color;
        e.baseSize=canvas.baseSize; e.locked=pageLocked; e.pan=panMode; e.hidden=toolbarHidden;
        return e;
    }
    void stashEditor(){ EditorState e=captureEditor(); if(e!=null) pendingEditor=e; }
    // v4.5: persistent zoom/pan per notebook+page. Store zoom RATIO
    // (scale/fitScale) + centre page point, so reopening (even after
    // app restart / different viewport) returns to same size/position.
    String viewKey(){ return curBook==null?null:"view_"+curBook.getName()+"_"+pageIdx; }
    void saveViewport(){
        if(canvas==null||curBook==null||!canvas.fitted||canvas.getWidth()<=0) return;
        String k=viewKey(); if(k==null) return;
        float ratio=canvas.scale/Math.max(0.01f,canvas.fitScale);
        float cx=(canvas.getWidth()/2f-canvas.offX)/canvas.scale;
        float cy=(canvas.getHeight()/2f-canvas.offY)/canvas.scale;
        prefs.edit().putFloat(k+"_ratio",ratio).putFloat(k+"_cx",cx)
            .putFloat(k+"_cy",cy).apply();
    }
    EditorState savedViewport(){
        if(curBook==null) return null;
        String k=viewKey(); if(k==null||!prefs.contains(k+"_ratio")) return null;
        EditorState e=new EditorState(); e.book=curBook.getAbsolutePath(); e.page=pageIdx;
        e.fitScale=1f; e.scale=Math.max(0.2f,Math.min(8f,prefs.getFloat(k+"_ratio",1f)));
        e.centerPageX=prefs.getFloat(k+"_cx",0); e.centerPageY=prefs.getFloat(k+"_cy",0);
        e.viewW=-1; e.viewH=-1; // force ratio+centre path in fit()
        e.toolMode=canvas!=null?canvas.toolMode:0;
        e.penType=canvas!=null?canvas.penType:PEN_BALL;
        e.color=canvas!=null?canvas.color:0xFF111111;
        e.baseSize=canvas!=null?canvas.baseSize:4;
        return e;
    }
    volatile boolean importCancel=false;
    volatile String importPrefix=""; // batch pack: "第 i/n 本" shown in page progress
    boolean syncLoad=false; // seed/test harness only; real use loads async
    // single-thread save queue: writes are FIFO, sequence-numbered, and a
    // deleted page's pending saves are cancelled by sequence (no resurrection)
    static final java.util.concurrent.ExecutorService SAVE_EXEC=
        java.util.concurrent.Executors.newSingleThreadExecutor();
    static final java.util.concurrent.atomic.AtomicLong SAVE_SEQ=
        new java.util.concurrent.atomic.AtomicLong(0);
    static final java.util.Map<String,Long> SAVE_CANCELLED=
        java.util.Collections.synchronizedMap(new java.util.HashMap<String,Long>());
    static void cancelSavesFor(File f){ SAVE_CANCELLED.put(f.getAbsolutePath(),SAVE_SEQ.get()); }
    // v4.0 ANR fix: every disk scan / metadata write / page-file surgery
    // runs on this single ordered IO queue, never on the UI thread.
    // Ordering matters: a home/open scan queued after a rename/tag write
    // always sees the write. Heavy page rendering has its own queue so a
    // dense redraw cannot stall metadata, and thumbnails keep theirs.
    static final java.util.concurrent.ExecutorService IO_EXEC=
        java.util.concurrent.Executors.newSingleThreadExecutor();
    static final java.util.concurrent.ExecutorService RENDER_EXEC=
        java.util.concurrent.Executors.newSingleThreadExecutor();
    static boolean isMainThread(){ return Looper.myLooper()==Looper.getMainLooper(); }
    /** Wait (background threads only) until every save queued so far has
     *  hit disk. Readers of page files (load/thumb/export/backup/Notion)
     *  call this first, which replaces the old UI-thread flush-and-wait:
     *  ordering is preserved, the UI never blocks. No-op on main thread
     *  by design -- a main-thread caller must enqueue, not wait. */
    static void awaitSaveBarrierBg(){
        if(isMainThread()) return;
        final java.util.concurrent.CountDownLatch latch=
            new java.util.concurrent.CountDownLatch(1);
        SAVE_EXEC.execute(new Runnable(){public void run(){ latch.countDown(); }});
        try{ latch.await(30,java.util.concurrent.TimeUnit.SECONDS); }
        catch(Exception e){}
    }
    static void awaitIoBarrierBg(){
        if(isMainThread()) return;
        final java.util.concurrent.CountDownLatch latch=
            new java.util.concurrent.CountDownLatch(1);
        IO_EXEC.execute(new Runnable(){public void run(){ latch.countDown(); }});
        try{ latch.await(30,java.util.concurrent.TimeUnit.SECONDS); }
        catch(Exception e){}
    }
    // ---- main-thread timing log: any main op >50ms is appended to
    // crash.log (op name + ms only; never note names, never any token).
    // The write itself is queued to IO_EXEC so logging cannot block UI.
    static final java.util.Map<String,Long> TIMING_LAST=
        java.util.Collections.synchronizedMap(new java.util.HashMap<String,Long>());
    void logMainOp(String op,long t0){
        long ms=System.currentTimeMillis()-t0;
        if(ms<=50) return;
        String safe=op==null?"op":op.replaceAll("[^A-Za-z0-9_.-]","_");
        if(safe.length()>64) safe=safe.substring(0,64);
        long now=System.currentTimeMillis();
        Long last=TIMING_LAST.get(safe);
        if(last!=null&&now-last<5000) return; // throttle repeats (onDraw)
        TIMING_LAST.put(safe,now);
        final String line="SLOW-MAIN "+safe+" "+ms+"ms YogaNotes "
            +VERSION_NAME+" ("+VERSION_CODE+") "
            +new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date())+"\n";
        android.util.Log.w("YogaPerf",line.trim());
        IO_EXEC.execute(new Runnable(){public void run(){
            try{
                File dir=new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS),"YogaNotes");
                dir.mkdirs();
                File f=new File(dir,"crash.log");
                FileWriter fw=new FileWriter(f,true); fw.write(line); fw.close();
            }catch(Throwable e){
                try{ File f=new File(getFilesDir(),"crash.log");
                    FileWriter fw=new FileWriter(f,true); fw.write(line); fw.close();
                }catch(Throwable ignored){}
            }
        }});
    }
    /** Catch-all: Looper dispatch timing. Any single main-thread message
     *  (click, layout, draw, callback) over 50ms lands in crash.log with
     *  the handler/callback class only -- no message contents. */
    void installMainTiming(){
        try{
            Looper.getMainLooper().setMessageLogging(new android.util.Printer(){
                long start=0;
                public void println(String x){
                    if(x==null) return;
                    if(x.startsWith(">>>>>")) start=System.currentTimeMillis();
                    else if(x.startsWith("<<<<<")&&start>0){
                        long t0=start; start=0;
                        // x: "<<<<< Finished to Handler (...) {code} callback"
                        String op="dispatch";
                        int h=x.indexOf("Handler (");
                        if(h>=0){ int e=x.indexOf(')',h);
                            if(e>h) op="dispatch:"+x.substring(h+9,e); }
                        logMainOp(op,t0);
                    }
                }});
        }catch(Throwable ignored){}
    }
    void setSaved(String t){ if(savedTv!=null) savedTv.setText(t); }
    static final ThreadLocal<float[][]> BUFS=new ThreadLocal<float[][]>();
    static Bitmap bgCacheBmp=null; static String bgCacheKey=null;
    String homeQuery=""; String homeFolder="__recent"; LinearLayout folderRow; View selBar;

    // ---------- Saber-style palette: warm cream + yellow accent + charcoal ----------
    // Colours/layout studied from Saber (GPL-3.0) screenshots; values and all
    // drawing code are our own reimplementation, no Saber assets copied.
    boolean dark(){ return prefs.getBoolean("dark",false); }
    int C(String k){
        boolean d=dark();
        if(k.equals("primary")) return d?0xFFFFD54F:0xFF7C5E00;
        if(k.equals("onPrimary")) return d?0xFF3A2C00:0xFFFFFFFF;
        if(k.equals("primaryContainer")) return d?0xFF5A4700:0xFFFFE08A;
        if(k.equals("onPrimaryContainer")) return d?0xFFFFE08A:0xFF2A2000;
        if(k.equals("secondaryContainer")) return d?0xFF3D382C:0xFFF1E4C3;
        if(k.equals("onSecondaryContainer")) return d?0xFFEDE2CC:0xFF2E2A1E;
        if(k.equals("surface")) return d?0xFF211D13:0xFFFFFBF0;
        if(k.equals("surfaceContainer")) return d?0xFF211E18:0xFFF7EFE0;
        if(k.equals("surfaceContainerHigh")) return d?0xFF2C2820:0xFFEDE2CC;
        if(k.equals("onSurface")) return d?0xFFECE5D8:0xFF201B10;
        if(k.equals("onSurfaceVariant")) return d?0xFFC9BFA9:0xFF5C5546;
        if(k.equals("outline")) return d?0xFF938A76:0xFF8A8170;
        if(k.equals("canvasBg")) return d?0xFF211D13:0xFFE0D2B4;
        if(k.equals("selectedCircle")) return 0xFFF2E3B3;
        if(k.equals("onSelectedCircle")) return 0xFF2A2410;
        return 0xFF000000;
    }
    int dp(float v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    GradientDrawable round(int bg,float r){
        GradientDrawable g=new GradientDrawable(); g.setColor(bg); g.setCornerRadius(dp(r)); return g;
    }
    Drawable ripple(int bg,float r){
        GradientDrawable mask=round(0xFFFFFFFF,r);
        return new RippleDrawable(ColorStateList.valueOf((C("primary")&0x00FFFFFF)|0x33000000),round(bg,r),mask);
    }

    // ---------- v4.7 translations: zh-HK (default) / zh-TW / zh-CN / en ----------
    // Main-interface strings go through T() (tv/toast/sheetMenu/confirm).
    // Deep dialogs not in the table stay Cantonese -- honest partial cover.
    String lang(){ return prefs==null?"hk":prefs.getString("lang","hk"); }
    static final String[][] TR={
     {"設定","設定","设置","Settings"},{"  設定","  設定","  设置","  Settings"},
     {"深色模式","深色模式","深色模式","Dark mode"},{"淺色模式","淺色模式","浅色模式","Light mode"},
     {"省電模式","省電模式","省电模式","Power saving"},{"筆尖除錯資訊","筆尖除錯資訊","笔尖调试信息","Pen debug info"},
     {"掌托防誤觸","掌托防誤觸","掌托防误触","Palm rejection"},{"手指都可以寫","手指也可以寫","手指也可以写","Finger drawing"},
     {"筆壓反應強啲","筆壓反應強一點","笔压反应强一点","Stronger pressure response"},
     {"擦完自動返筆","擦完自動回筆","擦完自动回笔","Return to pen after erasing"},
     {"寫字手感","寫字手感","写字手感","Pen feel"},{"筆跡平滑","筆跡平滑","笔迹平滑","Stroke smoothing"},
     {"平衡","平衡","平衡","Balanced"},{"順滑","順滑","顺滑","Smooth"},
     {"筆壓測試","筆壓測試","笔压测试","Pressure test"},{"更新","更新","更新","Updates"},
     {"檢查更新","檢查更新","检查更新","Check for updates"},{"語言","語言","语言","Language"},
     {"最近筆記","最近筆記","最近笔记","Recent notes"},{"搜尋筆記本","搜尋筆記本","搜索笔记本","Search notebooks"},
     {"匯入試卷／備份／批量包","匯入試卷／備份／批量包","导入试卷／备份／批量包","Import exam / backup / pack"},
     {"Notion 筆記","Notion 筆記","Notion 笔记","Notion notes"},{"多選上傳","多選上傳","多选上传","Multi-select upload"},
     {"完成多選","完成多選","完成多选","Done selecting"},{"取消","取消","取消","Cancel"},
     {"全選","全選","全选","Select all"},{"清除","清除","清除","Clear"},
     {"上傳去 Notion","上傳到 Notion","上传到 Notion","Upload to Notion"},
     {"最近","最近","最近","Recent"},{"全部","全部","全部","All"},{"未分類","未分類","未分类","Uncategorised"},
     {"＋ 資料夾","＋ 資料夾","＋ 文件夹","＋ Folder"},{"改名","改名","改名","Rename"},
     {"刪除資料夾","刪除資料夾","删除文件夹","Delete folder"},{"刪除","刪除","删除","Delete"},
     {"載入緊筆記…","載入筆記中…","加载笔记中…","Loading notes…"},
     {"  新筆記","  新筆記","  新笔记","  New note"},{"新筆記","新筆記","新笔记","New note"},
     {"搵唔到筆記本","找不到筆記本","找不到笔记本","No notebooks found"},
     {"未有筆記","還沒有筆記","还没有笔记","No notes yet"},
     {"撳右下角「新筆記」開始寫，或者匯入一份試卷操卷","點右下角「新筆記」開始寫，或者匯入一份試卷練習","点右下角「新笔记」开始写，或者导入一份试卷练习","Tap New note to start, or import an exam paper"},
     {"Yoga 手寫筆記","Yoga 手寫筆記","Yoga 手写笔记","YogaNotes"},
     {"喺 Create Pad 用 Real Pen 寫，眼望螢幕","在 Create Pad 用 Real Pen 寫，眼望螢幕","在 Create Pad 用 Real Pen 写，眼望屏幕","Write on the Create Pad, eyes on screen"},
     {"頁面清單","頁面清單","页面列表","Pages"},{"匯入試卷 PDF／圖片","匯入試卷 PDF／圖片","导入试卷 PDF／图片","Import exam PDF / image"},
     {"插入圖片落呢頁","插入圖片到這一頁","插入图片到这一页","Insert image on this page"},
     {"匯出…（原色）","匯出…（原色）","导出…（原色）","Export… (original colours)"},
     {"插入空白頁（呢頁後面）","插入空白頁（這一頁後面）","插入空白页（这一页后面）","Insert blank page after this"},
     {"上一頁","上一頁","上一页","Previous page"},{"下一頁","下一頁","下一页","Next page"},
     {"全屏寫字（收起工具列）","全屏寫字（收起工具列）","全屏写字（收起工具栏）","Full-screen writing"},
     {"揀底紙","選底紙","选底纸","Choose paper"},{"線距","線距","线距","Line spacing"},
     {"空白","空白","空白","Blank"},{"橫線","橫線","横线","Ruled"},{"格仔","格子","格子","Grid"},
     {"點陣","點陣","点阵","Dots"},{"學院線（左邊線）","學院線（左邊線）","学院线（左边线）","College (left margin)"},
     {"學院線（右邊線）","學院線（右邊線）","学院线（右边线）","College (right margin)"},
     {"五線譜","五線譜","五线谱","Staff (5 lines)"},{"六線譜（結他）","六線譜（吉他）","六线谱（吉他）","Tab (6 lines)"},
     {"康奈爾筆記","康奈爾筆記","康奈尔笔记","Cornell"},
     {"幼格仔","細格子","细格子","Small grid"},{"原稿紙","原稿紙","原稿纸","Manuscript"},
     {"日程時間軸","日程時間軸","日程时间轴","Day planner"},{"待辦清單","待辦清單","待办清单","Checklist"},
     {"兩欄筆記","兩欄筆記","两栏笔记","Two columns"},
     {"鋼筆","鋼筆","钢笔","Fountain pen"},{"原子筆","原子筆","圆珠笔","Ballpoint"},
     {"鉛筆","鉛筆","铅笔","Pencil"},{"螢光筆","螢光筆","荧光笔","Highlighter"},
     {"加文字","加文字","加文字","Add text"},{"輸入文字","輸入文字","输入文字","Type text"},
     {"放落頁面","放到頁面","放到页面","Place on page"},{"儲存","儲存","保存","Save"},
     {"知喇","知道了","知道了","Got it"},{"去設定","去設定","去设置","Open settings"},
     {"載入緊，等等先","載入中，稍等","加载中，稍等","Loading, please wait"},
     {"呢頁關鍵字（搜尋用）","這一頁關鍵字（搜尋用）","这一页关键词（搜索用）","Page keywords (for search)"},
     {"呢頁同步去 Notion","這一頁同步到 Notion","这一页同步到 Notion","Sync this page to Notion"},
     {"自訂底紙範本","自訂底紙範本","自定义底纸模板","Custom paper templates"},
     {"儲存做範本","儲存為範本","保存为模板","Save as template"},
     {"底紙線色","底紙線色","底纸线色","Paper line colour"},
    };
    static final java.util.Map<String,String[]> TRMAP=new HashMap<String,String[]>();
    static{ for(String[] r:TR) TRMAP.put(r[0],r); }
    String T(String t){
        if(t==null) return null;
        String l=lang(); if("hk".equals(l)) return t;
        String[] r=TRMAP.get(t); if(r==null) return t;
        return "tw".equals(l)?r[1]:("cn".equals(l)?r[2]:r[3]);
    }
    TextView tv(String t,float size,int color,boolean bold){
        TextView v=new TextView(this); v.setText(T(t)); v.setTextSize(size); v.setTextColor(color);
        if(bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        if(size>=17) v.setLetterSpacing(0.01f);
        v.setLineSpacing(0,1.12f);
        return v;
    }
    LinearLayout col(){ LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    LinearLayout row(){ LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    LinearLayout.LayoutParams lp(int w,int h){ return new LinearLayout.LayoutParams(w,h); }
    LinearLayout.LayoutParams lpw(float weight){ return new LinearLayout.LayoutParams(0,-2,weight); }

    /** Old logo redrawn as vector at device resolution (the PNG in
     *  drawable/ was mdpi colormap, density-upscaled = blurry). */
    class LogoView extends View{
        Paint lp=new Paint(Paint.ANTI_ALIAS_FLAG);
        LogoView(){ super(MainActivity.this); setLayerType(LAYER_TYPE_HARDWARE,null); }
        protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),u=Math.min(w,h)/100f;
            c.save(); c.translate((w-100*u)/2,(h-100*u)/2); c.scale(u,u);
            lp.setStyle(Paint.Style.FILL); lp.setColor(0xFFF7F3E8);
            c.drawRoundRect(new RectF(2,2,98,98),14,14,lp);
            lp.setStyle(Paint.Style.STROKE); lp.setStrokeCap(Paint.Cap.ROUND);
            lp.setColor(0xFFB9C9D6); lp.setStrokeWidth(3.2f);
            for(int i=0;i<4;i++){ float y=28+i*17; c.drawLine(12,y,88,y,lp); }
            lp.setColor(0xFF1A1A1A); lp.setStrokeWidth(8.5f); lp.setStrokeJoin(Paint.Join.ROUND);
            Path z=new Path(); z.moveTo(20,78); z.lineTo(42,34); z.lineTo(58,66); z.lineTo(76,30);
            c.drawPath(z,lp);
            lp.setStyle(Paint.Style.FILL); lp.setColor(0xFFE53935);
            c.drawCircle(80,24,9,lp);
            c.restore();
        }
    }
    /** Saber-style line icons, 24 grid, ~1.9 stroke, round caps.
     *  Every shape drawn by us from the generic tool concept (pen, eraser,
     *  lasso...); no Saber icon files or paths copied. */
    class IconView extends View{
        String icon; int color;
        Paint f=new Paint(Paint.ANTI_ALIAS_FLAG), p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Path q=new Path(); RectF arcR=new RectF();
        IconView(String i,int c){ super(MainActivity.this); icon=i; color=c; setLayerType(LAYER_TYPE_HARDWARE,null); }
        void line(Canvas c,float x1,float y1,float x2,float y2){
            q.reset(); q.moveTo(x1,y1); q.lineTo(x2,y2); c.drawPath(q,p); }
        void circ(Canvas c,float cx,float cy,float r){ arcR.set(cx-r,cy-r,cx+r,cy+r); c.drawArc(arcR,0,360,false,p); }
        void dot(Canvas c,float cx,float cy,float r){ c.drawCircle(cx,cy,r,f); }
        void rr(Canvas c,float l,float t,float r,float b,float rad){
            c.drawRoundRect(new RectF(l,t,r,b),rad,rad,p); }
        void path(Canvas c,float... pts){
            q.reset(); q.moveTo(pts[0],pts[1]);
            for(int i=2;i<pts.length;i+=2) q.lineTo(pts[i],pts[i+1]);
            c.drawPath(q,p); }
        protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),u=Math.min(w,h)/24f;
            f.setColor(color); f.setStyle(Paint.Style.FILL);
            p.setColor(color); p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.05f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            p.setPathEffect(null);
            c.save(); c.translate((w-24*u)/2,(h-24*u)/2); c.scale(u,u);
            String i=icon;
            if(i.equals("pen")){ // ballpoint: diagonal pen + line
                path(c,4.5f,19.5f,5.2f,15.8f,15.6f,5.4f,18.6f,8.4f,8.2f,18.8f,4.5f,19.5f);
                line(c,13.8f,7.2f,16.8f,10.2f);
            }else if(i.equals("fountain")){ // nib outline
                q.reset(); q.moveTo(12,3);
                q.cubicTo(15.2f,7.2f,17.6f,11,17.6f,14.4f);
                q.cubicTo(17.6f,17.8f,15.2f,20.2f,12,21);
                q.cubicTo(8.8f,20.2f,6.4f,17.8f,6.4f,14.4f);
                q.cubicTo(6.4f,11,8.8f,7.2f,12,3); c.drawPath(q,p);
                dot(c,12,13.6f,1.15f); line(c,12,14.8f,12,19.6f);
            }else if(i.equals("pencil")){
                path(c,5,19,5.8f,15.2f,15.4f,5.6f,18.4f,8.6f,8.8f,18.2f,5,19);
                line(c,13.6f,7.4f,16.6f,10.4f); line(c,5.8f,15.2f,8.8f,18.2f);
            }else if(i.equals("hl")){ // marker + underline
                path(c,13.8f,4.2f,19.8f,10.2f,12.6f,17.4f,6.6f,11.4f,13.8f,4.2f);
                path(c,6.6f,11.4f,4.8f,16.2f,7.4f,18.8f,12.6f,17.4f);
                line(c,3.5f,21.2f,20.5f,21.2f);
            }else if(i.equals("eraser")){
                path(c,15.8f,4.4f,19.6f,8.2f,11.8f,16f,6.2f,16f,4.6f,14.4f,15.8f,4.4f);
                line(c,9.4f,9.6f,14.4f,14.6f);
                line(c,3.5f,20.6f,20.5f,20.6f);
            }else if(i.equals("undo")){
                q.reset(); q.moveTo(8.5f,6.5f); q.lineTo(4.8f,10.2f); q.lineTo(8.5f,13.9f); c.drawPath(q,p);
                q.reset(); q.moveTo(5.2f,10.2f); q.lineTo(14.5f,10.2f);
                q.cubicTo(18.4f,10.2f,20.4f,12.6f,20.4f,15.4f);
                q.cubicTo(20.4f,18.2f,18.2f,20f,14.8f,20f); q.lineTo(10,20f); c.drawPath(q,p);
            }else if(i.equals("redo")){
                q.reset(); q.moveTo(15.5f,6.5f); q.lineTo(19.2f,10.2f); q.lineTo(15.5f,13.9f); c.drawPath(q,p);
                q.reset(); q.moveTo(18.8f,10.2f); q.lineTo(9.5f,10.2f);
                q.cubicTo(5.6f,10.2f,3.6f,12.6f,3.6f,15.4f);
                q.cubicTo(3.6f,18.2f,5.8f,20f,9.2f,20f); q.lineTo(14,20f); c.drawPath(q,p);
            }else if(i.equals("back")){
                line(c,20,12,5,12); path(c,10.5f,6,4.8f,12,10.5f,18);
            }else if(i.equals("gear")){
                circ(c,12,12,3.2f); circ(c,12,12,6.6f);
                for(int k=0;k<8;k++){ double a=k*Math.PI/4+Math.PI/8;
                    line(c,12+(float)Math.cos(a)*6.6f,12+(float)Math.sin(a)*6.6f,
                           12+(float)Math.cos(a)*9.4f,12+(float)Math.sin(a)*9.4f); }
            }else if(i.equals("search")){
                circ(c,10.8f,10.8f,6.3f); line(c,15.6f,15.6f,20.4f,20.4f);
            }else if(i.equals("more")){
                dot(c,12,5,1.7f); dot(c,12,12,1.7f); dot(c,12,19,1.7f);
            }else if(i.equals("plus")){
                line(c,12,5,12,19); line(c,5,12,19,12);
            }else if(i.equals("import")){
                line(c,12,4,12,14.5f); path(c,7.5f,10.5f,12,15,16.5f,10.5f);
                path(c,4.5f,16.5f,4.5f,19.5f,19.5f,19.5f,19.5f,16.5f);
            }else if(i.equals("upload")){
                line(c,12,15,12,5); path(c,7.5f,9,12,4.5f,16.5f,9);
                path(c,4.5f,16.5f,4.5f,19.5f,19.5f,19.5f,19.5f,16.5f);
            }else if(i.equals("moon")){
                q.reset(); q.moveTo(20,14.8f);
                q.cubicTo(18.2f,17.4f,15.4f,19,12.2f,19);
                q.cubicTo(8.2f,19,5,15.8f,5,11.8f);
                q.cubicTo(5,8.6f,6.6f,5.8f,9.2f,4);
                q.cubicTo(6,5.6f,3.8f,8.6f,3.8f,12.2f);
                q.cubicTo(3.8f,16.8f,7.4f,20.4f,12,20.4f);
                q.cubicTo(15.6f,20.4f,18.8f,18.2f,20,14.8f); c.drawPath(q,p);
            }else if(i.equals("sun")){
                circ(c,12,12,4.2f);
                for(int k=0;k<8;k++){ double a=k*Math.PI/4;
                    line(c,12+(float)Math.cos(a)*6.8f,12+(float)Math.sin(a)*6.8f,
                           12+(float)Math.cos(a)*9.4f,12+(float)Math.sin(a)*9.4f); }
            }else if(i.equals("check")){
                path(c,4.5f,12.5f,9.5f,17.5f,19.5f,6.5f);
            }else if(i.equals("chevL")){ path(c,14.5f,5.5f,8,12,14.5f,18.5f);
            }else if(i.equals("chevR")){ path(c,9.5f,5.5f,16,12,9.5f,18.5f);
            }else if(i.equals("chevD")){ path(c,5.5f,9.5f,12,16,18.5f,9.5f);
            }else if(i.equals("chevU")){ path(c,5.5f,14.5f,12,8,18.5f,14.5f);
            }else if(i.equals("book")){
                q.reset(); q.moveTo(12,6);
                q.cubicTo(10.2f,4.4f,7.4f,3.8f,4.5f,3.8f); q.lineTo(4.5f,19.4f);
                q.cubicTo(7.4f,19.4f,10.2f,20,12,21.4f);
                q.cubicTo(13.8f,20,16.6f,19.4f,19.5f,19.4f); q.lineTo(19.5f,3.8f);
                q.cubicTo(16.6f,3.8f,13.8f,4.4f,12,6); c.drawPath(q,p);
                line(c,12,6,12,21.4f);
            }else if(i.equals("folder")){
                q.reset(); q.moveTo(3.8f,18.6f); q.lineTo(3.8f,6.4f);
                q.cubicTo(3.8f,5.4f,4.6f,4.6f,5.6f,4.6f); q.lineTo(9.6f,4.6f);
                q.lineTo(11.8f,7.2f); q.lineTo(18.4f,7.2f);
                q.cubicTo(19.4f,7.2f,20.2f,8,20.2f,9); q.lineTo(20.2f,18.6f);
                q.cubicTo(20.2f,19.6f,19.4f,20.4f,18.4f,20.4f); q.lineTo(5.6f,20.4f);
                q.cubicTo(4.6f,20.4f,3.8f,19.6f,3.8f,18.6f); c.drawPath(q,p);
            }else if(i.equals("lasso")){
                p.setPathEffect(new DashPathEffect(new float[]{3.2f,2.6f},0));
                arcR.set(3.6f,3.6f,16.8f,16.8f); c.drawArc(arcR,0,360,false,p);
                p.setPathEffect(null);
                q.reset(); q.moveTo(14.8f,14.8f);
                q.cubicTo(17,17,18.6f,18.6f,20.4f,20.4f); c.drawPath(q,p);
                dot(c,20.2f,20.2f,1.5f);
            }else if(i.equals("shape")){
                circ(c,8.6f,8.6f,5.2f); rr(c,11.4f,11.4f,20.6f,20.6f,1.6f);
            }else if(i.equals("image")){
                rr(c,3.8f,4.6f,20.2f,19.4f,2.4f);
                dot(c,8.6f,9.4f,1.6f);
                path(c,4.6f,18.2f,10,12.6f,13.4f,16,15.8f,13.8f,19.4f,18.2f);
            }else if(i.equals("trash")){
                path(c,5.4f,6.4f,18.6f,6.4f); path(c,9.4f,6.4f,9.4f,4.4f,14.6f,4.4f,14.6f,6.4f);
                path(c,6.8f,6.4f,7.8f,19.6f,16.2f,19.6f,17.2f,6.4f);
                line(c,10.2f,10,10.6f,16.4f); line(c,13.8f,10,13.4f,16.4f);
            }else if(i.equals("copy")){
                rr(c,8.6f,8.6f,20.2f,20.2f,2.2f);
                q.reset(); q.moveTo(15.4f,8.6f); q.lineTo(15.4f,6);
                q.cubicTo(15.4f,4.8f,14.4f,3.8f,13.2f,3.8f); q.lineTo(6,3.8f);
                q.cubicTo(4.8f,3.8f,3.8f,4.8f,3.8f,6); q.lineTo(3.8f,15.4f); c.drawPath(q,p);
            }else if(i.equals("fit")){
                path(c,9,4.2f,4.2f,4.2f,4.2f,9); path(c,15,4.2f,19.8f,4.2f,19.8f,9);
                path(c,19.8f,15,19.8f,19.8f,15,19.8f); path(c,9,19.8f,4.2f,19.8f,4.2f,15);
            }else if(i.equals("page")){
                q.reset(); q.moveTo(13.8f,3.4f); q.lineTo(6.4f,3.4f);
                q.cubicTo(5.4f,3.4f,4.6f,4.2f,4.6f,5.2f); q.lineTo(4.6f,18.8f);
                q.cubicTo(4.6f,19.8f,5.4f,20.6f,6.4f,20.6f); q.lineTo(17.6f,20.6f);
                q.cubicTo(18.6f,20.6f,19.4f,19.8f,19.4f,18.8f); q.lineTo(19.4f,8.6f);
                q.lineTo(13.8f,3.4f); c.drawPath(q,p);
                path(c,13.8f,3.4f,13.8f,8.6f,19.4f,8.6f);
                line(c,7.8f,12.6f,16.2f,12.6f); line(c,7.8f,16f,14.4f,16f);
            }else if(i.equals("sync")){
                arcR.set(5,5,19,19);
                c.drawArc(arcR,-55,235,false,p); c.drawArc(arcR,125,235,false,p);
                path(c,19.6f,3.2f,19.2f,7.6f,14.8f,6.6f);
                path(c,4.4f,20.8f,4.8f,16.4f,9.2f,17.4f);
            }else if(i.equals("tag")){
                q.reset(); q.moveTo(4,12.6f); q.lineTo(12.6f,4);
                q.cubicTo(13,3.6f,13.5f,3.4f,14.1f,3.4f); q.lineTo(19.4f,3.4f);
                q.cubicTo(20.2f,3.4f,20.6f,3.8f,20.6f,4.6f); q.lineTo(20.6f,9.9f);
                q.cubicTo(20.6f,10.5f,20.4f,11,20,11.4f); q.lineTo(11.4f,20);
                q.cubicTo(10.6f,20.8f,9.4f,20.8f,8.6f,20); q.lineTo(4,15.4f);
                q.cubicTo(3.2f,14.6f,3.2f,13.4f,4,12.6f); c.drawPath(q,p);
                dot(c,16.4f,7.6f,1.5f);
            }else if(i.equals("print")){
                path(c,6.6f,9,6.6f,3.8f,17.4f,3.8f,17.4f,9);
                rr(c,3.8f,9,20.2f,16.6f,2);
                path(c,6.6f,13.6f,6.6f,20.4f,17.4f,20.4f,17.4f,13.6f);
                line(c,9.4f,16.6f,14.6f,16.6f);
            }else if(i.equals("grid")){
                rr(c,4,4,10.8f,10.8f,2); rr(c,13.2f,4,20,10.8f,2);
                rr(c,4,13.2f,10.8f,20,2); rr(c,13.2f,13.2f,20,20,2);
            }else if(i.equals("lock")||i.equals("unlock")){
                rr(c,5.2f,10.4f,18.8f,20.6f,2.4f);
                arcR.set(8,3.6f,16,12.4f);
                c.drawArc(arcR,180,i.equals("lock")?180:135,false,p);
                dot(c,12,15.4f,1.6f);
            }else if(i.equals("hand")){
                q.reset(); q.moveTo(8,11.4f); q.lineTo(8,5.6f);
                q.cubicTo(8,4.2f,10.2f,4.2f,10.2f,5.6f); q.lineTo(10.2f,10);
                q.moveTo(10.2f,9.6f); q.lineTo(10.2f,4.6f);
                q.cubicTo(10.2f,3.2f,12.4f,3.2f,12.4f,4.6f); q.lineTo(12.4f,10);
                q.moveTo(12.4f,9.8f); q.lineTo(12.4f,5.2f);
                q.cubicTo(12.4f,3.8f,14.6f,3.8f,14.6f,5.2f); q.lineTo(14.6f,10.4f);
                q.moveTo(14.6f,10.6f); q.lineTo(14.6f,7);
                q.cubicTo(14.6f,5.6f,16.8f,5.6f,16.8f,7); q.lineTo(16.8f,13.4f);
                q.cubicTo(16.8f,17.6f,14.4f,20.6f,11.4f,20.6f);
                q.cubicTo(8.6f,20.6f,6.8f,18.8f,5.6f,15.8f);
                q.lineTo(4.4f,12.8f);
                q.cubicTo(4,11.6f,5.2f,10.6f,6.2f,11.4f); q.lineTo(8,13);
                c.drawPath(q,p);
            }else if(i.equals("tape")){ // masking tape strip over a line
                p.setPathEffect(null);
                q.reset(); q.moveTo(3.6f,9.2f); q.lineTo(20.4f,7.4f);
                q.lineTo(20.4f,14.6f); q.lineTo(3.6f,16.4f); q.close();
                c.drawPath(q,p);
                line(c,6.4f,9f,6.4f,16.1f); line(c,17.6f,7.7f,17.6f,14.9f);
                line(c,5,20.4f,19,20.4f);
            }else if(i.equals("text")){
                path(c,5,6.4f,5,4.6f,19,4.6f,19,6.4f);
                line(c,12,4.6f,12,19.4f); line(c,8.8f,19.4f,15.2f,19.4f);
            }else if(i.equals("share")){
                circ(c,6,12,2.7f); circ(c,17.4f,5.6f,2.7f); circ(c,17.4f,18.4f,2.7f);
                line(c,8.4f,10.7f,15,6.9f); line(c,8.4f,13.3f,15,17.1f);
            }else if(i.equals("drop")){
                q.reset(); q.moveTo(12,3.4f);
                q.cubicTo(15.2f,8.2f,17.8f,11.4f,17.8f,14.8f);
                q.cubicTo(17.8f,18.2f,15.2f,20.6f,12,20.6f);
                q.cubicTo(8.8f,20.6f,6.2f,18.2f,6.2f,14.8f);
                q.cubicTo(6.2f,11.4f,8.8f,8.2f,12,3.4f); c.drawPath(q,p);
            }else if(i.equals("crop")){
                path(c,7,3.6f,7,17,20.4f,17); path(c,3.6f,7,17,7,17,20.4f);
            }else if(i.equals("info")){
                circ(c,12,12,8.6f); dot(c,12,8,1.4f); line(c,12,11.4f,12,16.6f);
            }else if(i.equals("palette")){
                circ(c,12,12,8.6f);
                dot(c,8.4f,10,1.4f); dot(c,12.4f,7.8f,1.4f); dot(c,15.8f,10.6f,1.4f);
                q.reset(); q.moveTo(12,20.6f);
                q.cubicTo(9.6f,18.6f,10.6f,15.8f,13.4f,15.6f); c.drawPath(q,p);
            }
            c.restore();
        }
    }
    /** 48dp icon button, tonal selected state (Material 3 segmented/icon button). */
    FrameLayout iconBtn(String icon,boolean selected,View.OnClickListener l){
        FrameLayout f=new FrameLayout(this);
        f.setBackground(selected?round(C("selectedCircle"),24):ripple(0x00000000,24));
        IconView iv=new IconView(icon,selected?C("onSelectedCircle"):C("onSurfaceVariant"));
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER);
        f.addView(iv,p); f.setOnClickListener(l); f.setClickable(true);
        return f;
    }
    /** Saber-style bottom tool: plain line icon, selected = pale filled circle. */
    FrameLayout saberBtn(String icon,boolean selected,View.OnClickListener l){
        FrameLayout f=new FrameLayout(this);
        if(selected) f.setBackground(round(C("selectedCircle"),26));
        else f.setBackground(ripple(0x00000000,26));
        IconView iv=new IconView(icon,selected?C("onSelectedCircle"):C("onSurfaceVariant"));
        f.addView(iv,new FrameLayout.LayoutParams(dp(25),dp(25),Gravity.CENTER));
        f.setOnClickListener(l); f.setClickable(true);
        return f;
    }
    void tintSeek(SeekBar sb){
        ColorStateList cs=ColorStateList.valueOf(C("primary"));
        sb.setProgressTintList(cs); sb.setThumbTintList(cs);
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(C("surfaceContainerHigh")));
    }
    TextView pillBtn(String t,int bg,int fg,View.OnClickListener l){
        TextView v=tv(t,15,fg,true); v.setGravity(Gravity.CENTER);
        v.setBackground(ripple(bg,24)); v.setPadding(dp(18),dp(11),dp(18),dp(11));
        v.setOnClickListener(l); v.setClickable(true); v.setMinHeight(dp(48));
        return v;
    }
    TextView chip(String t,boolean selected,View.OnClickListener l){
        TextView v=tv(t,14,selected?C("onSelectedCircle"):C("onSurfaceVariant"),selected);
        v.setGravity(Gravity.CENTER);
        GradientDrawable g=round(selected?C("selectedCircle"):C("surface"),20);
        if(!selected) g.setStroke(dp(1),C("outline"));
        v.setBackground(g); v.setPadding(dp(14),dp(8),dp(14),dp(8));
        v.setOnClickListener(l); v.setClickable(true); v.setMinHeight(dp(40));
        return v;
    }
    class ToggleView extends View{
        boolean on; ToggleView(boolean o){ super(MainActivity.this); on=o; }
        protected void onMeasure(int w,int h){ setMeasuredDimension(dp(52),dp(32)); }
        protected void onDraw(Canvas c){
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(on?C("primary"):C("surfaceContainerHigh"));
            c.drawRoundRect(new RectF(0,0,getWidth(),getHeight()),getHeight()/2,getHeight()/2,p);
            if(!on){ p.setStyle(Paint.Style.STROKE); p.setColor(C("outline")); p.setStrokeWidth(dp(1.5f));
                c.drawRoundRect(new RectF(dp(1),dp(1),getWidth()-dp(1),getHeight()-dp(1)),getHeight()/2,getHeight()/2,p); p.setStyle(Paint.Style.FILL); }
            p.setColor(on?C("onPrimary"):C("outline"));
            float r=on?dp(10):dp(8), cx=on?getWidth()-dp(16):dp(16);
            c.drawCircle(cx,getHeight()/2,r,p);
        }
    }

    static class Stroke{
        int tool; int color; float base; boolean legacy=false; // seed-only: old segment rendering for before/after
        int layer=LAYER_INK; boolean revealed=false; // v5.0 masking tape layer + tap state, persisted
        transient boolean noVelocity=false; // export-simplified: velocity thinning OFF (no stroke thinning)
        transient float radiusComp=0f; // export-simplified radius compensation (px)
        ArrayList<float[]> pts=new ArrayList<float[]>();
        float minX=1e9f,minY=1e9f,maxX=-1e9f,maxY=-1e9f; boolean bboxOk=false;
        transient android.graphics.Path cachedPath=null; transient int cachedPts=-1;
        transient ArrayList<Long> times=null; // live-stroke sample times (not saved)
        transient boolean noStream=false; // export-simplified: RDP already shaped it, no 2nd smoothing
        Stroke(int t,int c,float b){tool=t;color=c;base=b;}
        void touch(float x,float y){ if(x<minX)minX=x; if(y<minY)minY=y; if(x>maxX)maxX=x; if(y>maxY)maxY=y; bboxOk=true; }
        void ensureBBox(){ if(bboxOk) return; minX=minY=1e9f; maxX=maxY=-1e9f;
            for(float[] q:pts) touch(q[0],q[1]); bboxOk=true; }
        void dirtyBBox(){ bboxOk=false; cachedPath=null; cachedPts=-1; }
    }
    /** Copy stroke metadata (tool/colour/size/layer/tape state); points
     *  are added by the caller (shared or deep-copied as needed). */
    static Stroke copyStrokeMeta(Stroke st){
        Stroke n=new Stroke(st.tool,st.color,st.base);
        n.layer=st.layer; n.revealed=st.revealed; n.legacy=st.legacy;
        n.noStream=st.noStream; n.noVelocity=st.noVelocity;
        n.radiusComp=st.radiusComp; return n;
    }
    // Paper templates (Saber CanvasBackgroundPattern set, reimplemented)
    static final String[] PAPER_NAMES={"空白","橫線","格仔","點陣","學院線（左邊線）","學院線（右邊線）","五線譜","六線譜（結他）","康奈爾筆記","幼格仔","原稿紙","日程時間軸","待辦清單","兩欄筆記"};
    boolean powerSave(){ return prefs.getBoolean("powerSave",false); }
    int[] paperSpec(File book){ // {pattern,lineHeight,lineColour}; old "1"/"1:56" still read
        String t=readText(new File(book,"paper.txt"),"1").trim();
        try{ String[] a=t.split(":"); int pat=Integer.parseInt(a[0]);
            int lh=a.length>1?Integer.parseInt(a[1]):56;
            int col=a.length>2?(int)Long.parseLong(a[2],16):0;
            return new int[]{Math.max(0,Math.min(PAPER_NAMES.length-1,pat)),
                Math.max(28,Math.min(110,lh)),col};
        }catch(Exception e){ return new int[]{1,56,0}; }
    }
    void savePaperSpec(File book,int pat,int lh){ savePaperSpec(book,pat,lh,
        canvas==null?0:canvas.paperColor); }
    void savePaperSpec(File book,int pat,int lh,int col){
        writeText(new File(book,"paper.txt"),pat+":"+lh+":"+
            Integer.toHexString(col));
        prefs.edit().putInt("lastPaper",pat).putInt("lastLineH",lh)
            .putInt("lastPaperColor",col).apply();
    }
    // custom paper templates: prefs lines name|pat|lh|colourHex
    List<String[]> paperTemplates(){
        List<String[]> r=new ArrayList<String[]>();
        for(String ln:prefs.getString("paperTemplates","").split("\n")){
            String[] a=ln.split("\\|"); if(a.length==4) r.add(a); }
        return r;
    }
    void savePaperTemplate(String name,int pat,int lh,int col){
        StringBuilder sb=new StringBuilder();
        for(String[] a:paperTemplates()) if(!a[0].equals(name))
            sb.append(a[0]).append("|").append(a[1]).append("|")
              .append(a[2]).append("|").append(a[3]).append("\n");
        sb.append(name.replace("|"," ")).append("|").append(pat).append("|")
          .append(lh).append("|").append(Integer.toHexString(col)).append("\n");
        prefs.edit().putString("paperTemplates",sb.toString()).apply();
    }


    // ---------- Crash log (no token / note content) ----------
    void installCrashHandler(){
        final Thread.UncaughtExceptionHandler prev=
            Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(
            new Thread.UncaughtExceptionHandler(){
                public void uncaughtException(Thread t,Throwable e){
                    try{ writeCrashLog(t,e); }catch(Throwable ignored){}
                    if(prev!=null) prev.uncaughtException(t,e);
                }});
    }
    void writeCrashLog(Thread t,Throwable e) throws Exception{
        StringWriter sw=new StringWriter();
        sw.write("YogaNotes "+VERSION_NAME+" ("+VERSION_CODE+")\n");
        sw.write(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date())+"\n");
        sw.write("Thread: "+(t==null?"?":t.getName())+"\n");
        e.printStackTrace(new PrintWriter(sw));
        String text=sw.toString();
        String tok=prefs==null?"":cleanNotionToken(prefs.getString("notionToken",""));
        if(tok.length()>3) text=text.replace(tok,"[token removed]");
        text=text.replaceAll("ntn_[A-Za-z0-9_-]+","[token removed]")
                 .replaceAll("secret_[A-Za-z0-9_-]+","[token removed]");
        File written=null;
        try{
            File dir=new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS),"YogaNotes");
            dir.mkdirs();
            File f=new File(dir,"crash.log");
            FileWriter fw=new FileWriter(f,true); fw.write(text+"\n---\n"); fw.close();
            written=f;
        }catch(Throwable ignored){}
        if(written==null){
            File f=new File(getFilesDir(),"crash.log");
            FileWriter fw=new FileWriter(f,true); fw.write(text+"\n---\n"); fw.close();
            written=f;
        }
        if(prefs!=null) prefs.edit().putString("crashPending",written.getAbsolutePath())
            .putString("crashPendingText",text.length()>3000?text.substring(0,3000):text).apply();
    }
    void maybeShowCrashLog(){
        String path=prefs.getString("crashPending","");
        if(path.length()==0) return;
        final String text=prefs.getString("crashPendingText","");
        prefs.edit().remove("crashPending").remove("crashPendingText").apply();
        confirmDialog("上次閃退紀錄",
            "已寫入 "+path+"（唔含 token）。影俾小喜睇就可以查。\n\n"
            +(text.length()>1200?text.substring(0,1200)+"…":text),
            "知喇",new Runnable(){public void run(){}});
    }
    protected void onCreate(Bundle s){
        super.onCreate(s);
        long createT0=System.currentTimeMillis();
        prefs=getSharedPreferences("set",MODE_PRIVATE);
        loadInstalledVersion();
        installCrashHandler();
        installMainTiming();
        root=new File(getFilesDir(),"notebooks"); root.mkdirs();
        autoBackupOnUpgrade();
        cleanupLeftoverUpdate(); // 更新完之後清走安裝檔
        if(getIntent()!=null&&getIntent().getBooleanExtra("seed",false)){
            prefs.edit().putBoolean("dark","bookdark".equals(getIntent().getStringExtra("screen"))||"examdark".equals(getIntent().getStringExtra("screen"))).putInt("pdfDarkMode",getIntent().getIntExtra("darkMode",0)).apply();
            syncLoad=true;
            if(getIntent().getStringExtra("lang")!=null) prefs.edit().putString("lang",getIntent().getStringExtra("lang")).apply();
            seedDemo();
        }
        boolean restored=false;
        if(s!=null&&s.getString("edBook")!=null&&
           (getIntent()==null||!getIntent().getBooleanExtra("seed",false))){
            EditorState e=new EditorState(); e.book=s.getString("edBook"); e.page=s.getInt("edPage",0);
            e.scale=s.getFloat("edScale",1); e.offX=s.getFloat("edOffX",0); e.offY=s.getFloat("edOffY",0);
            e.fitScale=s.getFloat("edFit",1); e.viewW=s.getInt("edVW",0); e.viewH=s.getInt("edVH",0);
            e.centerPageX=s.getFloat("edCX",0); e.centerPageY=s.getFloat("edCY",0);
            e.toolMode=s.getInt("edToolMode",0); e.penType=s.getInt("edPen",PEN_BALL);
            e.color=s.getInt("edColor",0xFF111111); e.baseSize=s.getFloat("edSize",4);
            e.locked=s.getBoolean("edLocked",false); e.pan=s.getBoolean("edPan",false);
            e.hidden=s.getBoolean("edHidden",false);
            File bf=new File(e.book);
            if(bf.isDirectory()){ pendingEditor=e; openBookAt(bf,e.page); restored=true; }
        }
        if(!restored) showHome();
        if(getIntent()!=null&&getIntent().getBooleanExtra("seed",false)){
            String scr=getIntent().getStringExtra("screen");
            if("settings".equals(scr)){ prefs.edit().putBoolean("powerSave",true).apply(); showSettings(false); }
            else if("notion".equals(scr)){
                prefs.edit().putString("notionToken","ntn_FAKE_TEST_TOKEN")
                    .putString("notionDbTitle","Notes").apply();
                showSettings(false);
            }
            else if("homedark".equals(scr)){
                prefs.edit().putBoolean("dark",true).apply(); showHome(); }
            else if("bookmenu".equals(scr)){
                List<File> bs=listBooks(); if(!bs.isEmpty()) bookMenu(bs.get(0)); }
            else if("pagesgrid".equals(scr)){
                List<File> bs=listBooks();
                if(!bs.isEmpty()){ openBook(bs.get(0)); canvas.awaitLoad(); pagesDialog(); } }
            else if("editormenu".equals(scr)){
                List<File> bs=listBooks();
                if(!bs.isEmpty()){ openBook(bs.get(0)); canvas.awaitLoad(); editorMenu(); } }
            else if("tagpicker".equals(scr)){
                List<File> bs=listBooks();
                if(!bs.isEmpty()){ setBookSubjectTag(bs.get(0),"Math");
                    showHome(); subjectTagPicker(bs.get(0)); }
            }
            else if("select".equals(scr)){
                selectMode=true; selectedBooks.clear();
                List<File> bs=listBooks();
                for(int i=0;i<Math.min(2,bs.size());i++) selectedBooks.add(bs.get(i).getName());
                showHome();
            }
            else if("notionsubjects".equals(scr)||"notionnotes".equals(scr)){
                prefs.edit().putString("notionDbTitle","Notes").apply();
                List<NRow> fake=new ArrayList<NRow>();
                String[][] fd={{"ICT","F.5 EXAM.1","ict 新書D冊及python,excel,sql全面重溫.pdf"},
                    {"ICT","F.4 EXAM.3","Ict B,C1筆記-compressed.pdf"},
                    {"Chinese","F.5 EXAM.1","F.5 1st exam_compressed.pdf"},
                    {"Geography","F.5 EXAM.1","(GEO)F.5 1st Exam-compressed.pdf"},
                    {"Math","F.4 EXAM.3","數學 7-8課 第三考試-compressed.pdf"},
                    {"English","F.4 EXAM.3","F.4 3rd Exam-compressed.pdf"}};
                for(String[] x:fd){ NRow r=new NRow(); r.subject=x[0]; r.title=x[1];
                    r.files.add(new String[]{x[2],""}); fake.add(r); }
                if("notionsubjects".equals(scr)) notionSubjectsDialog(fake);
                else { List<NRow> ict=new ArrayList<NRow>();
                    for(NRow r:fake) if(r.subject.equals("ICT")) ict.add(r);
                    notionNotesDialog("ICT",ict,fake); }
            }
            else if(scr!=null&&(scr.equals("paper")||scr.equals("dense")||scr.equals("hl")||scr.equals("denseperf")||scr.equals("corner")||scr.equals("hlhand")||scr.equals("examdark"))){
                File demo=seedSpecial(scr); openBook(demo); canvas.awaitLoad();
                if("corner".equals(scr)&&canvas.strokes.size()>0){
                    canvas.strokes.get(0).legacy=true; canvas.fullRedraw(); }
                if("paper".equals(scr)) paperDialog();
            }
            else if(scr!=null&&scr.startsWith("book")){
                List<File> bs=listBooks();
                if(!bs.isEmpty()){ openBook(bs.get(0)); canvas.awaitLoad();
                    if("bookdark".equals(scr)){ prefs.edit().putBoolean("dark",true).apply(); openBookAt(curBook,0); }
                    if("booksheet".equals(scr)) toggleSheet();
                    if("booklasso".equals(scr)){
                        canvas.toolMode=2; buildToolRow();
                        for(int i=0;i<Math.min(3,canvas.strokes.size());i++) canvas.selected.add(canvas.strokes.get(i));
                        canvas.computeBounds(); updateSelBar(); canvas.invalidate();
                    }
                }
            }
        }
        // auto update check off UI already; delay it so it does not
        // compete with first frame / home scan on a slow CPU
        ui.postDelayed(new Runnable(){public void run(){ checkUpdate(false); }},3000);
        handleViewIntent(getIntent());
        if(getIntent()==null||!getIntent().getBooleanExtra("seed",false))
            ui.postDelayed(new Runnable(){public void run(){ maybeShowCrashLog(); }},600);
        logMainOp("onCreate",createT0);
    }
    protected void onNewIntent(Intent i){ super.onNewIntent(i); setIntent(i); handleViewIntent(i); }
    /** Open-with entry: other apps (or adb) can VIEW/SEND a PDF or image
     *  to YogaNotes and it imports straight into a new notebook. */
    void handleViewIntent(Intent i){
        if(i==null) return;
        Uri u=null;
        if(Intent.ACTION_VIEW.equals(i.getAction())) u=i.getData();
        else if(Intent.ACTION_SEND.equals(i.getAction())){
            Object o=i.getParcelableExtra(Intent.EXTRA_STREAM);
            if(o instanceof Uri) u=(Uri)o;
        }
        if(u!=null) startImport(u,false);
    }
    protected void onPause(){ super.onPause(); saveViewport(); if(canvas!=null) canvas.flushSave(); }
    protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        EditorState e=captureEditor(); if(e==null) e=pendingEditor;
        if(e==null) return;
        out.putString("edBook",e.book); out.putInt("edPage",e.page);
        out.putFloat("edScale",e.scale); out.putFloat("edOffX",e.offX); out.putFloat("edOffY",e.offY);
        out.putFloat("edFit",e.fitScale); out.putInt("edVW",e.viewW); out.putInt("edVH",e.viewH);
        out.putFloat("edCX",e.centerPageX); out.putFloat("edCY",e.centerPageY);
        out.putInt("edToolMode",e.toolMode); out.putInt("edPen",e.penType);
        out.putInt("edColor",e.color); out.putFloat("edSize",e.baseSize);
        out.putBoolean("edLocked",e.locked); out.putBoolean("edPan",e.pan);
        out.putBoolean("edHidden",e.hidden);
    }
    public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=TRIM_MEMORY_UI_HIDDEN){
            THUMB_CACHE.evictAll();
            if(canvas!=null&&canvas.hlOverlay!=null){
                canvas.hlOverlay.recycle(); canvas.hlOverlay=null; canvas.hlOverlayCanvas=null; }
        }
    }
    public void onLowMemory(){ super.onLowMemory(); THUMB_CACHE.evictAll(); }

    List<File> listBooks(){ // background-thread helper (disk scan)
        File[] f=root.listFiles(); List<File> r=new ArrayList<File>();
        if(f!=null) for(File x:f) if(x.isDirectory()) r.add(x);
        final java.util.Map<String,Long> mod=new HashMap<String,Long>();
        for(File x:r) mod.put(x.getAbsolutePath(),bookModified(x));
        Collections.sort(r,new Comparator<File>(){public int compare(File a,File b){
            return Long.compare(mod.get(b.getAbsolutePath()),mod.get(a.getAbsolutePath()));}});
        return r;
    }
    long bookModified(File b){
        long m=b.lastModified(); File[] f=b.listFiles();
        if(f!=null) for(File x:f) if(x.getName().endsWith(".dat")) m=Math.max(m,x.lastModified());
        return m;
    }
    String bookName(File b){
        try{ BufferedReader br=new BufferedReader(new InputStreamReader(new FileInputStream(new File(b,"name.txt")),"UTF-8")); String n=br.readLine(); br.close(); if(n!=null&&n.length()>0) return n; }catch(Exception e){}
        return b.getName();
    }
    String bookFolder(File b){ return readText(new File(b,"folder.txt"),"").trim(); }
    List<String> listFolders(){
        LinkedHashSet<String> set=new LinkedHashSet<String>();
        try{ BufferedReader br=new BufferedReader(new InputStreamReader(new FileInputStream(new File(root,"folders.txt")),"UTF-8"));
            String l; while((l=br.readLine())!=null){ l=l.trim(); if(l.length()>0) set.add(l); } br.close(); }catch(Exception e){}
        for(File b:listBooks()){ String f=bookFolder(b); if(f.length()>0) set.add(f); }
        return new ArrayList<String>(set);
    }
    void saveFolders(List<String> fs){
        StringBuilder sb=new StringBuilder(); for(String f:fs) sb.append(f).append("\n");
        writeText(new File(root,"folders.txt"),sb.toString());
    }
    void folderDialog(final String old){
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(26),dp(24),dp(26),dp(18));
        panel.addView(tv(old==null?"新資料夾":"改資料夾名",19,C("onSurface"),true));
        final EditText et=new EditText(this); et.setText(old==null?"":old); et.setHint("資料夾名，例如：數學");
        et.setTextSize(16); et.setTextColor(C("onSurface")); et.setHintTextColor(C("onSurfaceVariant"));
        et.setBackground(round(C("surfaceContainerHigh"),12)); et.setPadding(dp(16),dp(12),dp(16),dp(12));
        LinearLayout.LayoutParams ep=lp(-1,-2); ep.setMargins(0,dp(16),0,dp(18)); panel.addView(et,ep);
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT);
        btns.addView(pillBtn("取消",0x00000000,C("primary"),new View.OnClickListener(){public void onClick(View v){ dlg.dismiss(); }}));
        btns.addView(pillBtn("儲存",C("primary"),C("onPrimary"),new View.OnClickListener(){public void onClick(View v){
            final String n=et.getText().toString().trim(); if(n.length()==0){ toast("要入名"); return; }
            dlg.dismiss();
            IO_EXEC.execute(new Runnable(){public void run(){
                List<String> fs=listFolders();
                if(old!=null&&!old.equals(n)){
                    fs.remove(old);
                    for(File b:listBooks()) if(bookFolder(b).equals(old)) writeText(new File(b,"folder.txt"),n);
                }
                if(!fs.contains(n)) fs.add(n);
                saveFolders(fs);
                ui.post(new Runnable(){public void run(){ homeFolder=n; showHome(); }});
            }});
        }}));
        panel.addView(btns); dlg.setContentView(panel);
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.width=dp(480); win.setAttributes(a); }
        dlg.show();
    }
    void seedDemo(){
        if(!listBooks().isEmpty()) return;
        saveFolders(Arrays.asList("數學","操卷"));
        String[][] demo={{"數學筆記","數學"},{"英文操卷","操卷"},{"課堂速記",""}};
        for(String[] d:demo){
            File b=createBook(d[0],"legacy"); writeText(new File(b,"folder.txt"),d[1]);
            List<Stroke> sts=new ArrayList<Stroke>();
            int[] cols={0xFF1450C8,0xFF111111,0xFFD9261C};
            for(int line=0;line<6;line++){
                Stroke st=new Stroke(line==2?PEN_HL:PEN_BALL,cols[line%3],line==2?5:4);
                for(int x=0;x<=40;x++){
                    float px=140+x*30, py=170+line*105+(float)Math.sin(x*0.9+line)*16;
                    st.pts.add(new float[]{px,py,0.55f+0.35f*(float)Math.sin(x*0.5)});
                }
                sts.add(st);
            }
            Stroke circ=new Stroke(PEN_BALL,0xFF1A8A3C,4);
            for(int i=0;i<=36;i++){ double a=i*Math.PI/18;
                circ.pts.add(new float[]{1250+(float)Math.cos(a)*150,620+(float)Math.sin(a)*110,0.7f}); }
            sts.add(circ);
            try{ DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(new File(b,"p0001.dat"))));
                out.writeInt(sts.size());
                for(Stroke st:sts){ out.writeByte(st.tool); out.writeInt(st.color); out.writeFloat(st.base); out.writeInt(st.pts.size());
                    for(float[] q:st.pts){ out.writeFloat(q[0]); out.writeFloat(q[1]); out.writeFloat(q[2]); } }
                out.close(); }catch(Exception e){}
        }
    }
    File seedSpecial(String kind){
        for(File b:listBooks()) if(bookName(b).equals("示範-"+kind)){
            if(!kind.equals("corner")&&!kind.equals("hlhand")&&!kind.equals("examdark")) return b;
            File[] fs=b.listFiles(); if(fs!=null) for(File f:fs) f.delete(); b.delete(); break;
        }
        File b=createBook("示範-"+kind,"legacy");
        List<Stroke> sts=new ArrayList<Stroke>();
        Random rnd=new Random(42);
        if(kind.equals("corner")||kind.equals("hlhand")){
            writeText(new File(b,"paper.txt"),"0:56");
            if(kind.equals("corner")){
                // identical sharp zigzag points twice: legacy segments vs outline
                for(int row=0;row<2;row++){
                    Stroke st=new Stroke(PEN_BALL,0xFF111111,9);
                    float y0=row==0?250:520;
                    float[][] wp={{150,0},{420,-140},{560,120},{760,-150},{900,110},{1120,-130},{1300,60},{1450,-40}};
                    for(int s2=0;s2<wp.length-1;s2++)
                        for(int i=0;i<14;i++){ float t=i/14f;
                            st.pts.add(new float[]{wp[s2][0]+(wp[s2+1][0]-wp[s2][0])*t,
                                y0+wp[s2][1]+(wp[s2+1][1]-wp[s2][1])*t,0.75f}); }
                    st.pts.add(new float[]{1450,y0-40,0.75f});
                    sts.add(st);
                }
                // fountain taper + pressure ramp samples
                Stroke fo=new Stroke(PEN_FOUNTAIN,0xFF1450C8,7);
                for(int i=0;i<=60;i++){ float t=i/60f;
                    fo.pts.add(new float[]{150+t*1250,760+(float)Math.sin(t*Math.PI*3)*55,0.25f+0.85f*t}); }
                sts.add(fo);
                Stroke ba=new Stroke(PEN_BALL,0xFFD9261C,6);
                for(int i=0;i<=60;i++){ float t=i/60f;
                    ba.pts.add(new float[]{150+t*1250,900+(float)Math.sin(t*Math.PI*3)*40,1.05f-0.8f*t}); }
                sts.add(ba);
            }else{
                // handwriting lines, highlighter over them (double overlap)
                for(int line=0;line<5;line++){
                    float y0=220+line*150; float x=110;
                    while(x<1350){
                        float wlen=70+rnd.nextFloat()*80;
                        Stroke st=new Stroke(PEN_BALL,0xFF111111,4.2f);
                        for(int i=0;i<50;i++){ float t=i/49f;
                            st.pts.add(new float[]{x+t*wlen,
                                y0+(float)Math.sin(t*Math.PI*5+line)*16+(float)Math.sin(t*9)*4,
                                0.45f+0.45f*(float)Math.abs(Math.sin(t*8))}); }
                        sts.add(st); x+=wlen+24;
                    }
                    if(line==1||line==3) for(int pass=0;pass<2;pass++){
                        Stroke hl=new Stroke(PEN_HL,line==1?0xFFFFE14D:0xFF7ED957,8);
                        float y=y0-8+pass*16;
                        for(int i=0;i<=40;i++) hl.pts.add(new float[]{130+i*32,y+(float)Math.sin(i*0.6)*3,0.8f});
                        sts.add(hl);
                    }
                }
            }
        }else if(kind.equals("hl")){
            writeText(new File(b,"paper.txt"),"1:56");
            // printed-text page image
            Bitmap bm=Bitmap.createBitmap(1400,850,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(bm); c.drawColor(0xFFFFFFFF);
            Paint tp=new Paint(Paint.ANTI_ALIAS_FLAG); tp.setColor(0xFF222222); tp.setTextSize(44);
            String[] lines={"Photosynthesis is the process by which","green plants make food using sunlight,","water and carbon dioxide. Oxygen is","released as a by-product. Remember:","6CO2 + 6H2O -> C6H12O6 + 6O2","Light energy is stored as chemical energy."};
            for(int i=0;i<lines.length;i++) c.drawText(lines[i],70,130+i*105,tp);
            try{ FileOutputStream fos=new FileOutputStream(new File(b,"p0001_imgseed.jpg"));
                bm.compress(Bitmap.CompressFormat.JPEG,90,fos); fos.close(); }catch(Exception e){}
            bm.recycle();
            writeText(new File(b,"p0001.images"),"p0001_imgseed.jpg,100,75,1400,850\n");
            int[][] hlDef={{0xFFFFE14D,1},{0xFF7ED957,3},{0xFFFF8FAB,4}};
            for(int[] hd:hlDef){
                for(int pass=0;pass<2;pass++){ // deliberate double overlap
                    Stroke st=new Stroke(PEN_HL,hd[0],7);
                    float y=75+130+hd[1]*105-52+pass*26;
                    for(int x=0;x<=30;x++) st.pts.add(new float[]{150+x*38,y+(float)Math.sin(x*0.7)*3,0.8f});
                    sts.add(st);
                }
            }
            Stroke note=new Stroke(PEN_BALL,0xFFD9261C,4);
            for(int x=0;x<=24;x++) note.pts.add(new float[]{180+x*34,880+(float)Math.sin(x*1.1)*14,0.7f});
            sts.add(note);
        }else if(kind.equals("examdark")){
            writeText(new File(b,"paper.txt"),"0:56");
            int W=1240,H=1754;
            Bitmap bm=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(bm); c.drawColor(0xFFFFFFFF);
            Paint tp=new Paint(Paint.ANTI_ALIAS_FLAG); tp.setColor(0xFF1A1A1A);
            tp.setTextSize(52); tp.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText("Biology Exam  Paper 1",80,120,tp);
            tp.setTypeface(Typeface.DEFAULT); tp.setTextSize(40);
            String[] lines={"Q1. The diagram shows a leaf cell.","(a) Name structures A, B and C.  (3 marks)",
                "(b) Explain how structure B helps","     the plant make food.  (4 marks)",
                "Q2. A student heated pond water.","Describe what happens to the","oxygen level and why.  (5 marks)"};
            for(int i=0;i<lines.length;i++) c.drawText(lines[i],80,220+i*72,tp);
            // coloured diagram: cell with chloroplasts (green), nucleus (purple), vacuole (blue)
            Paint dp2=new Paint(Paint.ANTI_ALIAS_FLAG);
            dp2.setColor(0xFFBFE3B4); c.drawRoundRect(new RectF(120,820,1120,1420),60,60,dp2);
            dp2.setColor(0xFF2E8B3A); dp2.setStyle(Paint.Style.STROKE); dp2.setStrokeWidth(10);
            c.drawRoundRect(new RectF(120,820,1120,1420),60,60,dp2); dp2.setStyle(Paint.Style.FILL);
            dp2.setColor(0xFF7ED957);
            for(int i=0;i<14;i++){ float ex=200+(i%5)*190, ey=920+(i/5)*170;
                c.save(); c.translate(ex,ey); c.rotate(i*27);
                c.drawOval(new RectF(-62,-26,62,26),dp2); c.restore(); }
            dp2.setColor(0xFF7B2CBF); c.drawCircle(880,1250,105,dp2);
            dp2.setColor(0xFF4DC3FF); c.drawOval(new RectF(300,1180,640,1360),dp2);
            dp2.setColor(0xFFD9261C); tp.setTextSize(44);
            c.drawText("A",905,1160,tp); c.drawText("B",230,905,tp); c.drawText("C",450,1290,tp);
            // photo-ish gradient strip (sunset)
            for(int x=0;x<1040;x++){ float t=x/1040f;
                int rr=(int)(255-(255-40)*t), gg=(int)(170-(170-60)*t), bb=(int)(60+(200-60)*t*t);
                dp2.setColor(0xFF000000|(rr<<16)|(gg<<8)|bb);
                c.drawRect(100+x,1480,101+x,1660,dp2); }
            dp2.setColor(0xFFF07D00); c.drawCircle(340,1560,58,dp2);
            // saturated labels with white text (smart-dark contrast check)
            int[] labCols={0xFFD9261C,0xFF1450C8,0xFF1A8A3C,0xFF7B2CBF};
            String[] labTxt={"IMPORTANT","Section B","Answer","Note"};
            tp.setColor(0xFFFFFFFF); tp.setTextSize(38); tp.setTypeface(Typeface.DEFAULT_BOLD);
            for(int i=0;i<4;i++){ dp2.setColor(labCols[i]);
                c.drawRoundRect(new RectF(80+i*290,1680,350+i*290,1738),16,16,dp2);
                c.drawText(labTxt[i],100+i*290,1722,tp); }
            tp.setTypeface(Typeface.DEFAULT);
            try{ FileOutputStream fos=new FileOutputStream(new File(b,"p0001.jpg"));
                bm.compress(Bitmap.CompressFormat.JPEG,90,fos); fos.close(); }catch(Exception e){}
            bm.recycle();
            writeText(new File(b,"p0001.meta"),W+"x"+H);
            // handwritten answers + highlighter
            for(int line=0;line<3;line++){
                Stroke st=new Stroke(PEN_BALL,0xFF1450C8,4.2f);
                for(int i=0;i<=70;i++){ float t=i/70f;
                    st.pts.add(new float[]{120+t*900,640+line*62+(float)Math.sin(t*Math.PI*9+line)*13,0.6f}); }
                sts.add(st);
            }
            Stroke hl=new Stroke(PEN_HL,0xFFFFE14D,8);
            for(int i=0;i<=40;i++) hl.pts.add(new float[]{90+i*24,205+(float)Math.sin(i*0.6)*3,0.8f});
            sts.add(hl);
        }else{ // dense / paper / denseperf: page filled with handwriting-like strokes
            writeText(new File(b,"paper.txt"),kind.equals("paper")?"8:56":"1:56");
            int target=kind.equals("denseperf")?2000:(kind.equals("paper")?160:240);
            int[] cols={0xFF1450C8,0xFF111111,0xFF111111,0xFFD9261C};
            int made=0;
            for(int line=0;line<15&&made<target;line++){
                float y0=110+line*60;
                float x=90;
                while(x<1420&&made<target){
                    float wlen=55+rnd.nextFloat()*75;
                    Stroke st=new Stroke(PEN_BALL,cols[rnd.nextInt(cols.length)],3.6f);
                    int n=kind.equals("denseperf")?100:70;
                    for(int i=0;i<n;i++){
                        float t=(float)i/(n-1);
                        float px=x+t*wlen;
                        float py=y0+ (float)Math.sin(t*Math.PI*5+line*1.7)*13
                                 + (float)Math.sin(t*9+line*3)*4;
                        st.pts.add(new float[]{px,py,0.45f+0.4f*(float)Math.abs(Math.sin(t*9))});
                    }
                    sts.add(st); made++; x+=wlen+16+rnd.nextFloat()*22;
                }
            }
            // pad to exact target with small strokes in margins if needed
            while(made<target){
                Stroke st=new Stroke(PEN_BALL,0xFF111111,3.4f);
                float x=90+rnd.nextFloat()*1380, y=70+rnd.nextFloat()*880;
                for(int i=0;i<100;i++) st.pts.add(new float[]{x+i*0.7f,y+(float)Math.sin(i*0.5)*9,0.6f});
                sts.add(st); made++;
            }
        }
        try{ DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(new File(b,"p0001.dat"))));
            out.writeInt(sts.size());
            for(Stroke st:sts){ out.writeByte(st.tool); out.writeInt(st.color); out.writeFloat(st.base); out.writeInt(st.pts.size());
                for(float[] q:st.pts){ out.writeFloat(q[0]); out.writeFloat(q[1]); out.writeFloat(q[2]); } }
            out.close(); }catch(Exception e){}
        return b;
    }
    File createBook(String name){
        return createBook(name,prefs.getString("defaultPageSize","A4"));
    }
    File createBook(String name,String sizeKey){
        File b; int suffix=0; do{ b=new File(root,"b"+System.currentTimeMillis()+"_"+(suffix++)); }while(b.exists()); b.mkdirs();
        writeText(new File(b,"name.txt"),name);
        writeText(new File(b,"paper.txt"),prefs.getInt("lastPaper",1)+":"+prefs.getInt("lastLineH",56));
        int[] px=pageSizePx(sizeKey);
        if(px!=null){ writeText(new File(b,"pagesize.txt"),sizeKey);
            writeText(new File(b,"p0001.meta"),px[0]+"x"+px[1]); }
        try{ new File(b,"p0001.dat").createNewFile(); }catch(Exception e){}
        return b;
    }
    static void writeText(File f,String t){ try{ OutputStreamWriter w=new OutputStreamWriter(new FileOutputStream(f),"UTF-8"); w.write(t); w.close(); }catch(Exception e){} }
    static String readText(File f,String d){ try{ BufferedReader br=new BufferedReader(new InputStreamReader(new FileInputStream(f),"UTF-8")); String n=br.readLine(); br.close(); return n==null?d:n; }catch(Exception e){ return d; } }
    List<File> listPages(File b){
        File[] f=b.listFiles(); List<File> r=new ArrayList<File>();
        if(f!=null) for(File x:f) if(x.getName().endsWith(".dat")) r.add(x);
        Collections.sort(r,new Comparator<File>(){public int compare(File a,File c){return a.getName().compareTo(c.getName());}});
        if(r.isEmpty()){ File p=new File(b,"p0001.dat"); try{p.createNewFile();}catch(Exception e){} r.add(p); }
        return r;
    }
    void toast(String t){ Toast.makeText(this,T(t),Toast.LENGTH_LONG).show(); }
    void deleteRec(File f){ if(f.isDirectory()){ File[] c=f.listFiles(); if(c!=null) for(File x:c) deleteRec(x);} f.delete(); }

    // ---------- Home (Saber-like recent grid, Material 3) ----------
    LinearLayout gridBox;
    final Runnable searchDebounce=new Runnable(){public void run(){ rescanHome(); }};
    /** Everything a home card needs, gathered on IO_EXEC. Building a
     *  card used to re-read name/folder/subject/notion/page-count/size/
     *  mtime/thumb-mtime from disk per card on the UI thread -- with
     *  many exam notebooks that alone can ANR the Atom CPU. */
    static class BookInfo{
        File book; String name="",folder="",subject="",tag="";
        boolean notionLinked=false;
        String index=""; int matchPage=-1; String matchText="";
        int pageCount=0,thumbW=PW,thumbH=PH;
        long size=0,modified=0,srcMtime=0;
    }
    final java.util.Map<String,BookInfo> bookInfoCache=
        java.util.Collections.synchronizedMap(new HashMap<String,BookInfo>());
    List<BookInfo> homeVisible=new ArrayList<BookInfo>();
    List<String> homeFoldersCache=new ArrayList<String>();
    int homeGen=0;
    BookInfo scanBook(File b){ // IO thread only
        BookInfo in=new BookInfo(); in.book=b;
        in.name=bookName(b); in.folder=bookFolder(b); in.tag=bookSubjectTag(b);
        String[] link=notionLink(b); in.notionLinked=link[0].length()>0;
        if(in.tag.length()>0) in.subject=in.tag;
        else if(link[0].length()>0&&link[1].length()>0) in.subject=link[1];
        else if(in.folder.length()>0) in.subject=in.folder;
        else { String pa=parseSubjectFromName(in.name); in.subject=pa==null?"":pa; }
        List<File> ps=listPages(b); in.pageCount=ps.size();
        // v4.7 search index: per-page keywords + typed text (pNNNN.kw.txt).
        // Handwriting itself is NOT OCR'd (no offline model fits this app);
        // keywords are the honest bridge -- tag a page once, find it forever.
        StringBuilder ix=new StringBuilder();
        for(int i=0;i<ps.size();i++){
            String kw=readText(new File(b,baseOfStatic(ps.get(i))+".kw.txt"),"");
            if(kw.length()>0) ix.append(i).append("\u0001").append(kw).append("\u0002");
        }
        in.index=ix.toString();
        if(!ps.isEmpty()){ int[] sz=pageSize(ps.get(0)); in.thumbW=sz[0]; in.thumbH=sz[1]; }
        in.size=dirSize(b); in.modified=bookModified(b);
        in.srcMtime=thumbSourceMtime(b);
        bookInfoCache.put(b.getAbsolutePath(),in);
        return in;
    }
    /** Scan + filter on IO_EXEC, build views on UI. Generation counter
     *  drops stale results (fast typing / folder switching). */
    void rescanHome(){
        final int gen=++homeGen;
        final LinearLayout gb=gridBox;
        final String q=homeQuery, folder=homeFolder;
        Runnable work=new Runnable(){public void run(){
            awaitSaveBarrierBg(); // card mtimes/sizes see the latest save
            List<String> folders=listFolders();
            List<BookInfo> vis=new ArrayList<BookInfo>();
            for(File b:listBooks()){
                BookInfo in=scanBook(b);
                if(q.length()>0){
                    String ql=q.toLowerCase();
                    boolean hit=in.name.toLowerCase().contains(ql)
                        ||in.folder.toLowerCase().contains(ql)
                        ||in.subject.toLowerCase().contains(ql);
                    if(!hit&&in.index.length()>0){
                        for(String ent:in.index.split("\u0002")){
                            String[] kv=ent.split("\u0001",2);
                            if(kv.length==2&&kv[1].toLowerCase().contains(ql)){
                                hit=true;
                                try{ in.matchPage=Integer.parseInt(kv[0]); }catch(Exception e){}
                                in.matchText=kv[1]; break;
                            }
                        }
                    }
                    if(!hit) continue;
                }
                if(folder.equals("__none")&&in.folder.length()>0) continue;
                if(!folder.startsWith("__")&&!in.folder.equals(folder)) continue;
                vis.add(in);
            }
            final List<String> ff=folders; final List<BookInfo> fv=vis;
            Runnable apply=new Runnable(){public void run(){
                if(gen!=homeGen||gb!=gridBox) return;
                homeFoldersCache=ff; homeVisible=fv;
                buildFolderRow();
                fillGrid(fv);
            }};
            if(syncLoad) apply.run(); else ui.post(apply);
        }};
        if(syncLoad) work.run(); else IO_EXEC.execute(work);
    }
    void showHome(){
        if(canvas!=null){ canvas.flushSave(); canvas.dispose(); canvas=null; }
        toolbarHidden=false;
        FrameLayout rootLay=new FrameLayout(this);
        rootLay.setBackgroundColor(C("surface"));
        // v2.6: home must not auto-focus the search box (keyboard popped on
        // every launch). Container takes initial focus; search focuses on tap.
        rootLay.setFocusable(true); rootLay.setFocusableInTouchMode(true);
        LinearLayout lay=col(); lay.setPadding(dp(28),dp(20),dp(28),dp(96));
        // top app bar
        LinearLayout bar=row();
        LogoView logo=new LogoView(); // old logo, vector-crisp
        LinearLayout.LayoutParams lgp=lp(dp(52),dp(52)); lgp.setMargins(0,0,dp(14),0);
        bar.addView(logo,lgp);
        LinearLayout titles=col();
        titles.addView(tv("Yoga 手寫筆記",26,C("onSurface"),true));
        titles.addView(tv("喺 Create Pad 用 Real Pen 寫，眼望螢幕",13.5f,C("onSurfaceVariant"),false));
        bar.addView(titles,lpw(1));
        // search field
        LinearLayout search=row(); search.setBackground(round(C("surfaceContainerHigh"),28));
        search.setPadding(dp(14),0,dp(14),0);
        search.addView(new IconView("search",C("onSurfaceVariant")),lp(dp(22),dp(22)));
        final EditText se=new EditText(this); se.setHint(T("搜尋筆記本")); se.setText(homeQuery);
        se.setTextSize(15); se.setTextColor(C("onSurface")); se.setHintTextColor(C("onSurfaceVariant"));
        se.setBackgroundColor(0x00000000); se.setSingleLine(true);
        se.setFocusable(true); se.setFocusableInTouchMode(true);
        se.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){ homeQuery=s.toString();
                ui.removeCallbacks(searchDebounce); ui.postDelayed(searchDebounce,250); }
            public void afterTextChanged(Editable s){}
        });
        search.addView(se,lp(dp(200),dp(48)));
        bar.addView(search);
        bar.addView(iconBtn(dark()?"sun":"moon",false,new View.OnClickListener(){public void onClick(View v){
            prefs.edit().putBoolean("dark",!dark()).apply(); showHome(); }}),lp(dp(48),dp(48)));
        bar.addView(iconBtn("gear",false,new View.OnClickListener(){public void onClick(View v){ showSettings(false); }}),lp(dp(48),dp(48)));
        lay.addView(bar);
        // section header + import tonal action
        LinearLayout sec=row(); sec.setPadding(0,dp(22),0,dp(10));
        sec.addView(tv("最近筆記",17,C("onSurface"),true),lpw(1));
        TextView imp=pillBtn("匯入試卷／備份／批量包",C("secondaryContainer"),C("onSecondaryContainer"),
            new View.OnClickListener(){public void onClick(View v){ pickImport(REQ_IMPORT_HOME); }});
        sec.addView(imp);
        LinearLayout.LayoutParams nlp=lp(-2,-2); nlp.setMargins(dp(10),0,0,0);
        final int qn=notionQueue().size();
        TextView nb=pillBtn(qn>0?("Notion 筆記（待同步 "+qn+"）"):"Notion 筆記",
            C("primaryContainer"),C("onPrimaryContainer"),
            new View.OnClickListener(){public void onClick(View v){ notionBrowse(); }});
        sec.addView(nb,nlp);
        LinearLayout.LayoutParams slp=lp(-2,-2); slp.setMargins(dp(10),0,0,0);
        sec.addView(pillBtn(selectMode?"完成多選":"多選上傳",
            C("secondaryContainer"),C("onSecondaryContainer"),
            new View.OnClickListener(){public void onClick(View v){
                selectMode=!selectMode;
                if(!selectMode) selectedBooks.clear();
                showHome(); }}),slp);
        lay.addView(sec);
        folderRow=row(); folderRow.setPadding(0,0,0,dp(8));
        lay.addView(folderRow);
        buildFolderRow();
        if(selectMode){
            LinearLayout sel=row();
            sel.setBackground(round(C("primaryContainer"),20));
            sel.setPadding(dp(18),dp(10),dp(12),dp(10));
            LinearLayout.LayoutParams selp=lp(-1,-2); selp.setMargins(0,dp(4),0,dp(10));
            sel.setLayoutParams(selp);
            sel.addView(tv("已揀 "+selectedBooks.size()+" 本（撳卡片剔選）",15,
                C("onPrimaryContainer"),true),lpw(1));
            sel.addView(pillBtn("取消",0x00000000,C("onPrimaryContainer"),
                new View.OnClickListener(){public void onClick(View v){
                    selectMode=false; selectedBooks.clear(); showHome(); }}));
            sel.addView(pillBtn("全選",0x00000000,C("onPrimaryContainer"),
                new View.OnClickListener(){public void onClick(View v){
                    for(BookInfo bi:homeVisible) selectedBooks.add(bi.book.getName());
                    showHome(); }}));
            sel.addView(pillBtn("清除",0x00000000,C("onPrimaryContainer"),
                new View.OnClickListener(){public void onClick(View v){
                    selectedBooks.clear(); selectMode=false; showHome(); }}));
            sel.addView(pillBtn("上傳去 Notion",C("primary"),C("onPrimary"),
                new View.OnClickListener(){public void onClick(View v){
                    notionUploadSelected(); }}));
            lay.addView(sel);
        }
        gridBox=col();
        ScrollView sv=new ScrollView(this); sv.addView(lay);
        rootLay.addView(sv,new FrameLayout.LayoutParams(-1,-1));
        lay.addView(gridBox);
        // placeholder first; grid (disk scan + cards) after first frame,
        // so a dense notebook can never white-screen the home launch
        TextView loadingTv=tv("載入緊筆記…",15,C("onSurfaceVariant"),false);
        loadingTv.setPadding(dp(6),dp(24),0,0); gridBox.addView(loadingTv);
        // extended FAB
        LinearLayout fab=row(); fab.setBackground(ripple(C("primaryContainer"),20));
        fab.setPadding(dp(18),dp(14),dp(22),dp(14)); fab.setElevation(dp(4));
        fab.addView(new IconView("plus",C("onPrimaryContainer")),lp(dp(24),dp(24)));
        TextView ft=tv("  新筆記",16,C("onPrimaryContainer"),true); fab.addView(ft);
        fab.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ nameDialog(null); }});
        fab.setClickable(true);
        FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.RIGHT);
        fp.setMargins(0,0,dp(28),dp(28)); rootLay.addView(fab,fp);
        setContentView(rootLay);
        rootLay.requestFocus();
        rescanHome(); // disk scan on IO_EXEC; placeholder until it lands
    }
    void buildFolderRow(){
        if(folderRow==null) return;
        folderRow.removeAllViews();
        HorizontalScrollView hsv=new HorizontalScrollView(this); hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout r=row();
        final String[][] base={{"__recent","最近"},{"__all","全部"},{"__none","未分類"}};
        for(final String[] b:base){
            TextView ch=chip(b[1],homeFolder.equals(b[0]),new View.OnClickListener(){public void onClick(View v){
                homeFolder=b[0]; buildFolderRow(); rescanHome(); }});
            LinearLayout.LayoutParams cp=lp(-2,-2); cp.setMargins(0,0,dp(8),0); r.addView(ch,cp);
        }
        for(final String f:homeFoldersCache){
            TextView ch=chip(f,homeFolder.equals(f),new View.OnClickListener(){public void onClick(View v){
                homeFolder=f; buildFolderRow(); rescanHome(); }});
            LinearLayout.LayoutParams cp=lp(-2,-2); cp.setMargins(0,0,dp(8),0); r.addView(ch,cp);
        }
        TextView add=chip("＋ 資料夾",false,new View.OnClickListener(){public void onClick(View v){ folderDialog(null); }});
        LinearLayout.LayoutParams ap=lp(-2,-2); ap.setMargins(0,0,dp(8),0); r.addView(add,ap);
        if(!homeFolder.startsWith("__")){
            final String cur=homeFolder;
            TextView rn=chip("改名",false,new View.OnClickListener(){public void onClick(View v){ folderDialog(cur); }});
            LinearLayout.LayoutParams rp2=lp(-2,-2); rp2.setMargins(0,0,dp(8),0); r.addView(rn,rp2);
            TextView del=chip("刪除資料夾",false,new View.OnClickListener(){public void onClick(View v){
                confirmDialog("刪除資料夾「"+cur+"」？","入面嘅筆記本唔會刪，會變返未分類。","刪除",new Runnable(){public void run(){
                    IO_EXEC.execute(new Runnable(){public void run(){
                        for(File b:listBooks()) if(bookFolder(b).equals(cur)) new File(b,"folder.txt").delete();
                        List<String> fs=listFolders(); fs.remove(cur); saveFolders(fs);
                        ui.post(new Runnable(){public void run(){
                            homeFolder="__recent"; showHome(); }});
                    }});
                }});
            }});
            r.addView(del,lp(-2,-2));
        }
        hsv.addView(r); folderRow.addView(hsv,new LinearLayout.LayoutParams(-1,-2));
    }
    void fillGrid(List<BookInfo> books){
        long t0=System.currentTimeMillis();
        if(gridBox==null) return;
        gridBox.removeAllViews();
        if(books.isEmpty()){
            LinearLayout e=col(); e.setGravity(Gravity.CENTER); e.setPadding(0,dp(70),0,0);
            IconView iv=new IconView("book",C("outline"));
            LinearLayout.LayoutParams ip=lp(dp(88),dp(88)); ip.gravity=Gravity.CENTER; e.addView(iv,ip);
            TextView t1=tv(homeQuery.length()>0?"搵唔到筆記本":"未有筆記",19,C("onSurface"),true);
            t1.setGravity(Gravity.CENTER); e.addView(t1);
            TextView t2=tv("撳右下角「新筆記」開始寫，或者匯入一份試卷操卷",14,C("onSurfaceVariant"),false);
            t2.setGravity(Gravity.CENTER); e.addView(t2);
            gridBox.addView(e); logMainOp("fillGrid",t0); return;
        }
        SimpleDateFormat sdf=new SimpleDateFormat("M月d日 HH:mm",Locale.getDefault());
        for(int i=0;i<books.size();i+=3){
            LinearLayout r=row(); r.setGravity(Gravity.TOP);
            for(int j=0;j<3;j++){
                if(i+j<books.size()) r.addView(bookCard(books.get(i+j),sdf),new LinearLayout.LayoutParams(0,-2,1));
                else r.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            }
            gridBox.addView(r);
        }
        logMainOp("fillGrid",t0);
    }
    View bookCard(final BookInfo in,SimpleDateFormat sdf){
        final File b=in.book;
        LinearLayout card=col();
        card.setBackground(ripple(C("surfaceContainer"),24));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);
        cp.setMargins(dp(6),dp(6),dp(6),dp(6)); card.setLayoutParams(cp);
        card.setPadding(dp(12),dp(12),dp(12),dp(10)); card.setElevation(dp(1));
        final boolean isSel=selectedBooks.contains(b.getName());
        if(selectMode){
            LinearLayout chk=row(); chk.setPadding(dp(2),0,0,dp(8));
            TextView box=tv(isSel?"✓":"○",20,isSel?C("onPrimary"):C("onSurfaceVariant"),true);
            box.setGravity(Gravity.CENTER);
            box.setBackground(round(isSel?C("primary"):C("surfaceContainerHigh"),14));
            chk.addView(box,lp(dp(36),dp(36)));
            String subj=in.subject;
            chk.addView(tv("  "+(subj.length()>0?subj:"未分類")
                +(in.notionLinked?" · 已連結 Notion":""),
                13,C("onSurfaceVariant"),false),lpw(1));
            card.addView(chk);
            if(isSel){ GradientDrawable selBg=round(C("primaryContainer"),20);
                selBg.setStroke(dp(3),C("primary")); card.setBackground(selBg); }
        }
        final ImageView thumb=new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        thumb.setAdjustViewBounds(true);
        thumb.setBackground(round(dark()?0xFF2A2A2E:0xFFF3EFE2,16));
        thumb.setImageBitmap(null); // placeholder colour while rendering
        thumb.setContentDescription("筆記本預覽載入緊");
        thumb.setTag(b.getAbsolutePath());
        int[] tsz=new int[]{in.thumbW,in.thumbH}; // from IO scan, no UI disk read
        // card width unknown at build; use aspect via fixed reference width,
        // FIT_CENTER guarantees no stretch/crop whatever the card width.
        int cardW=Math.max(dp(160),getResources().getDisplayMetrics().widthPixels/3-dp(36));
        int thumbH=Math.max(dp(90),Math.min(dp(420),Math.round(cardW*(float)tsz[1]/tsz[0])));
        card.addView(thumb,lp(-1,thumbH));
        loadThumb(in,thumb);
        LinearLayout info=row(); info.setPadding(dp(4),dp(10),0,0);
        LinearLayout texts=col();
        TextView name=tv(in.name,16.5f,C("onSurface"),true);
        name.setSingleLine(true); name.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(name);
        String fl=in.folder;
        String subjTag=in.subject;
        texts.addView(tv(in.pageCount+" 頁 · "+fmtSize(in.size)+" · "+sdf.format(new Date(in.modified))
            +(subjTag.length()>0?" · 科目："+subjTag:"")+(fl.length()>0&&!fl.equals(subjTag)?" · "+fl:""),12.5f,C("onSurfaceVariant"),false));
        if(in.matchPage>=0&&homeQuery.length()>0){
            TextView mt=tv("第 "+(in.matchPage+1)+" 頁："+in.matchText,12.5f,C("primary"),true);
            mt.setSingleLine(true); mt.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(mt);
        }
        info.addView(texts,lpw(1));
        info.addView(iconBtn("more",false,new View.OnClickListener(){public void onClick(View v){ bookMenu(b); }}),lp(dp(44),dp(44)));
        card.addView(info);
        card.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            if(selectMode){
                if(selectedBooks.contains(b.getName())) selectedBooks.remove(b.getName());
                else selectedBooks.add(b.getName());
                if(selectedBooks.isEmpty()) selectMode=false;
                showHome();
            } else if(in.matchPage>=0&&homeQuery.length()>0) openBookAt(b,in.matchPage);
            else openBook(b); }});
        card.setOnLongClickListener(new View.OnLongClickListener(){
            public boolean onLongClick(View v){
                if(!selectMode){ selectMode=true; selectedBooks.add(b.getName());
                    showHome(); toast("多選模式：剔選筆記本，再撳「上傳去 Notion」"); }
                return true; }});
        card.setClickable(true); card.setLongClickable(true);
        return card;
    }
    static final java.util.concurrent.ExecutorService THUMB_EXEC=java.util.concurrent.Executors.newSingleThreadExecutor();
    // coalesced requests: every card waiting on the same book gets the result
    static final java.util.Map<String,List<java.lang.ref.WeakReference<ImageView>>> THUMB_WAITERS=
        java.util.Collections.synchronizedMap(new java.util.HashMap<String,List<java.lang.ref.WeakReference<ImageView>>>());
    static final java.util.Set<String> THUMB_QUEUED=
        java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    static final android.util.LruCache<String,Bitmap> THUMB_CACHE=
        new android.util.LruCache<String,Bitmap>(8*1024*1024){
            protected int sizeOf(String k,Bitmap v){ return v.getByteCount(); }};
    /** Newest mtime of anything that changes the first-page preview. */
    static long thumbSourceMtime(File b){
        long newest=0; File[] fs=b.listFiles();
        if(fs!=null) for(File f:fs){
            String n=f.getName();
            if(n.equals("thumb.jpg")||n.startsWith("thumb.jpg.tmp")) continue;
            if(n.endsWith(".dat")||n.endsWith(".jpg")||n.endsWith(".images")
               ||n.endsWith(".meta")||n.equals("paper.txt")) newest=Math.max(newest,f.lastModified());
        }
        return newest;
    }
    void loadThumb(final BookInfo in,final ImageView iv){
        final File b=in.book;
        final String key=b.getAbsolutePath();
        // disk cache is only valid while newer than every source file;
        // edits delete thumb.jpg and bump page mtimes, so stale never served.
        // srcMtime comes from the IO home scan -- no listFiles on UI.
        final long srcMtime=in.srcMtime;
        final boolean dk=dark();
        final String cacheKey=key+"@"+srcMtime+(dk?"#dark":"#light");
        Bitmap hit=THUMB_CACHE.get(cacheKey);
        if(hit!=null&&!hit.isRecycled()){ iv.setImageBitmap(hit); return; }
        synchronized(THUMB_WAITERS){
            List<java.lang.ref.WeakReference<ImageView>> w=THUMB_WAITERS.get(cacheKey);
            if(w!=null){ w.add(new java.lang.ref.WeakReference<ImageView>(iv)); return; }
            w=new ArrayList<java.lang.ref.WeakReference<ImageView>>();
            w.add(new java.lang.ref.WeakReference<ImageView>(iv));
            THUMB_WAITERS.put(cacheKey,w);
        }
        THUMB_EXEC.execute(new Runnable(){public void run(){
            Bitmap bm=null;
            try{
                awaitSaveBarrierBg(); // never render a pre-save page
                File thumb=new File(b,dk?"thumb-dark.jpg":"thumb.jpg");
                if(thumb.exists()&&thumb.lastModified()>=srcMtime){
                    BitmapFactory.Options o=new BitmapFactory.Options();
                    o.inJustDecodeBounds=true;
                    BitmapFactory.decodeFile(thumb.getAbsolutePath(),o);
                    o.inJustDecodeBounds=false; o.inSampleSize=1;
                    while(o.outWidth/o.inSampleSize>960) o.inSampleSize*=2;
                    bm=BitmapFactory.decodeFile(thumb.getAbsolutePath(),o);
                }
                if(bm==null&&!powerSave()){
                    CanvasView tmp=new CanvasView(MainActivity.this);
                    { int[] ps=paperSpec(b); tmp.paper=ps[0]; tmp.lineH=ps[1]; }
                    List<File> ps=listPages(b);
                    List<Stroke> st=tmp.readStrokes(ps.get(0));
                    // dense page: decimate points for the thumbnail only
                    // (cap ~60k points) and render straight at thumb size,
                    // never a full 1600px page then downscale
                    long totalPts=0; for(Stroke x:st) totalPts+=x.pts.size();
                    if(totalPts>60000){
                        int stride=(int)Math.ceil(totalPts/60000.0);
                        List<Stroke> dec=new ArrayList<Stroke>(st.size());
                        for(Stroke x:st){
                            Stroke n=copyStrokeMeta(x);
                            for(int i=0;i<x.pts.size();i+=stride) n.pts.add(x.pts.get(i));
                            if(x.pts.size()>1&&(x.pts.size()-1)%stride!=0)
                                n.pts.add(x.pts.get(x.pts.size()-1));
                            if(!n.pts.isEmpty()) dec.add(n);
                        }
                        st=dec;
                    }
                    bm=tmp.renderBitmapScaled(ps.get(0),st,tmp.paper,480,dk);
                    // atomic disk-cache write: tmp + rename
                    File tmpF=new File(b,(dk?"thumb-dark.jpg":"thumb.jpg")+".tmp"+System.currentTimeMillis());
                    FileOutputStream fos=new FileOutputStream(tmpF);
                    bm.compress(Bitmap.CompressFormat.JPEG,80,fos); fos.close();
                    if(!tmpF.renameTo(thumb)) tmpF.delete();
                }
            }catch(Throwable e){}
            final Bitmap fb=bm;
            if(fb!=null) THUMB_CACHE.put(cacheKey,fb);
            List<java.lang.ref.WeakReference<ImageView>> waiters;
            synchronized(THUMB_WAITERS){ waiters=THUMB_WAITERS.remove(cacheKey); }
            if(fb!=null&&waiters!=null){
                final List<java.lang.ref.WeakReference<ImageView>> fw=waiters;
                ui.post(new Runnable(){public void run(){
                    for(java.lang.ref.WeakReference<ImageView> r:fw){
                        ImageView v=r.get();
                        if(v!=null&&key.equals(v.getTag())) v.setImageBitmap(fb);
                    }
                }});
            }
        }});
    }
    void bookMenu(final File b){
        BookInfo cached=bookInfoCache.get(b.getAbsolutePath());
        if(cached==null&&!syncLoad){
            IO_EXEC.execute(new Runnable(){public void run(){
                scanBook(b);
                ui.post(new Runnable(){public void run(){ bookMenu(b); }});
            }});
            return;
        }
        final String curTag=cached!=null?cached.tag:bookSubjectTag(b);
        final String menuName=cached!=null?cached.name:bookName(b);
        sheetMenu(menuName,new String[]{"開啟","改名",
            "科目標籤"+(curTag.length()>0?"："+curTag:"（未標）"),
            "移去資料夾","備份匯出（.yoganotes）","刪除"},new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface d,int w){
                if(w==0) openBook(b);
                else if(w==1) nameDialog(b);
                else if(w==2) subjectTagPicker(b);
                else if(w==4) backupBook(b);
                else if(w==3){
                    final List<String> fs=new ArrayList<String>(homeFoldersCache);
                    String[] items=new String[fs.size()+1]; items[0]="未分類";
                    for(int i=0;i<fs.size();i++) items[i+1]=fs.get(i);
                    sheetMenu("移去邊個資料夾？",items,new DialogInterface.OnClickListener(){
                        public void onClick(DialogInterface d2,final int w2){
                            IO_EXEC.execute(new Runnable(){public void run(){
                                if(w2==0) new File(b,"folder.txt").delete();
                                else writeText(new File(b,"folder.txt"),fs.get(w2-1));
                                ui.post(new Runnable(){public void run(){ showHome(); }});
                            }});
                        }});
                }
                else confirmDialog("刪除「"+menuName+"」？","成個筆記本會冇晒，唔可以還原。","刪除",
                    new Runnable(){public void run(){
                        for(String k:new ArrayList<String>(THUMB_CACHE.snapshot().keySet())) if(k.startsWith(b.getAbsolutePath()+"@")) THUMB_CACHE.remove(k);
                        bookInfoCache.remove(b.getAbsolutePath());
                        IO_EXEC.execute(new Runnable(){public void run(){
                            File[] pf=b.listFiles(); if(pf!=null) for(File x:pf) cancelSavesFor(x);
                            awaitSaveBarrierBg(); // in-flight save cannot resurrect
                            deleteRec(b);
                            ui.post(new Runnable(){public void run(){ showHome(); }});
                        }});
                    }});
            }});
    }
    /** Leading icon for a menu row, guessed from its label. */
    String menuIcon(String t){
        if(t.contains("刪除")) return "trash";
        if(t.contains("改名")||t.contains("編輯")) return "pen";
        if(t.contains("資料夾")) return "folder";
        if(t.contains("科目")||t.contains("標籤")) return "tag";
        if(t.contains("備份")) return "copy";
        if(t.contains("開啟")||t.contains("打開")) return "book";
        if(t.contains("匯入")||t.contains("插入圖片")) return "image";
        if(t.contains("匯出")||t.contains("PNG")||t.contains("PDF")) return "share";
        if(t.contains("Notion")||t.contains("同步")||t.contains("上傳")) return "sync";
        if(t.contains("底紙")||t.contains("紙")) return "page";
        if(t.contains("深色")||t.contains("淺色")) return "moon";
        if(t.contains("設定")) return "gear";
        if(t.contains("全屏")||t.contains("收起")) return "fit";
        if(t.contains("頁")) return "grid";
        if(t.contains("智能")||t.contains("反轉")||t.contains("原色")) return "palette";
        return "chevR";
    }
    /** Saber-style bottom sheet menu (custom, no AndroidX). */
    void sheetMenu(String title,String[] items,final DialogInterface.OnClickListener l){
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),24));
        panel.setPadding(dp(20),dp(14),dp(20),dp(16));
        View handle=new View(this); handle.setBackground(round(C("outline"),2));
        LinearLayout.LayoutParams hp=lp(dp(36),dp(4)); hp.gravity=Gravity.CENTER; hp.setMargins(0,0,0,dp(12));
        panel.addView(handle,hp);
        if(title!=null&&title.length()>0){ TextView t=tv(title,17,C("onSurface"),true); t.setPadding(dp(4),0,0,dp(8)); panel.addView(t); }
        for(int i=0;i<items.length;i++){
            final int idx=i;
            LinearLayout it=row();
            it.setPadding(dp(12),dp(6),dp(14),dp(6)); it.setBackground(ripple(0x00000000,16));
            it.setMinimumHeight(dp(52));
            FrameLayout ic=new FrameLayout(this);
            ic.setBackground(round(C("secondaryContainer"),20));
            ic.addView(new IconView(menuIcon(items[i]),C("onSecondaryContainer")),
                new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
            LinearLayout.LayoutParams icp=lp(dp(40),dp(40)); icp.setMargins(0,0,dp(14),0);
            it.addView(ic,icp);
            it.addView(tv(items[i],16,C("onSurface"),false),lpw(1));
            it.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ dlg.dismiss(); l.onClick(dlg,idx); }});
            it.setClickable(true);
            panel.addView(it);
        }
        dlg.setContentView(panel);
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.gravity=Gravity.BOTTOM; a.width=dp(560);
            a.y=dp(16); win.setAttributes(a); }
        dlg.show();
    }
    void confirmDialog(String title,String msg,String ok,final Runnable r){
        if(isFinishing()||isDestroyed()) return;
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(26),dp(24),dp(26),dp(18));
        panel.addView(tv(title,19,C("onSurface"),true));
        TextView m=tv(msg,15,C("onSurfaceVariant"),false); m.setPadding(0,dp(10),0,dp(18)); panel.addView(m);
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT);
        btns.addView(pillBtn("取消",0x00000000,C("primary"),new View.OnClickListener(){public void onClick(View v){ dlg.dismiss(); }}));
        btns.addView(pillBtn(ok,C("primary"),C("onPrimary"),new View.OnClickListener(){public void onClick(View v){ dlg.dismiss(); r.run(); }}));
        panel.addView(btns);
        dlg.setContentView(panel);
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.width=dp(480); win.setAttributes(a); }
        dlg.show();
    }

    void confirmDialog2(String t,String m,String ok,Runnable r,Runnable c){
        confirmDialog3(t,m,ok,"取消",r,c); }
    void confirmDialog3(String title,String msg,String ok,String cancelLabel,final Runnable r,final Runnable onCancel){
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(26),dp(24),dp(26),dp(18));
        panel.addView(tv(title,19,C("onSurface"),true));
        TextView m=tv(msg,15,C("onSurfaceVariant"),false); m.setPadding(0,dp(10),0,dp(18)); panel.addView(m);
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT);
        btns.addView(pillBtn(cancelLabel,0x00000000,C("primary"),new View.OnClickListener(){public void onClick(View v){
            dlg.dismiss(); if(onCancel!=null) onCancel.run(); }}));
        btns.addView(pillBtn(ok,C("primary"),C("onPrimary"),new View.OnClickListener(){public void onClick(View v){
            dlg.dismiss(); r.run(); }}));
        panel.addView(btns); dlg.setContentView(panel);
        dlg.setOnCancelListener(new DialogInterface.OnCancelListener(){
            public void onCancel(DialogInterface d){ if(onCancel!=null) onCancel.run(); }});
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.width=dp(480); win.setAttributes(a); }
        dlg.show();
    }
    long dirSize(File f){ long t=0; if(f.isDirectory()){ File[] c=f.listFiles();
        if(c!=null) for(File x:c) t+=dirSize(x); } else t=f.length(); return t; }
    String fmtSize(long n){ if(n<1024) return n+" B";
        if(n<1048576) return String.format("%.0f KB",n/1024f);
        return String.format("%.1f MB",n/1048576f); }
    /** v2.9 update safety: notes live in app-private files/notebooks and
     *  an overwrite upgrade never touches that folder. On first launch of
     *  a new version, zip ALL notebooks to Download/YogaNotes/ (or the
     *  app external folder if storage permission is not granted) BEFORE
     *  anything else, so even a bad update cannot lose notes. Restore by
     *  importing the .yoganotes file from home. */
    void autoBackupOnUpgrade(){
        final String last=prefs.getString("lastVersion","");
        if(VERSION_NAME.equals(last)) return;
        if(last.length()==0){ // fresh install, nothing to protect yet
            prefs.edit().putString("lastVersion",VERSION_NAME).apply(); return; }
        // v4.0: delayed + low priority so zipping every notebook does
        // not compete with first frame / home scan / thumbnails on the
        // Atom CPU (idle-ANR contributor on first launch after update).
        // lastVersion is only recorded after the backup lands, so a
        // kill during the delay simply retries next launch.
        Thread backupThread=new Thread(new Runnable(){public void run(){
            try{ Thread.sleep(10000); }catch(Exception e){}
            final List<File> books=listBooks(); // disk scan off UI (v4.0)
            if(books.isEmpty()){
                prefs.edit().putString("lastVersion",VERSION_NAME).apply(); return; }
            File tmpOut=null;
            try{
                boolean perm=checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    ==android.content.pm.PackageManager.PERMISSION_GRANTED;
                File dir=perm?new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS),"YogaNotes")
                    :new File(getExternalFilesDir(null),"backups");
                dir.mkdirs();
                File out=new File(dir,"auto-backup-before-v"+VERSION_NAME+".yoganotes");
                tmpOut=new File(dir,out.getName()+".tmp");
                java.util.zip.ZipOutputStream zos=new java.util.zip.ZipOutputStream(
                    new BufferedOutputStream(new FileOutputStream(tmpOut)));
                byte[] buf=new byte[65536];
                for(File b:books){
                    File[] fs=b.listFiles();
                    if(fs==null) continue;
                    for(File f:fs){ if(!f.isFile()||f.getName().equals("thumb.jpg")) continue;
                        zos.putNextEntry(new java.util.zip.ZipEntry(
                            "books/"+b.getName()+"/"+f.getName()));
                        FileInputStream in=new FileInputStream(f); int r;
                        while((r=in.read(buf))>0) zos.write(buf,0,r);
                        in.close(); zos.closeEntry(); }
                }
                zos.close();
                if(out.exists()) out.delete();
                if(!tmpOut.renameTo(out)) throw new Exception("rename");
                final String where=(perm?"Download/YogaNotes/":"Android/data/com.yoganotes.app/files/backups/")
                    +out.getName();
                prefs.edit().putString("lastVersion",VERSION_NAME).apply();
                ui.post(new Runnable(){public void run(){
                    toast("更新前已自動備份全部筆記："+where); }});
            }catch(Throwable e){
                if(tmpOut!=null) tmpOut.delete();
            }
        }});
        backupThread.setPriority(Thread.MIN_PRIORITY);
        backupThread.start();
    }
    /** Restore an auto-backup (books/<dir>/<file> entries): each book
     *  folder is copied back as a new notebook, existing notes untouched. */
    int importAutoBackup(java.util.zip.ZipFile zf,
            Map<String,java.util.zip.ZipEntry> entries) throws Exception{
        Map<String,File> made=new LinkedHashMap<String,File>();
        byte[] buf=new byte[65536];
        for(Map.Entry<String,java.util.zip.ZipEntry> en:entries.entrySet()){
            String n=en.getKey();
            if(!n.startsWith("books/")) continue;
            String rest=n.substring(6);
            int slash=rest.indexOf('/');
            if(slash<=0) continue;
            String bookDir=rest.substring(0,slash), file=rest.substring(slash+1);
            if(file.contains("/")||file.length()==0) continue;
            File book=made.get(bookDir);
            if(book==null){ book=createBook("還原筆記","legacy"); made.put(bookDir,book); }
            InputStream in=zf.getInputStream(en.getValue());
            FileOutputStream out=new FileOutputStream(new File(book,file));
            int r; while((r=in.read(buf))>0) out.write(buf,0,r);
            out.close(); in.close();
        }
        return made.size();
    }
    /** Backup: zip the whole notebook folder to Download/YogaNotes/.
     *  Restore by importing the .yoganotes file from home 匯入. */
    void backupBook(final File b){
        if(checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},1);
            toast("俾咗權限之後再撳備份"); return; }
        if(canvas!=null&&curBook!=null&&curBook.equals(b)) canvas.flushSave();
        toast("備份緊…");
        new Thread(new Runnable(){public void run(){
            awaitSaveBarrierBg(); // zip includes the latest save
            File tmpOut=null;
            try{
                File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"YogaNotes");
                dir.mkdirs();
                String base=bookName(b).replaceAll("[\\\\/:*?\"<>|]","_");
                File out=uniqueFile(dir,base,".yoganotes");
                tmpOut=new File(dir,out.getName()+".tmp");
                java.util.zip.ZipOutputStream zos=new java.util.zip.ZipOutputStream(
                    new BufferedOutputStream(new FileOutputStream(tmpOut)));
                File[] fs=b.listFiles();
                byte[] buf=new byte[65536];
                if(fs!=null) for(File f:fs){ if(!f.isFile()||f.getName().equals("thumb.jpg")) continue;
                    zos.putNextEntry(new java.util.zip.ZipEntry(f.getName()));
                    FileInputStream in=new FileInputStream(f); int r;
                    while((r=in.read(buf))>0) zos.write(buf,0,r);
                    in.close(); zos.closeEntry(); }
                zos.close();
                if(!tmpOut.renameTo(out)) throw new Exception("寫唔到檔案");
                final String nm=out.getName(), sz=fmtSize(out.length());
                ui.post(new Runnable(){public void run(){
                    toast("已備份：Download/YogaNotes/"+nm+"（"+sz+"）"); }});
            }catch(final Throwable e){
                if(tmpOut!=null) tmpOut.delete();
                ui.post(new Runnable(){public void run(){ toast("備份失敗："+e.getMessage()); }});
            }
        }}).start();
    }
    int importBackup(File tmp) throws Exception{
        java.util.zip.ZipInputStream zis=new java.util.zip.ZipInputStream(
            new BufferedInputStream(new FileInputStream(tmp)));
        File book=createBook("還原筆記","legacy");
        byte[] buf=new byte[65536]; int files=0; long total=0;
        java.util.zip.ZipEntry en;
        try{
        while((en=zis.getNextEntry())!=null){
            if(files>=2000) throw new Exception("備份檔太多檔案，唔似係 YogaNotes 備份。");
            String name=new File(en.getName()).getName(); // zip-slip guard
            if(name.length()==0||name.contains("..")) continue;
            if(!(name.endsWith(".dat")||name.endsWith(".jpg")||name.endsWith(".meta")
                ||name.endsWith(".images")||name.endsWith(".txt"))) continue;
            File out=new File(book,name);
            FileOutputStream fos=new FileOutputStream(out); int r; long one=0;
            while((r=zis.read(buf))>0){ one+=r; total+=r;
                if(one>64L*1024*1024||total>256L*1024*1024){ fos.close();
                    throw new Exception("備份檔太大（超過上限），已停止還原。"); }
                fos.write(buf,0,r); }
            fos.close(); files++;
        }
        }catch(Exception e){ deleteRec(book); throw e; }
        finally{ try{zis.close();}catch(Exception e){} }
        if(files==0||!new File(book,"name.txt").exists()){
            deleteRec(book); throw new Exception("呢個唔係 YogaNotes 備份檔。"); }
        new File(book,"thumb.jpg").delete();
        return files;
    }

    // ---------- 批量匯入包（Notion 同步用，v2.7） ----------
    // Zip 分三種：(a) 根目錄有 notion-pack.json = manifest 批量包；
    // (b) 冇 manifest、冇 name.txt，但有「科目/檔名.pdf」= 資料夾包；
    // (c) 其餘 = 單本 .yoganotes 備份還原（舊行為不變）。
    // 每項 PDF 變一本新筆記本，folder.txt=科目，source.txt 第一行=id
    // （第二行=updated）。已有同 id 就跳過，絕不覆寫已寫嘅墨跡。
    static class PackItem{ String id,title,subject,file,updated; }
    static String packClean(String t,int max){
        if(t==null) return "";
        t=t.replaceAll("[\\r\\n\\t]+"," ").trim();
        if(t.length()>max) t=t.substring(0,max).trim();
        return t;
    }
    static String packNormPath(String n){
        if(n==null) return "";
        n=n.replace('\\','/').trim();
        while(n.startsWith("./")) n=n.substring(2);
        return n;
    }
    static boolean packPathSafe(String n){
        return n.length()>0&&!n.startsWith("/")&&!n.equals("..")
            &&!n.startsWith("../")&&!n.contains("/../")&&!n.endsWith("/..");
    }
    /** Returns summary text for a batch pack, or null if it was a
     *  single-notebook backup restore. Throws only on structural
     *  problems (bad manifest / too many items) before importing. */
    String importZip(File tmp,ProgressDialog pd) throws Exception{
        java.util.zip.ZipFile zf;
        try{ zf=new java.util.zip.ZipFile(tmp); }
        catch(Exception e){ throw new Exception("呢個壓縮檔開唔到，可能損壞咗。"); }
        try{
            Map<String,java.util.zip.ZipEntry> entries=
                new LinkedHashMap<String,java.util.zip.ZipEntry>();
            List<String> folderPdfs=new ArrayList<String>();
            Enumeration<? extends java.util.zip.ZipEntry> en=zf.entries();
            while(en.hasMoreElements()){
                java.util.zip.ZipEntry e=en.nextElement();
                String n=packNormPath(e.getName());
                if(e.isDirectory()||!packPathSafe(n)) continue; // zip-slip guard
                if(!entries.containsKey(n)) entries.put(n,e);
                if(n.contains("/")&&n.toLowerCase(Locale.US).endsWith(".pdf")
                   &&!n.substring(n.lastIndexOf('/')+1).startsWith("."))
                    folderPdfs.add(n);
            }
            List<PackItem> items=null;
            if(entries.containsKey("notion-pack.json")){
                items=parsePackManifest(zf,entries.get("notion-pack.json"));
            }else if(!entries.containsKey("name.txt")&&!folderPdfs.isEmpty()){
                Collections.sort(folderPdfs);
                if(folderPdfs.size()>200)
                    throw new Exception("批量包有 "+folderPdfs.size()+" 份 PDF，超過上限 200 份。請拆細再匯入。");
                items=new ArrayList<PackItem>();
                for(String path:folderPdfs){
                    PackItem it=new PackItem();
                    it.file=path; it.id=path; it.updated="";
                    it.subject=packClean(path.substring(0,path.indexOf('/')),60)
                        .replace("/","").replace("\\","");
                    String base=path.substring(path.lastIndexOf('/')+1);
                    it.title=packClean(base.substring(0,base.length()-4),100);
                    if(it.title.length()==0) it.title="未命名筆記";
                    items.add(it);
                }
            }
            boolean isAuto=false;
            for(String n:entries.keySet()) if(n.startsWith("books/")&&n.endsWith("/name.txt")){ isAuto=true; break; }
            if(isAuto){
                progress(pd,"還原自動備份緊…");
                int nb=importAutoBackup(zf,entries);
                return "已還原 "+nb+" 本筆記（原有筆記冇郁）";
            }
            if(items==null){ // single-notebook backup, old behaviour
                progress(pd,"還原備份緊…");
                importBackup(tmp);
                return null;
            }
            return importPack(zf,entries,items,pd);
        }finally{ try{zf.close();}catch(Exception e){} }
    }
    List<PackItem> parsePackManifest(java.util.zip.ZipFile zf,
            java.util.zip.ZipEntry en) throws Exception{
        InputStream in=zf.getInputStream(en);
        ByteArrayOutputStream bos=new ByteArrayOutputStream();
        byte[] buf=new byte[16384]; int r; long total=0;
        while((r=in.read(buf))>0){ total+=r;
            if(total>2L*1024*1024){ in.close();
                throw new Exception("批量包清單（notion-pack.json）太大，唔似係正常批量包。"); }
            bos.write(buf,0,r); }
        in.close();
        JSONObject root;
        try{ root=new JSONObject(new String(bos.toByteArray(),"UTF-8")); }
        catch(Exception e){ throw new Exception("批量包清單（notion-pack.json）讀唔明，可能損壞咗。"); }
        if(root.optInt("version",0)!=1)
            throw new Exception("呢個批量包版本唔支援（要 version 1）。");
        org.json.JSONArray arr=root.optJSONArray("items");
        if(arr==null) throw new Exception("批量包清單冇 items。");
        if(arr.length()>200)
            throw new Exception("批量包有 "+arr.length()+" 項，超過上限 200 項。請拆細再匯入。");
        List<PackItem> items=new ArrayList<PackItem>();
        for(int i=0;i<arr.length();i++){
            JSONObject o=arr.optJSONObject(i);
            PackItem it=new PackItem();
            if(o==null){ it.id=""; it.title="第 "+(i+1)+" 項"; it.subject="";
                it.file=""; it.updated=""; items.add(it); continue; }
            it.file=packNormPath(o.optString("file",""));
            it.id=packClean(o.optString("id",""),200);
            if(it.id.length()==0) it.id=it.file;
            it.title=packClean(o.optString("title",""),100);
            if(it.title.length()==0){
                String base=it.file.substring(it.file.lastIndexOf('/')+1);
                if(base.toLowerCase(Locale.US).endsWith(".pdf"))
                    base=base.substring(0,base.length()-4);
                it.title=packClean(base,100);
                if(it.title.length()==0) it.title="未命名筆記";
            }
            it.subject=packClean(o.optString("subject",""),60)
                .replace("/","").replace("\\","");
            it.updated=packClean(o.optString("updated",""),64);
            items.add(it);
        }
        return items;
    }
    String importPack(java.util.zip.ZipFile zf,
            Map<String,java.util.zip.ZipEntry> entries,
            List<PackItem> items,ProgressDialog pd){
        // ids already on device: source.txt first line of every book
        Set<String> existing=new HashSet<String>();
        for(File b:listBooks()){
            String id=readText(new File(b,"source.txt"),"").trim();
            if(id.length()>0) existing.add(id);
        }
        LinkedHashSet<String> folders=new LinkedHashSet<String>(listFolders());
        int imported=0,pages=0,skipped=0,failed=0; boolean cancelled=false;
        List<String> failNames=new ArrayList<String>();
        File packTmp=new File(getCacheDir(),"pack-item.tmp");
        for(int i=0;i<items.size();i++){
            PackItem it=items.get(i);
            if(importCancel){ cancelled=true; break; }
            progress(pd,"批量匯入：第 "+(i+1)+" / "+items.size()+" 本「"
                +it.title+"」…（撳返回取消）");
            if(it.id.length()>0&&existing.contains(it.id)){ skipped++; continue; }
            File book=null;
            try{
                if(!packPathSafe(it.file)
                   ||!it.file.toLowerCase(Locale.US).endsWith(".pdf"))
                    throw new Exception("清單入面嘅檔案路徑唔啱");
                java.util.zip.ZipEntry en=entries.get(it.file);
                if(en==null) throw new Exception("包入面搵唔到檔案");
                if(en.getSize()>128L*1024*1024)
                    throw new Exception("PDF 超過 128MB 上限");
                InputStream in=zf.getInputStream(en);
                FileOutputStream out=new FileOutputStream(packTmp);
                byte[] buf=new byte[65536]; int r; long copied=0;
                while((r=in.read(buf))>0){
                    if(importCancel){ out.close(); in.close();
                        throw new Exception("cancelled"); }
                    copied+=r;
                    if(copied>128L*1024*1024){ out.close(); in.close();
                        throw new Exception("PDF 超過 128MB 上限"); }
                    out.write(buf,0,r);
                }
                in.close(); out.close();
                // Reject non-PDF bytes before PdfRenderer: feeding garbage
                // to pdfium can poison its global state and native-crash
                // the NEXT valid PDF in the same pack (seen on emulator
                // 2026-12-29: corrupt item, then SIGSEGV in libpdfium
                // rendering the following good item).
                FileInputStream mf=new FileInputStream(packTmp);
                byte[] magic=new byte[4]; int mn=mf.read(magic); mf.close();
                if(mn<4||magic[0]!='%'||magic[1]!='P'||magic[2]!='D'||magic[3]!='F')
                    throw new Exception("唔係 PDF 檔（可能損壞咗）");
                book=createBook(it.title);
                if(it.subject.length()>0)
                    writeText(new File(book,"folder.txt"),it.subject);
                importPrefix="第 "+(i+1)+"/"+items.size()+" 本「"+it.title+"」：";
                int added=importPdf(packTmp,book,pd);
                importPrefix="";
                File first=new File(book,"p0001.dat");
                if(first.exists()&&first.length()==0&&bgFile(first)==null)
                    first.delete();
                // source.txt written only after success: a half-imported
                // book must never block a later retry via dedup
                writeText(new File(book,"source.txt"),it.id+"\n"+it.updated+"\n");
                new File(book,"thumb.jpg").delete();
                imported++; pages+=added;
                if(it.id.length()>0) existing.add(it.id);
                if(it.subject.length()>0) folders.add(it.subject);
            }catch(Throwable e){
                importPrefix="";
                if(book!=null) deleteRec(book); // no half books left behind
                if(importCancel||"cancelled".equals(e.getMessage())){
                    cancelled=true; break; }
                failed++;
                if(failNames.size()<5) failNames.add(it.title);
            }finally{ packTmp.delete(); }
        }
        saveFolders(new ArrayList<String>(folders));
        StringBuilder sb=new StringBuilder();
        if(cancelled) sb.append("已取消，之前完成嘅保留咗。\n");
        sb.append("匯入 ").append(imported).append(" 本（共 ")
          .append(pages).append(" 頁）");
        if(skipped>0) sb.append("\n跳過 ").append(skipped)
            .append(" 本（之前已匯入，冇覆寫你寫過嘅嘢）");
        if(failed>0){ sb.append("\n失敗 ").append(failed).append(" 本");
            if(!failNames.isEmpty()){
                sb.append("：");
                for(int i=0;i<failNames.size();i++){
                    if(i>0) sb.append("、");
                    sb.append(failNames.get(i)); }
            }
            sb.append("\n（PDF 壞／加密／太大都會失敗，其他本照匯入咗）");
        }
        android.util.Log.d("YogaPerf","pack import imported="+imported
            +" pages="+pages+" skipped="+skipped+" failed="+failed
            +" cancelled="+cancelled+" total="+items.size());
        return sb.toString();
    }
    void nameDialog(final File b){
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(26),dp(24),dp(26),dp(18));
        panel.addView(tv(b==null?"新筆記":"改名",19,C("onSurface"),true));
        BookInfo nameCached=b==null?null:bookInfoCache.get(b.getAbsolutePath());
        final EditText et=new EditText(this);
        et.setText(b==null?"":(nameCached!=null?nameCached.name:bookName(b))); et.setHint("筆記本名");
        et.setTextSize(16); et.setTextColor(C("onSurface")); et.setHintTextColor(C("onSurfaceVariant"));
        et.setBackground(round(C("surfaceContainerHigh"),12)); et.setPadding(dp(16),dp(12),dp(16),dp(12));
        LinearLayout.LayoutParams ep=lp(-1,-2); ep.setMargins(0,dp(16),0,dp(6)); panel.addView(et,ep);
        final TextView subjHint=tv("",13,C("primary"),false);
        subjHint.setPadding(dp(4),0,0,dp(12)); panel.addView(subjHint);
        final Runnable updHint=new Runnable(){public void run(){
            List<String> det=parseAllSubjects(et.getText().toString());
            BookInfo ci=b==null?null:bookInfoCache.get(b.getAbsolutePath());
            String curTag=ci!=null?ci.tag:"";
            if(b!=null&&curTag.length()>0)
                subjHint.setText("科目標籤："+curTag+"（喺卡片「⋯」可以改）");
            else if(det.size()==1)
                subjHint.setText("偵測到科目："+det.get(0)+"，會自動標籤（之後可改）");
            else if(det.size()>1)
                subjHint.setText("名稱有兩個科目，上傳時會彈窗俾你揀");
            else subjHint.setText("名入面加科目（例如 ICT／數學）會自動標籤");
        }};
        et.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s2,int a,int c,int d){}
            public void onTextChanged(CharSequence s2,int a,int c,int d){ updHint.run(); }
            public void afterTextChanged(Editable s2){} });
        updHint.run();
        final String[] selSize=new String[]{prefs.getString("defaultPageSize","A4")};
        if(b==null){
            panel.addView(tv("頁面尺寸（預設 A4）",13,C("onSurfaceVariant"),true));
            final LinearLayout sizeRow=row(); sizeRow.setPadding(0,dp(8),0,dp(14));
            final Runnable[] rebuildSize=new Runnable[1];
            rebuildSize[0]=new Runnable(){public void run(){
                sizeRow.removeAllViews();
                for(String[] r:PAGE_SIZES){
                    final String key=r[0];
                    TextView ch=chip(r[1],key.equals(selSize[0]),new View.OnClickListener(){public void onClick(View v){
                        selSize[0]=key; rebuildSize[0].run(); }});
                    LinearLayout.LayoutParams chp=lp(-2,-2); chp.setMargins(0,0,dp(8),0);
                    sizeRow.addView(ch,chp);
                }
                if(selSize[0]!=null&&selSize[0].startsWith("custom:"))
                    sizeRow.addView(chip("自訂 "+selSize[0].substring(7)+"mm",true,null));
            }};
            rebuildSize[0].run();
            panel.addView(sizeRow);
        }
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT);
        btns.addView(pillBtn("取消",0x00000000,C("primary"),new View.OnClickListener(){public void onClick(View v){ dlg.dismiss(); }}));
        btns.addView(pillBtn(b==null?"建立":"儲存",C("primary"),C("onPrimary"),new View.OnClickListener(){public void onClick(View v){
            String n=et.getText().toString().trim(); if(n.length()==0) n="未命名筆記";
            dlg.dismiss();
            final String det=parseAllSubjects(n).size()==1?parseSubjectFromName(n):null;
            final String nn=n;
            if(b==null){ homeQuery=""; prefs.edit().putString("defaultPageSize",selSize[0]).apply();
                IO_EXEC.execute(new Runnable(){public void run(){
                    final File nb=createBook(nn,selSize[0]);
                    if(det!=null) setBookSubjectTag(nb,det);
                    ui.post(new Runnable(){public void run(){ openBook(nb); }});
                }});
            } else {
                IO_EXEC.execute(new Runnable(){public void run(){
                    writeText(new File(b,"name.txt"),nn);
                    if(bookSubjectTag(b).length()==0&&det!=null) setBookSubjectTag(b,det);
                    bookInfoCache.remove(b.getAbsolutePath());
                    ui.post(new Runnable(){public void run(){ showHome(); }});
                }});
            }
        }}));
        panel.addView(btns);
        dlg.setContentView(panel);
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.width=dp(480); win.setAttributes(a); }
        dlg.show();
    }

    // ---------- 科目標籤 + 名稱解析 ----------
    // 優先次序：app 內標籤(subject.txt) > 已連結 Notion 行 > 資料夾名
    // > 名稱解析 > 記住嘅對照。標籤存 canonical 名（同 Notion Select 一致）。
    static final String[][] SUBJECT_ALIASES={
        {"ICT","ICT","資訊科技","電腦科","電腦"},
        {"Chinese","Chinese","中國語文","中文","語文"},
        {"Geography","Geography","地理"},
        {"Math","Mathematics","Maths","Math","數學"},
        {"English","English","英文","英語"},
    };
    static final String[] KNOWN_SUBJECTS={"ICT","Chinese","Geography","Math","English"};
    String bookSubjectTag(File b){
        return readText(new File(b,"subject.txt"),"").trim();
    }
    void setBookSubjectTag(File b,String subject){
        if(subject==null||subject.length()==0) new File(b,"subject.txt").delete();
        else writeText(new File(b,"subject.txt"),subject);
    }
    /** Detect subject in a notebook title, anywhere (prefix/brackets ok).
     *  Latin aliases need non-letter boundaries so "Math" in a word or
     *  random letters do not false-trigger. Returns canonical or null. */
    static String parseSubjectFromName(String name){
        if(name==null) return null;
        String lower=name.toLowerCase(Locale.US);
        String best=null; int bestPos=Integer.MAX_VALUE,bestLen=0;
        for(String[] row:SUBJECT_ALIASES){
            for(int i=1;i<row.length;i++){
                String alias=row[i];
                boolean latin=alias.charAt(0)<128;
                String hay=latin?lower:name;
                String needle=latin?alias.toLowerCase(Locale.US):alias;
                int from=0;
                while(true){
                    int pos=hay.indexOf(needle,from);
                    if(pos<0) break;
                    boolean ok=true;
                    if(latin){
                        if(pos>0&&Character.isLetter(hay.charAt(pos-1))) ok=false;
                        int end=pos+needle.length();
                        if(end<hay.length()&&Character.isLetter(hay.charAt(end))) ok=false;
                    }
                    if(ok&&(pos<bestPos||(pos==bestPos&&needle.length()>bestLen))){
                        best=row[0]; bestPos=pos; bestLen=needle.length();
                    }
                    from=pos+1;
                }
            }
        }
        return best;
    }
    /** All distinct subjects detected in a title (ambiguity check). */
    static List<String> parseAllSubjects(String name){
        List<String> out=new ArrayList<String>();
        if(name==null) return out;
        for(String subj:KNOWN_SUBJECTS){
            // test each subject alone by masking others is overkill:
            // reuse alias scan per subject
            for(String[] row:SUBJECT_ALIASES){
                if(!row[0].equals(subj)) continue;
                for(int i=1;i<row.length;i++){
                    String alias=row[i];
                    boolean latin=alias.charAt(0)<128;
                    String hay=latin?name.toLowerCase(Locale.US):name;
                    String needle=latin?alias.toLowerCase(Locale.US):alias;
                    int pos=hay.indexOf(needle);
                    while(pos>=0){
                        boolean ok=true;
                        if(latin){
                            if(pos>0&&Character.isLetter(hay.charAt(pos-1))) ok=false;
                            int end=pos+needle.length();
                            if(end<hay.length()&&Character.isLetter(hay.charAt(end))) ok=false;
                        }
                        if(ok){ if(!out.contains(subj)) out.add(subj); break; }
                        pos=hay.indexOf(needle,pos+1);
                    }
                }
            }
        }
        return out;
    }
    /** Display subject for card: tag, else linked, else folder, else parsed. */
    void subjectTagPicker(final File b){
        BookInfo ci=bookInfoCache.get(b.getAbsolutePath());
        if(ci==null&&!syncLoad){
            IO_EXEC.execute(new Runnable(){public void run(){
                scanBook(b);
                ui.post(new Runnable(){public void run(){ subjectTagPicker(b); }});
            }});
            return;
        }
        final String cur=ci!=null?ci.tag:bookSubjectTag(b);
        final String pickerName=ci!=null?ci.name:bookName(b);
        List<String[]> items=new ArrayList<String[]>();
        for(String s:KNOWN_SUBJECTS){
            String zh="";
            for(String[] row:SUBJECT_ALIASES) if(row[0].equals(s)) zh=row[row.length-1];
            items.add(new String[]{(s.equals(cur)?"✓ ":"")+s+"（"+zh+"）",
                s.equals(cur)?"而家嘅標籤":""});
        }
        items.add(new String[]{"＋ 自訂科目","自己打，同步時會開新 Select 選項"});
        if(cur.length()>0) items.add(new String[]{"清除標籤","返去用資料夾／名稱判斷"});
        notionListDialog("「"+pickerName+"」科目標籤",
            "標籤優先過資料夾同名稱，上傳 Notion 用呢科",items,
            new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                if(w<KNOWN_SUBJECTS.length){
                    final String subj=KNOWN_SUBJECTS[w];
                    IO_EXEC.execute(new Runnable(){public void run(){
                        setBookSubjectTag(b,subj); bookInfoCache.remove(b.getAbsolutePath());
                        ui.post(new Runnable(){public void run(){
                            toast("已標籤做 "+subj); showHome(); }}); }});
                }else if(w==KNOWN_SUBJECTS.length){
                    customSubjectDialog(b);
                }else{
                    IO_EXEC.execute(new Runnable(){public void run(){
                        setBookSubjectTag(b,""); bookInfoCache.remove(b.getAbsolutePath());
                        ui.post(new Runnable(){public void run(){
                            toast("已清除科目標籤"); showHome(); }}); }});
                }
            }});
    }
    void customSubjectDialog(final File b){
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(26),dp(24),dp(26),dp(18));
        panel.addView(tv("自訂科目名",19,C("onSurface"),true));
        final EditText et=new EditText(this); et.setHint("例如：Biology");
        et.setTextSize(16); et.setTextColor(C("onSurface"));
        et.setHintTextColor(C("onSurfaceVariant"));
        et.setBackground(round(C("surfaceContainerHigh"),12));
        et.setPadding(dp(16),dp(12),dp(16),dp(12));
        LinearLayout.LayoutParams ep=lp(-1,-2); ep.setMargins(0,dp(16),0,dp(18));
        panel.addView(et,ep);
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT);
        btns.addView(pillBtn("取消",0x00000000,C("primary"),
            new View.OnClickListener(){public void onClick(View v){ dlg.dismiss(); }}));
        btns.addView(pillBtn("確定",C("primary"),C("onPrimary"),
            new View.OnClickListener(){public void onClick(View v){
                String s=et.getText().toString().trim();
                if(s.length()==0){ toast("打科目名先"); return; }
                dlg.dismiss(); final String fs=s;
                IO_EXEC.execute(new Runnable(){public void run(){
                    setBookSubjectTag(b,fs); bookInfoCache.remove(b.getAbsolutePath());
                    ui.post(new Runnable(){public void run(){
                        toast("已標籤做 "+fs); showHome(); }}); }});
            }}));
        panel.addView(btns);
        dlg.setContentView(panel);
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.width=dp(480);
            win.setAttributes(a); }
        dlg.show();
    }
    // ---------- Notion 直連同步（v2.8） ----------
    // Internal integration token 由用戶喺設定貼入，只存 app 私有 prefs，
    // 唔寫 log、唔顯示原文。Integration 只分享咗 note database：
    // search 自動搵 database，按 Select（科目）分組列 note，下載 PDF
    // 入對應科目資料夾；寫完同步：匯出 PDF 上傳做額外檔案掛返同一行
    // （原檔保留，舊 YogaNotes 版取代），新筆記揀科目開新行。
    // 寫入需要 integration 開 Update + Insert content，403 會講明。
    static class NotionErr extends Exception{
        int code; NotionErr(int c,String m){ super(m); code=c; }
    }
    static class NRow{
        String id="",title="",subject="未分類";
        ArrayList<String[]> files=new ArrayList<String[]>(); // {name,url}
    }
    static String cleanNotionToken(String t){
        // pasted tokens often carry spaces/newlines; a token never contains whitespace
        return t==null?"":t.replaceAll("\\s+","");
    }
    String notionToken(){ return cleanNotionToken(prefs.getString("notionToken","")); }
    List<String> notionQueue(){
        List<String> r=new ArrayList<String>();
        String q=prefs.getString("notionQueue","");
        if(q.length()>0) for(String s:q.split(",")) if(s.trim().length()>0) r.add(s.trim());
        return r;
    }
    void notionQueueAdd(File book){
        List<String> q=notionQueue();
        if(!q.contains(book.getName())) q.add(book.getName());
        StringBuilder sb=new StringBuilder();
        for(String s:q){ if(sb.length()>0) sb.append(","); sb.append(s); }
        prefs.edit().putString("notionQueue",sb.toString()).apply();
    }
    void notionQueueRemove(File book){
        List<String> q=notionQueue(); q.remove(book.getName());
        StringBuilder sb=new StringBuilder();
        for(String s:q){ if(sb.length()>0) sb.append(","); sb.append(s); }
        prefs.edit().putString("notionQueue",sb.toString()).apply();
    }
    /** notion.txt: line1 page id (may be empty), line2 subject, line3 file name */
    String[] notionLink(File book){
        String[] r={"","",""};
        try{ BufferedReader br=new BufferedReader(new InputStreamReader(
                new FileInputStream(new File(book,"notion.txt")),"UTF-8"));
            String l; int i=0;
            while((l=br.readLine())!=null&&i<3) r[i++]=l.trim();
            br.close();
        }catch(Exception e){}
        if(r[0].length()==0){ // batch-pack books carry the page id in source.txt
            String src=readText(new File(book,"source.txt"),"").trim();
            if(src.matches("[0-9a-fA-F-]{32,36}")) r[0]=src;
        }
        if(r[1].length()==0) r[1]=bookFolder(book);
        return r;
    }
    void saveNotionLink(File book,String pageId,String subject,String fileName){
        writeText(new File(book,"notion.txt"),
            (pageId==null?"":pageId)+"\n"+(subject==null?"":subject)+"\n"
            +(fileName==null?"":fileName)+"\n");
        if(pageId!=null&&pageId.length()>0)
            writeText(new File(book,"source.txt"),pageId+"\n");
    }
    String notionLinkLabel(File book){
        if(book==null) return "";
        String[] l=notionLink(book);
        if(l[0].length()>0) return l[1].length()>0?("（"+l[1]+"）"):"（已連結）";
        return l[1].length()>0?("（新行："+l[1]+"）"):"";
    }
    JSONObject notionReq(String method,String path,JSONObject body) throws Exception{
        return notionReq(method,path,body,"2025-09-03");
    }
    JSONObject notionReq(String method,String path,JSONObject body,String version) throws Exception{
        HttpURLConnection con=(HttpURLConnection)new URL("https://api.notion.com"+path).openConnection();
        con.setConnectTimeout(15000); con.setReadTimeout(60000);
        con.setRequestMethod(method);
        con.setRequestProperty("Authorization","Bearer "+notionToken());
        con.setRequestProperty("Notion-Version",version);
        con.setRequestProperty("Content-Type","application/json");
        if(body!=null){ con.setDoOutput(true);
            OutputStream os=con.getOutputStream();
            os.write(body.toString().getBytes("UTF-8")); os.close(); }
        int code=con.getResponseCode();
        InputStream in=code>=400?con.getErrorStream():con.getInputStream();
        StringBuilder sb=new StringBuilder();
        if(in!=null){ BufferedReader br=new BufferedReader(new InputStreamReader(in,"UTF-8"));
            String l; while((l=br.readLine())!=null) sb.append(l); br.close(); }
        if(code>=400){
            String msg="";
            try{ msg=new JSONObject(sb.toString()).optString("message",""); }catch(Exception e){}
            throw new NotionErr(code,msg);
        }
        return sb.length()==0?new JSONObject():new JSONObject(sb.toString());
    }
    String notionErrText(Throwable e,boolean writing){
        if(e instanceof NotionErr){
            int c=((NotionErr)e).code; String m=e.getMessage();
            if(c==401) return "Notion token 唔啱或者已失效。去設定重新貼過 integration token。";
            if(c==403&&writing) return "Notion 唔俾寫入：integration 而家應該只有 Read content。去 Notion 嘅 integration 設定開埋 Update content 同 Insert content，再同步多次。";
            if(c==403) return "Notion 唔俾讀：確認 note database 已分享俾 YogaNotes integration（database 右上角「...」→ Connections）。";
            if(c==404&&m!=null&&m.startsWith("EMPTY_SEARCH"))
                return "Notion 連接到（token 有效），但搜尋結果係空：integration 未分享到任何頁面或者 database。去 note database 右上角「...」→ Connections，加返 YogaNotes integration，再試。";
            if(c==404&&m!=null&&m.startsWith("NO_DATABASE"))
                return "Notion 連接到，搜尋到內容，但入面冇 database。確認分享俾 integration 嘅係 note database 本身（database 右上角「...」→ Connections），唔係普通頁面。";
            if(c==404&&m!=null&&m.startsWith("NO_DATA_SOURCE"))
                return "Notion 連接到，但搵唔到有 Name／Select／Tags／Files & media 欄位嘅 note 資料表。確認分享俾 YogaNotes integration 嘅係 note database。";
            if(c==404) return "搵唔到嗰個 database／行，可能未分享俾 integration，或者已被刪除。";
            if(c==429) return "Notion 限流，稍等一陣再試。";
            if(m!=null&&m.toLowerCase().contains("free plan"))
                return "Notion 免費版上傳上限 5MB。YogaNotes 已將成份 PDF 壓縮到上限以下（唔拆份），仍然失敗請再試一次。";
            return "Notion 回覆錯誤（"+c+"）"+(m!=null&&m.length()>0?"："+m:"");
        }
        if(e instanceof java.net.UnknownHostException||e instanceof java.net.ConnectException
           ||e instanceof java.net.SocketTimeoutException)
            return "連唔到 Notion（冇網絡？）。";
        String m=e.getMessage();
        return m!=null&&m.length()>0?m:"出咗問題，再試一次。";
    }
    static String notionTitle(JSONObject o){
        if(o==null) return "";
        String title=o.optString("name","");
        JSONArray t=o.optJSONArray("title");
        if(t!=null){ StringBuilder sb=new StringBuilder();
            for(int j=0;j<t.length();j++){
                JSONObject x=t.optJSONObject(j);
                if(x!=null) sb.append(x.optString("plain_text","")); }
            if(sb.length()>0) title=sb.toString(); }
        return title;
    }
    /** Schema score for the note table: Name(title) Select(select)
     *  Tags(multi_select) Files & media(files). 4 = exact note table. */
    static int notionSchemaScore(JSONObject ds){
        JSONObject props=ds==null?null:ds.optJSONObject("properties");
        if(props==null) return 0;
        int score=0;
        String[][] want={{"Name","title"},{"Select","select"},
            {"Tags","multi_select"},{"Files & media","files"}};
        for(String[] w:want){
            JSONObject prop=props.optJSONObject(w[0]);
            if(prop!=null&&w[1].equals(prop.optString("type",""))) score++;
        }
        return score;
    }
    /** Candidates from unfiltered 2025-09-03 search.
     *  Returns {dataSourceIds..., "", databaseIds...} not used; see maps.
     *  Fills dsCount/dbCount (page-parent frequency) and titles. */
    static void collectNotionCandidates(JSONArray res,
            LinkedHashMap<String,Integer> dsCount,
            LinkedHashMap<String,Integer> dbCount,
            LinkedHashMap<String,String> titles,
            LinkedHashMap<String,String> dsParentDb){
        if(res==null) return;
        for(int i=0;i<res.length();i++){
            JSONObject o=res.optJSONObject(i); if(o==null) continue;
            String type=o.optString("object","");
            String id=o.optString("id","");
            if(type.equals("data_source")&&id.length()>0){
                if(!dsCount.containsKey(id)) dsCount.put(id,0);
                String t=notionTitle(o);
                if(t.length()>0) titles.put(id,t);
                JSONObject parent=o.optJSONObject("parent");
                if(parent!=null){
                    String db=parent.optString("database_id","");
                    if(db.length()>0){ dsParentDb.put(id,db);
                        if(!dbCount.containsKey(db)) dbCount.put(db,0); }
                }
            }else if(type.equals("database")&&id.length()>0){
                if(!dbCount.containsKey(id)) dbCount.put(id,0);
                String t=notionTitle(o);
                if(t.length()>0) titles.put(id,t);
                JSONArray sources=o.optJSONArray("data_sources");
                if(sources!=null) for(int j=0;j<sources.length();j++){
                    JSONObject ds=sources.optJSONObject(j); if(ds==null) continue;
                    String dsId=ds.optString("id","");
                    if(dsId.length()==0) continue;
                    if(!dsCount.containsKey(dsId)) dsCount.put(dsId,0);
                    dsParentDb.put(dsId,id);
                    String dt=notionTitle(ds);
                    if(dt.length()>0) titles.put(dsId,dt);
                }
            }else if(type.equals("page")){
                JSONObject parent=o.optJSONObject("parent");
                if(parent==null) continue;
                String ds=parent.optString("data_source_id","");
                String db=parent.optString("database_id","");
                if(ds.length()>0){
                    Integer n=dsCount.get(ds);
                    dsCount.put(ds,n==null?1:n+1);
                    if(db.length()>0) dsParentDb.put(ds,db);
                }else if(db.length()>0){
                    Integer n=dbCount.get(db);
                    dbCount.put(db,n==null?1:n+1);
                }
            }
        }
    }
    static List<String> sortedByCountDesc(LinkedHashMap<String,Integer> m){
        List<String> ids=new ArrayList<String>(m.keySet());
        Collections.sort(ids,new Comparator<String>(){
            public int compare(String a,String b){
                return m.get(b)-m.get(a); }});
        return ids;
    }
    void clearNotionCache(){
        prefs.edit().remove("notionDbId").remove("notionDbTitle")
            .remove("notionDataSourceId").remove("notionDataSourceTitle").apply();
    }
    /** Discover note data source (API 2025-09-03).
     *  A database is a container with multiple data_sources; query/schema/
     *  create-page need the data_source_id whose schema is the note table. */
    String notionDataSourceId() throws Exception{
        String cached=prefs.getString("notionDataSourceId","");
        if(cached.length()>0) return cached;
        JSONArray all=new JSONArray();
        String cursor=null;
        for(int guard=0;guard<5;guard++){
            JSONObject body=new JSONObject();
            body.put("page_size",100);
            if(cursor!=null) body.put("start_cursor",cursor);
            JSONObject r=notionReq("POST","/v1/search",body,"2025-09-03");
            JSONArray res=r.optJSONArray("results");
            if(res!=null) for(int i=0;i<res.length();i++) all.put(res.getJSONObject(i));
            if(!r.optBoolean("has_more",false)) break;
            cursor=r.optString("next_cursor",null);
            if(cursor==null||cursor.length()==0) break;
        }
        if(all.length()==0)
            throw new NotionErr(404,"EMPTY_SEARCH: integration 未分享到任何內容");
        LinkedHashMap<String,Integer> dsCount=new LinkedHashMap<String,Integer>();
        LinkedHashMap<String,Integer> dbCount=new LinkedHashMap<String,Integer>();
        LinkedHashMap<String,String> titles=new LinkedHashMap<String,String>();
        LinkedHashMap<String,String> dsParentDb=new LinkedHashMap<String,String>();
        collectNotionCandidates(all,dsCount,dbCount,titles,dsParentDb);
        // Expand every candidate database into its data_sources.
        for(String dbId:sortedByCountDesc(dbCount)){
            try{
                JSONObject db=notionReq("GET","/v1/databases/"+dbId,null,"2025-09-03");
                String t=notionTitle(db);
                if(t.length()>0) titles.put(dbId,t);
                JSONArray sources=db.optJSONArray("data_sources");
                if(sources!=null) for(int j=0;j<sources.length();j++){
                    JSONObject ds=sources.optJSONObject(j); if(ds==null) continue;
                    String dsId=ds.optString("id","");
                    if(dsId.length()==0) continue;
                    if(!dsCount.containsKey(dsId)) dsCount.put(dsId,0);
                    dsParentDb.put(dsId,dbId);
                    String dt=notionTitle(ds);
                    if(dt.length()>0) titles.put(dsId,dt);
                }
            }catch(NotionErr e){
                if(e.code==401||e.code==403) throw e;
                // a stale/other database must not hide the note table
            }
        }
        if(dsCount.isEmpty())
            throw new NotionErr(404,"NO_DATABASE: 搜尋到 "+all.length()+" 項但冇 database");
        String best=""; int bestScore=-1; String bestTitle="";
        for(String dsId:sortedByCountDesc(dsCount)){
            JSONObject ds;
            try{ ds=notionReq("GET","/v1/data_sources/"+dsId,null,"2025-09-03"); }
            catch(NotionErr e){
                if(e.code==401||e.code==403) throw e;
                continue;
            }
            int score=notionSchemaScore(ds);
            String t=notionTitle(ds);
            if(t.length()==0) t=titles.get(dsId)==null?"":titles.get(dsId);
            if(score>bestScore){ bestScore=score; best=dsId; bestTitle=t; }
            if(score>=4) break;
        }
        if(best.length()==0||bestScore<4)
            throw new NotionErr(404,"NO_DATA_SOURCE: 冇啱欄位嘅資料表");
        String dbId=dsParentDb.get(best);
        String dbTitle=dbId==null?"":titles.get(dbId);
        if(dbTitle==null||dbTitle.length()==0) dbTitle=bestTitle;
        prefs.edit().putString("notionDataSourceId",best)
            .putString("notionDataSourceTitle",bestTitle)
            .putString("notionDbId",dbId==null?"":dbId)
            .putString("notionDbTitle",dbTitle).apply();
        return best;
    }
    List<NRow> notionFetchRows() throws Exception{
        String dsId=notionDataSourceId();
        List<NRow> rows=new ArrayList<NRow>();
        String cursor=null;
        for(int guard=0;guard<20;guard++){
            JSONObject body=new JSONObject(); body.put("page_size",100);
            if(cursor!=null) body.put("start_cursor",cursor);
            JSONObject r;
            try{ r=notionReq("POST","/v1/data_sources/"+dsId+"/query",body,"2025-09-03"); }
            catch(NotionErr e){
                if((e.code==404||e.code==400)&&cursor==null){ // stale cached id: rediscover once
                    clearNotionCache();
                    dsId=notionDataSourceId();
                    r=notionReq("POST","/v1/data_sources/"+dsId+"/query",body,"2025-09-03");
                } else throw e;
            }
            JSONArray res=r.optJSONArray("results");
            if(res!=null) for(int i=0;i<res.length();i++){
                JSONObject pg=res.getJSONObject(i);
                NRow row=new NRow(); row.id=pg.optString("id","");
                JSONObject props=pg.optJSONObject("properties");
                if(props!=null){
                    JSONObject name=props.optJSONObject("Name");
                    if(name!=null){ JSONArray tt=name.optJSONArray("title");
                        if(tt!=null) for(int j=0;j<tt.length();j++)
                            row.title+=tt.getJSONObject(j).optString("plain_text",""); }
                    JSONObject sel=props.optJSONObject("Select");
                    if(sel!=null){ JSONObject so=sel.optJSONObject("select");
                        if(so!=null&&so.optString("name","").length()>0)
                            row.subject=so.optString("name"); }
                    JSONObject fm=props.optJSONObject("Files & media");
                    if(fm!=null){ JSONArray fs=fm.optJSONArray("files");
                        if(fs!=null) for(int j=0;j<fs.length();j++){
                            JSONObject f=fs.getJSONObject(j);
                            String url="";
                            JSONObject fo=f.optJSONObject("file");
                            JSONObject eo=f.optJSONObject("external");
                            if(fo!=null) url=fo.optString("url","");
                            else if(eo!=null) url=eo.optString("url","");
                            if(url.length()>0)
                                row.files.add(new String[]{f.optString("name","檔案"),url});
                        } }
                }
                if(row.title.length()==0) row.title="（未命名）";
                rows.add(row);
            }
            if(!r.optBoolean("has_more",false)) break;
            cursor=r.optString("next_cursor",null);
            if(cursor==null||cursor.length()==0) break;
        }
        return rows;
    }
    View notionSettingsCard(final boolean fromEditor){
        LinearLayout card=col(); card.setBackground(round(C("surfaceContainer"),24));
        card.setPadding(dp(20),dp(16),dp(20),dp(16));
        LinearLayout.LayoutParams cp=lp(-1,-2); cp.setMargins(0,dp(6),0,dp(6));
        card.setLayoutParams(cp);
        card.addView(tv("Notion 同步",16,C("onSurface"),true));
        boolean has=notionToken().length()>0;
        String dbTitle=prefs.getString("notionDbTitle","");
        card.addView(tv(has?("已儲存 token（••••）"
                +(dbTitle.length()>0?"，database："+dbTitle:"")
                +"。token 只存喺呢部機 app 私有空間，唔會顯示原文。")
            :"貼上 YogaNotes integration 嘅 token，之後主頁「Notion 筆記」可以按科目下載 note，寫完同步返去對應科目。同步寫入要 integration 開 Update + Insert content。同步先會壓縮：先生成全質 PDF，超過 Notion 免費版 5MB 先將成份壓到 4.5–4.9MB（唔拆份、唔整幼筆跡；先向量簡化，唔夠先降解像度）。平時匯出永遠唔壓縮。",
            13,C("onSurfaceVariant"),false));
        final EditText et=new EditText(this); et.setSingleLine(true);
        et.setHint(has?"貼新 token 取代舊嘅":"ntn_… / secret_…");
        et.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        et.setTextSize(14); et.setTextColor(C("onSurface"));
        et.setHintTextColor(C("onSurfaceVariant"));
        et.setBackground(round(C("surfaceContainerHigh"),12));
        et.setPadding(dp(14),dp(10),dp(14),dp(10));
        LinearLayout.LayoutParams ep=lp(-1,-2); ep.setMargins(0,dp(12),0,dp(12));
        card.addView(et,ep);
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT);
        if(has) btns.addView(pillBtn("清除 token",0x00000000,0xFFD9261C,
            new View.OnClickListener(){public void onClick(View v){
                prefs.edit().remove("notionToken").apply();
                clearNotionCache();
                toast("已清除 Notion token"); showSettings(fromEditor); }}));
        btns.addView(pillBtn("儲存並測試連接",C("primary"),C("onPrimary"),
            new View.OnClickListener(){public void onClick(View v){
                String t=cleanNotionToken(et.getText().toString());
                if(t.length()>0) prefs.edit().putString("notionToken",t).apply();
                clearNotionCache();
                et.setText("");
                if(notionToken().length()==0){ toast("未貼 token"); return; }
                notionTest(fromEditor);
            }}));
        card.addView(btns);
        return card;
    }
    void notionTest(final boolean fromEditor){
        final ProgressDialog pd=new ProgressDialog(this);
        pd.setTitle("Notion"); pd.setMessage("測試連接緊…"); pd.setCancelable(false); pd.show();
        new Thread(new Runnable(){public void run(){
            try{
                List<NRow> rows=notionFetchRows();
                LinkedHashSet<String> subs=new LinkedHashSet<String>();
                int pdfs=0; for(NRow r:rows){ subs.add(r.subject); pdfs+=r.files.size(); }
                final String msg="連接到「"+prefs.getString("notionDbTitle","note database")
                    +"」："+rows.size()+" 行、"+subs.size()+" 科（"
                    +joinComma(new ArrayList<String>(subs))+"）、"+pdfs+" 份檔案。";
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    confirmDialog("Notion 連接成功",msg,"知喇",new Runnable(){public void run(){
                        showSettings(fromEditor); }}); }});
            }catch(final Throwable e){
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    confirmDialog("Notion 連接失敗",notionErrText(e,false),"知喇",
                        new Runnable(){public void run(){}}); }});
            }
        }}).start();
    }
    String joinComma(List<String> xs){
        StringBuilder sb=new StringBuilder();
        for(String x:xs){ if(sb.length()>0) sb.append("、"); sb.append(x); }
        return sb.toString();
    }
    /** Generic scrollable list dialog: rows of {title, subtitle}. */
    void notionListDialog(String title,String subtitle,List<String[]> rows,
                          final DialogInterface.OnClickListener l){
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(24),dp(20),dp(24),dp(16));
        panel.addView(tv(title,19,C("onSurface"),true));
        if(subtitle!=null&&subtitle.length()>0){
            TextView st=tv(subtitle,13,C("onSurfaceVariant"),false);
            st.setPadding(0,dp(4),0,dp(8)); panel.addView(st); }
        ScrollView sv=new ScrollView(this);
        LinearLayout list=col();
        for(int i=0;i<rows.size();i++){
            final int idx=i;
            LinearLayout cell=row();
            cell.setBackground(ripple(C("surface"),18));
            cell.setPadding(dp(14),dp(12),dp(16),dp(12));
            LinearLayout.LayoutParams cp=lp(-1,-2); cp.setMargins(0,dp(4),0,dp(4));
            cell.setLayoutParams(cp);
            FrameLayout nic=new FrameLayout(this);
            nic.setBackground(round(C("primaryContainer"),22));
            nic.addView(new IconView("book",C("onPrimaryContainer")),
                new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER));
            LinearLayout.LayoutParams nicp=lp(dp(44),dp(44)); nicp.setMargins(0,0,dp(14),0);
            cell.addView(nic,nicp);
            LinearLayout ntexts=col();
            ntexts.addView(tv(rows.get(i)[0],16,C("onSurface"),true));
            if(rows.get(i).length>1&&rows.get(i)[1].length()>0)
                ntexts.addView(tv(rows.get(i)[1],13,C("onSurfaceVariant"),false));
            cell.addView(ntexts,lpw(1));
            cell.addView(new IconView("chevR",C("outline")),lp(dp(22),dp(22)));
            cell.setOnClickListener(new View.OnClickListener(){
                public void onClick(View v){ dlg.dismiss(); l.onClick(dlg,idx); }});
            cell.setClickable(true);
            list.addView(cell);
        }
        sv.addView(list);
        panel.addView(sv,new LinearLayout.LayoutParams(-1,dp(520)));
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT); btns.setPadding(0,dp(10),0,0);
        btns.addView(pillBtn("關閉",C("primary"),C("onPrimary"),
            new View.OnClickListener(){public void onClick(View v){ dlg.dismiss(); }}));
        panel.addView(btns);
        dlg.setContentView(panel);
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.width=dp(720);
            win.setAttributes(a); }
        dlg.show();
    }
    void notionBrowse(){
        if(notionToken().length()==0){
            confirmDialog("未連 Notion","去設定貼上 YogaNotes integration token 先，之後就可以按科目下載 note、寫完同步返去。",
                "去設定",new Runnable(){public void run(){ showSettings(false); }});
            return;
        }
        final ProgressDialog pd=new ProgressDialog(this);
        pd.setTitle("Notion 筆記"); pd.setMessage("讀緊科目同 note…");
        pd.setCancelable(true); pd.show();
        new Thread(new Runnable(){public void run(){
            try{
                final List<NRow> rows=notionFetchRows();
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    notionSubjectsDialog(rows); }});
            }catch(final Throwable e){
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    confirmDialog("讀唔到 Notion",notionErrText(e,false),"知喇",
                        new Runnable(){public void run(){}}); }});
            }
        }}).start();
    }
    void notionSubjectsDialog(final List<NRow> rows){
        final LinkedHashMap<String,List<NRow>> bySub=new LinkedHashMap<String,List<NRow>>();
        for(NRow r:rows){
            List<NRow> l=bySub.get(r.subject);
            if(l==null){ l=new ArrayList<NRow>(); bySub.put(r.subject,l); }
            l.add(r);
        }
        final List<String> subs=new ArrayList<String>(bySub.keySet());
        List<String[]> items=new ArrayList<String[]>();
        for(String s:subs){
            int pdfs=0; for(NRow r:bySub.get(s)) pdfs+=r.files.size();
            items.add(new String[]{s,bySub.get(s).size()+" 份 note · "+pdfs+" 份檔案"});
        }
        final int qn=notionQueue().size();
        if(qn>0) items.add(new String[]{"待同步（"+qn+" 本）","之前同步失敗／冇網絡，撳嚟再試"});
        notionListDialog("Notion 筆記",
            prefs.getString("notionDbTitle","")+" · 揀科目",items,
            new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                if(qn>0&&w==subs.size()){ notionRetryQueue(); return; }
                notionNotesDialog(subs.get(w),bySub.get(subs.get(w)),rows);
            }});
    }
    void notionNotesDialog(final String subject,final List<NRow> notes,final List<NRow> all){
        List<String[]> items=new ArrayList<String[]>();
        for(NRow r:notes){
            StringBuilder sb=new StringBuilder();
            for(String[] f:r.files){ if(sb.length()>0) sb.append("、"); sb.append(f[0]); }
            items.add(new String[]{r.title,
                r.files.isEmpty()?"冇檔案":sb.toString()});
        }
        items.add(new String[]{"＋ 新筆記同步去「"+subject+"」","開一本新筆記，寫完同步會喺 Notion 呢科開新行"});
        notionListDialog(subject,"撳一份 note 下載落嚟寫（已下載嘅會直接開返）",items,
            new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                if(w==notes.size()){
                    IO_EXEC.execute(new Runnable(){public void run(){
                        final File b=createBook(subject+" 新筆記");
                        writeText(new File(b,"folder.txt"),subject);
                        ensureFolder(subject);
                        saveNotionLink(b,"",subject,"");
                        ui.post(new Runnable(){public void run(){
                            openBook(b);
                            toast("寫完撳「⋯ → 同步去 Notion」，會喺「"+subject+"」開新行");
                        }});
                    }});
                    return;
                }
                notionDownload(notes.get(w));
            }});
    }
    void ensureFolder(String f){
        List<String> fs=listFolders();
        if(!fs.contains(f)){ fs.add(f); saveFolders(fs); }
    }
    void notionDownload(final NRow row){
        // already on device? scan on IO_EXEC, never overwrite ink
        IO_EXEC.execute(new Runnable(){public void run(){
            File existing=null;
            for(File b:listBooks()){
                String[] l=notionLink(b);
                if(row.id.length()>0&&row.id.equals(l[0])){
                    if(l[1].length()==0) saveNotionLink(b,row.id,row.subject,
                        row.files.isEmpty()?"":row.files.get(0)[0]);
                    existing=b; break;
                }
            }
            final File ex=existing;
            ui.post(new Runnable(){public void run(){
                if(ex!=null){
                    toast("呢份已經下載咗，直接開返（唔會覆寫你寫咗嘅嘢）");
                    openBook(ex);
                } else notionDownloadFresh(row);
            }});
        }});
    }
    void notionDownloadFresh(final NRow row){
        if(row.files.isEmpty()){ toast("呢行冇檔案，下載唔到"); return; }
        // pick the PDF (first .pdf, else first file)
        String[] pick=row.files.get(0);
        for(String[] f:row.files) if(f[0].toLowerCase().endsWith(".pdf")){ pick=f; break; }
        final String[] fpick=pick;
        final ProgressDialog pd=new ProgressDialog(this);
        pd.setTitle("下載緊"); pd.setMessage(row.subject+" · "+fpick[0]);
        pd.setCancelable(true); importCancel=false;
        pd.setOnCancelListener(new DialogInterface.OnCancelListener(){
            public void onCancel(DialogInterface d){ importCancel=true; }});
        pd.show();
        new Thread(new Runnable(){public void run(){
            File book=null;
            try{
                File tmp=new File(getCacheDir(),"notion-dl.tmp");
                HttpURLConnection con=(HttpURLConnection)new URL(fpick[1]).openConnection();
                con.setConnectTimeout(15000); con.setReadTimeout(120000);
                con.setInstanceFollowRedirects(true);
                if(con.getResponseCode()>=400)
                    throw new Exception("下載連結失效（Notion 連結會過期），返去再撳一次下載。");
                InputStream in=con.getInputStream();
                FileOutputStream out=new FileOutputStream(tmp);
                byte[] buf=new byte[65536]; int r; long done=0;
                int total=con.getContentLength();
                while((r=in.read(buf))>0){
                    if(importCancel){ out.close(); in.close();
                        throw new Exception("cancelled"); }
                    out.write(buf,0,r); done+=r;
                    if(total>0) progress(pd,"下載緊 "+fpick[0]+"（"+(done*100/total)+"%）");
                }
                out.close(); in.close();
                byte[] magic=new byte[4];
                FileInputStream mf=new FileInputStream(tmp);
                int mn=mf.read(magic); mf.close();
                boolean isPdf=mn>=4&&magic[0]=='%'&&magic[1]=='P'&&magic[2]=='D'&&magic[3]=='F';
                if(!isPdf) throw new Exception("下載返嚟唔係 PDF（"+fpick[0]+"），暫時只支援 PDF note。");
                book=createBook(row.title);
                writeText(new File(book,"folder.txt"),row.subject);
                ensureFolder(row.subject);
                int added=importPdf(tmp,book,pd);
                File first=new File(book,"p0001.dat");
                if(first.exists()&&first.length()==0&&bgFile(first)==null) first.delete();
                saveNotionLink(book,row.id,row.subject,fpick[0]);
                new File(book,"thumb.jpg").delete();
                tmp.delete();
                final File fb=book; final int fa=added;
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    toast("已下載「"+row.title+"」（"+fa+" 頁）入「"+row.subject
                        +"」，寫完撳「⋯ → 同步去 Notion」");
                    openBook(fb); }});
            }catch(final Throwable e){
                if(book!=null) deleteRec(book);
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    if(importCancel||"cancelled".equals(e.getMessage())){
                        toast("下載已取消"); return; }
                    confirmDialog("下載失敗",notionErrText(e,false),"知喇",
                        new Runnable(){public void run(){}}); }});
            }
        }}).start();
    }
    /** Upload one PDF via File Upload API, return file_upload id. */
    String notionUploadPdf(File pdf,String fileName,ProgressDialog pd) throws Exception{
        JSONObject create=new JSONObject();
        create.put("mode","single_part");
        create.put("filename",fileName);
        create.put("content_type","application/pdf");
        JSONObject up=notionReq("POST","/v1/file_uploads",create,"2025-09-03");
        String upId=up.optString("id","");
        if(upId.length()==0) throw new Exception("Notion 冇俾上傳編號，再試一次。");
        if(pd!=null) progress(pd,"上傳緊去 Notion（"+fmtSize(pdf.length())+"）…");
        String boundary="----YogaNotes"+System.currentTimeMillis();
        HttpURLConnection con=(HttpURLConnection)new URL(
            "https://api.notion.com/v1/file_uploads/"+upId+"/send").openConnection();
        con.setConnectTimeout(15000); con.setReadTimeout(180000);
        con.setRequestMethod("POST"); con.setDoOutput(true);
        con.setRequestProperty("Authorization","Bearer "+notionToken());
        con.setRequestProperty("Notion-Version","2025-09-03");
        con.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);
        OutputStream os=new BufferedOutputStream(con.getOutputStream());
        String head="--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
            +fileName.replace("\"","")+"\"\r\nContent-Type: application/pdf\r\n\r\n";
        os.write(head.getBytes("UTF-8"));
        FileInputStream in=new FileInputStream(pdf);
        byte[] buf=new byte[65536]; int r;
        while((r=in.read(buf))>0) os.write(buf,0,r);
        in.close();
        os.write(("\r\n--"+boundary+"--\r\n").getBytes("UTF-8"));
        os.close();
        int code=con.getResponseCode();
        if(code>=400){
            String msg="";
            try{ InputStream ein=con.getErrorStream();
                if(ein!=null){ BufferedReader br=new BufferedReader(
                    new InputStreamReader(ein,"UTF-8"));
                    StringBuilder sb=new StringBuilder(); String l;
                    while((l=br.readLine())!=null) sb.append(l);
                    msg=new JSONObject(sb.toString()).optString("message",""); }
            }catch(Exception e){}
            throw new NotionErr(code,msg);
        }
        return upId;
    }
    /** Sync one notebook: export PDF, upload, attach to its row (or new row). */
    /** Blocking sync of one notebook to a subject. Returns page id.
     *  Existing linked row: update Name/Select/Tags(+ENote, keep others)/
     *  Files (keep originals, replace previous YogaNotes file).
     *  Unlinked: create new row with Name/Select/Tags[ENote]/Files. */
    String syncBookBlocking(File book,String subject,ProgressDialog pd,String prefix) throws Exception{
        return syncBookBlocking(book,subject,pd,prefix,-1);
    }
    /** pageOnly>=0: page-level re-sync, replace only base-pN-YogaNotes.pdf */
    String syncBookBlocking(File book,String subject,ProgressDialog pd,String prefix,int pageOnly) throws Exception{
        awaitSaveBarrierBg(); // exported PDF includes the latest ink
        String[] link=notionLink(book);
        String base=bookName(book).replaceAll("[\\\\/:*?\"<>|]","_");
        String fileName=pageOnly>=0?base+"-p"+(pageOnly+1)+"-YogaNotes.pdf":base+"-YogaNotes.pdf";
        File dir=new File(getCacheDir(),"notion-sync"); dir.mkdirs();
        File pdf=new File(dir,fileName);
        if(pdf.exists()) pdf.delete();
        if(pd!=null) progress(pd,prefix+"匯出 PDF 緊…");
        List<File> snapPages=listPages(book);
        if(pageOnly>=0){
            if(pageOnly>=snapPages.size()) throw new Exception("頁面唔存在");
            snapPages=new ArrayList<File>(snapPages.subList(pageOnly,pageOnly+1));
        }
        int snapPaper=paperSpec(book)[0];
        CanvasView keepCanvas=canvas;
        if(canvas==null){ canvas=new CanvasView(MainActivity.this);
            canvas.paper=snapPaper; }
        // Notion free plan: 5MB/file. Compression happens ONLY here,
        // never in normal export. Generate the full-quality PDF first;
        // only if it exceeds the limit, compress the WHOLE pdf (never
        // split) aiming to land in 4.5-4.9MB at the best quality that
        // fits: vector simplification + photo downscale first (ink
        // stays vector-sharp, no stroke thinning), raster dpi last.
        final long NOTION_LIMIT=4900000L; // safely under 5MB
        final long NOTION_FLOOR=4500000L; // don't over-compress below this
        List<File> partFiles=new ArrayList<File>();
        List<String> partNames=new ArrayList<String>();
        try{
            exportPdf(pdf,pd,snapPages,snapPaper); // full quality, no compression
            if(exportCancel) throw new Exception("cancelled");
            if(pdf.length()>NOTION_LIMIT){
                if(pd!=null) progress(pd,prefix+"PDF "+fmtSize(pdf.length())
                    +" 超過 Notion 5MB，成份壓縮緊（唔拆份、保質優先）…");
                float[][] vecSteps={{0.5f,2400},{0.75f,2000},{1.0f,1800},
                    {1.4f,1600},{1.9f,1400},{2.5f,1200}};
                float prevEps=0; int prevBg=0;
                for(float[] step:vecSteps){
                    exportPdf(pdf,pd,snapPages,snapPaper,0,step[0],(int)step[1],true);
                    if(exportCancel) throw new Exception("cancelled");
                    if(pdf.length()<=NOTION_LIMIT){
                        // landed far under the floor: refine once between
                        // the previous (too big) and this step to reclaim
                        // quality into the 4.5-4.9MB band
                        if(pdf.length()<NOTION_FLOOR&&prevEps>0){
                            File probe=new File(dir,"probe.pdf");
                            float midEps=(prevEps+step[0])/2f;
                            int midBg=(prevBg+(int)step[1])/2;
                            exportPdf(probe,pd,snapPages,snapPaper,0,midEps,midBg,true);
                            if(exportCancel) throw new Exception("cancelled");
                            if(probe.length()<=NOTION_LIMIT
                                &&probe.length()>pdf.length()){
                                pdf.delete(); probe.renameTo(pdf);
                            }else probe.delete();
                        }
                        break;
                    }
                    prevEps=step[0]; prevBg=(int)step[1];
                }
            }
            if(pdf.length()>NOTION_LIMIT){
                // raster whole book at the highest dpi that fits, aiming
                // mid-band (~4.7MB) instead of shrinking as far as possible
                final long TARGET=4700000L;
                int dpi=220;
                exportPdf(pdf,pd,snapPages,snapPaper,dpi,0,0,true);
                if(exportCancel) throw new Exception("cancelled");
                for(int tries=0;pdf.length()>NOTION_LIMIT&&tries<6;tries++){
                    double ratio=Math.sqrt((double)TARGET/pdf.length());
                    int next=Math.max(30,(int)Math.floor(dpi*ratio*0.98));
                    if(next>=dpi) next=dpi-10;
                    dpi=next;
                    if(pd!=null) progress(pd,prefix+"成份壓縮緊（"+dpi+"dpi，唔拆份）…");
                    exportPdf(pdf,pd,snapPages,snapPaper,dpi,0,0,true);
                    if(exportCancel) throw new Exception("cancelled");
                }
                // reclaim quality if we undershot below the floor
                if(pdf.length()<NOTION_FLOOR&&dpi<240){
                    int up=Math.min(240,(int)Math.floor(dpi*
                        Math.sqrt((double)TARGET/Math.max(1,pdf.length()))*0.97));
                    if(up>dpi+8){
                        File probe=new File(dir,"probe.pdf");
                        exportPdf(probe,pd,snapPages,snapPaper,up,0,0,true);
                        if(exportCancel) throw new Exception("cancelled");
                        if(probe.length()<=NOTION_LIMIT
                            &&probe.length()>pdf.length()){
                            pdf.delete(); probe.renameTo(pdf);
                        }else probe.delete();
                    }
                }
            }
            partFiles.add(pdf); partNames.add(fileName);
        }finally{ if(keepCanvas==null){ canvas.dispose(); canvas=null; } }
        if(exportCancel) throw new Exception("cancelled");
        JSONArray fileObjs=new JSONArray();
        for(int k=0;k<partFiles.size();k++){
            File pf2=partFiles.get(k); String fn=partNames.get(k);
            if(pd!=null) progress(pd,prefix+"上傳緊去 Notion（成份 "
                +fmtSize(pf2.length())+"）…");
            String upId=notionUploadPdf(pf2,fn,pd);
            JSONObject fo=new JSONObject();
            fo.put("name",fn); fo.put("type","file_upload");
            fo.put("file_upload",new JSONObject().put("id",upId));
            fileObjs.put(fo);
        }
        if(pd!=null) progress(pd,prefix+"掛返去 Notion「"+subject+"」…");
        String pageId=link[0];
        JSONObject props=new JSONObject();
        props.put("Name",new JSONObject().put("title",new JSONArray()
            .put(new JSONObject().put("text",
                new JSONObject().put("content",bookName(book))))));
        props.put("Select",new JSONObject().put("select",
            new JSONObject().put("name",subject)));
        if(pageId.length()>0){
            JSONArray files=new JSONArray();
            JSONArray tags=new JSONArray();
            boolean hasENote=false;
            JSONObject page=notionReq("GET","/v1/pages/"+pageId,null,"2025-09-03");
            JSONObject pp=page.optJSONObject("properties");
            JSONObject fm=pp==null?null:pp.optJSONObject("Files & media");
            JSONArray old=fm==null?null:fm.optJSONArray("files");
            if(old!=null) for(int i=0;i<old.length();i++){
                JSONObject f=old.getJSONObject(i);
                String on=f.optString("name","");
                if(on.equals(fileName)) continue;
                if(pageOnly<0&&(on.equals(base+"-YogaNotes.pdf")
                    ||on.matches(java.util.regex.Pattern.quote(base)
                        +"-YogaNotes-[0-9]+of[0-9]+\\.pdf"))) continue;
                JSONObject keep=new JSONObject();
                keep.put("name",f.optString("name","檔案"));
                if(f.optString("type","").equals("external")){
                    keep.put("type","external");
                    keep.put("external",new JSONObject().put("url",
                        f.getJSONObject("external").optString("url","")));
                }else{
                    keep.put("type","file");
                    keep.put("file",new JSONObject().put("url",
                        f.getJSONObject("file").optString("url","")));
                }
                files.put(keep);
            }
            for(int k=0;k<fileObjs.length();k++) files.put(fileObjs.getJSONObject(k));
            JSONObject tg=pp==null?null:pp.optJSONObject("Tags");
            JSONArray oldTags=tg==null?null:tg.optJSONArray("multi_select");
            if(oldTags!=null) for(int i=0;i<oldTags.length();i++){
                String tn=oldTags.getJSONObject(i).optString("name","");
                if(tn.length()==0) continue;
                if(tn.equals("ENote")) hasENote=true;
                tags.put(new JSONObject().put("name",tn));
            }
            if(!hasENote) tags.put(new JSONObject().put("name","ENote"));
            props.put("Tags",new JSONObject().put("multi_select",tags));
            props.put("Files & media",new JSONObject().put("files",files));
            notionReq("PATCH","/v1/pages/"+pageId,
                new JSONObject().put("properties",props),"2025-09-03");
        }else{
            props.put("Tags",new JSONObject().put("multi_select",
                new JSONArray().put(new JSONObject().put("name","ENote"))));
            props.put("Files & media",new JSONObject().put("files",fileObjs));
            JSONObject create=new JSONObject();
            create.put("parent",new JSONObject()
                .put("type","data_source_id")
                .put("data_source_id",notionDataSourceId()));
            create.put("properties",props);
            JSONObject created=notionReq("POST","/v1/pages",create,"2025-09-03");
            pageId=created.optString("id","");
        }
        if(pageOnly<0) saveNotionLink(book,pageId,subject,fileName);
        else saveNotionLink(book,pageId,subject,link[2]);
        notionQueueRemove(book);
        for(File pf3:partFiles) pf3.delete();
        pdf.delete();
        return pageId;
    }
    /** Subject options from database schema (Select options), fallback rows. */
    List<String> notionSubjectOptions() throws Exception{
        LinkedHashSet<String> opts=new LinkedHashSet<String>();
        try{
            JSONObject db=notionReq("GET","/v1/data_sources/"+notionDataSourceId(),null,"2025-09-03");
            JSONObject props=db.optJSONObject("properties");
            JSONObject sel=props==null?null:props.optJSONObject("Select");
            JSONObject so=sel==null?null:sel.optJSONObject("select");
            JSONArray arr=so==null?null:so.optJSONArray("options");
            if(arr!=null) for(int i=0;i<arr.length();i++){
                String n=arr.getJSONObject(i).optString("name","");
                if(n.length()>0) opts.add(n);
            }
        }catch(Exception e){ if(e instanceof NotionErr&&((NotionErr)e).code==401) throw e; }
        if(opts.isEmpty())
            for(NRow r:notionFetchRows()) opts.add(r.subject);
        return new ArrayList<String>(opts);
    }
    String matchSubject(String cand,List<String> options){
        if(cand==null||cand.length()==0) return null;
        for(String o:options) if(o.equals(cand)) return o;
        for(String o:options) if(o.equalsIgnoreCase(cand)) return o;
        return null;
    }
    JSONObject notionSubjectMap(){
        try{ return new JSONObject(prefs.getString("notionSubjectMap","{}")); }
        catch(Exception e){ return new JSONObject(); }
    }
    void rememberSubjectMap(final String key,final String subject){
        Runnable work=new Runnable(){public void run(){
            try{ JSONObject m=notionSubjectMap(); m.put(key,subject);
                prefs.edit().putString("notionSubjectMap",m.toString()).apply();
            }catch(Exception e){}
        }};
        if(isMainThread()) IO_EXEC.execute(work); else work.run();
    }
    /** Auto-match: linked subject, then folder name, then remembered map. */
    String autoSubject(File book,List<String> options){
        awaitIoBarrierBg(); // remembered-map JSON write lands first
        String m=matchSubject(bookSubjectTag(book),options);
        if(m!=null) return m;
        if(bookSubjectTag(book).length()>0) return bookSubjectTag(book);
        String[] link=notionLink(book);
        if(link[0].length()>0){ m=matchSubject(link[1],options); if(m!=null) return m; }
        String folder=bookFolder(book);
        m=matchSubject(folder,options);
        if(m!=null) return m;
        // folder alias e.g. 數學 folder -> Math option
        String folderParsed=parseSubjectFromName(folder);
        m=matchSubject(folderParsed,options);
        if(m!=null) return m;
        if(parseAllSubjects(bookName(book)).size()<=1){
            m=matchSubject(parseSubjectFromName(bookName(book)),options);
            if(m!=null) return m;
        } // ambiguous name: fall through to popup choice
        JSONObject map=notionSubjectMap();
        String key=folder.length()>0?folder:("__book:"+bookName(book));
        return matchSubject(map.optString(key,""),options);
    }
    // ---------- 主頁多選上傳 ----------
    boolean selectMode=false;
    LinkedHashSet<String> selectedBooks=new LinkedHashSet<String>();
    List<File> visibleBooks(){ // from last IO scan, no disk on UI
        List<File> books=new ArrayList<File>();
        for(BookInfo in:homeVisible) books.add(in.book);
        return books;
    }
    void notionUploadSelected(){
        if(selectedBooks.isEmpty()){ toast("未揀筆記本，撳卡片剔選先"); return; }
        if(notionToken().length()==0){
            confirmDialog("未連 Notion","去設定貼上 YogaNotes integration token 先，先上傳到。",
                "去設定",new Runnable(){public void run(){ showSettings(false); }});
            return;
        }
        final List<File> books=new ArrayList<File>();
        for(String n:selectedBooks){ File b=new File(root,n);
            if(b.isDirectory()) books.add(b); }
        final ProgressDialog pd=new ProgressDialog(this);
        pd.setTitle("上傳去 Notion"); pd.setMessage("讀緊 Notion 科目…");
        pd.setCancelable(true); pd.show();
        new Thread(new Runnable(){public void run(){
            try{
                final List<String> options=notionSubjectOptions();
                for(File b:books) scanBook(b); // cache for UI resolve dialogs
                final LinkedHashMap<File,String> plan=new LinkedHashMap<File,String>();
                final List<File> unmatched=new ArrayList<File>();
                for(File b:books){
                    String s=autoSubject(b,options);
                    if(s!=null) plan.put(b,s); else unmatched.add(b);
                }
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    notionResolveUnmatched(books,plan,unmatched,options,0); }});
            }catch(final Throwable e){
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    confirmDialog("讀唔到 Notion",notionErrText(e,false),"知喇",
                        new Runnable(){public void run(){}}); }});
            }
        }}).start();
    }
    void notionResolveUnmatched(final List<File> books,
            final LinkedHashMap<File,String> plan,final List<File> unmatched,
            final List<String> options,final int idx){
        if(idx>=unmatched.size()){ notionUploadBatch(books,plan); return; }
        final File b=unmatched.get(idx);
        // same folder as an already-resolved book: reuse without asking again
        BookInfo rci=bookInfoCache.get(b.getAbsolutePath());
        final String folder=rci!=null?rci.folder:"";
        final String rname=rci!=null?rci.name:b.getName();
        if(folder.length()>0){
            for(Map.Entry<File,String> e:plan.entrySet()){
                BookInfo eci=bookInfoCache.get(e.getKey().getAbsolutePath());
                if(folder.equals(eci!=null?eci.folder:"")){
                    plan.put(b,e.getValue());
                    notionResolveUnmatched(books,plan,unmatched,options,idx+1);
                    return;
                }
            }
        }
        final List<String> detected=parseAllSubjects(rname);
        final List<String> ordered=new ArrayList<String>();
        for(String dsub:detected) if(options.contains(dsub)&&!ordered.contains(dsub)) ordered.add(dsub);
        for(String o:options) if(!ordered.contains(o)) ordered.add(o);
        List<String[]> items=new ArrayList<String[]>();
        for(String o:ordered) items.add(new String[]{o,
            detected.contains(o)?"名稱偵測到":""});
        items.add(new String[]{"＋ 新科目","自己打科目名"});
        items.add(new String[]{"跳過呢本","唔上傳"});
        notionListDialog("「"+rname+"」係邊科？",
            detected.size()>1?"名稱有兩個科目，唔亂估，揀啱嗰科（會記住）"
            :"資料夾「"+(folder.length()>0?folder:"未分類")
            +"」對唔到 Notion 科目，揀一次會記住",items,
            new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                if(w<ordered.size()){
                    String s=ordered.get(w);
                    plan.put(b,s);
                    rememberSubjectMap(folder.length()>0?folder:("__book:"+rname),s);
                    notionResolveUnmatched(books,plan,unmatched,options,idx+1);
                }else if(w==ordered.size()){
                    notionNewSubjectForBatch(books,plan,unmatched,options,idx);
                }else{
                    notionResolveUnmatched(books,plan,unmatched,options,idx+1);
                }
            }});
    }
    void notionNewSubjectForBatch(final List<File> books,
            final LinkedHashMap<File,String> plan,final List<File> unmatched,
            final List<String> options,final int idx){
        final File b=unmatched.get(idx);
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(26),dp(24),dp(26),dp(18));
        panel.addView(tv("新科目名",19,C("onSurface"),true));
        final EditText et=new EditText(this); et.setHint("例如：Biology");
        et.setTextSize(16); et.setTextColor(C("onSurface"));
        et.setHintTextColor(C("onSurfaceVariant"));
        et.setBackground(round(C("surfaceContainerHigh"),12));
        et.setPadding(dp(16),dp(12),dp(16),dp(12));
        LinearLayout.LayoutParams ep=lp(-1,-2); ep.setMargins(0,dp(16),0,dp(18));
        panel.addView(et,ep);
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT);
        btns.addView(pillBtn("取消",0x00000000,C("primary"),
            new View.OnClickListener(){public void onClick(View v){ dlg.dismiss();
                notionResolveUnmatched(books,plan,unmatched,options,idx+1); }}));
        btns.addView(pillBtn("確定",C("primary"),C("onPrimary"),
            new View.OnClickListener(){public void onClick(View v){
                String s=et.getText().toString().trim();
                if(s.length()==0){ toast("打科目名先"); return; }
                dlg.dismiss();
                if(!options.contains(s)) options.add(s);
                plan.put(b,s);
                BookInfo nci=bookInfoCache.get(b.getAbsolutePath());
                String folder=nci!=null?nci.folder:"";
                rememberSubjectMap(folder.length()>0?folder:
                    ("__book:"+(nci!=null?nci.name:b.getName())),s);
                notionResolveUnmatched(books,plan,unmatched,options,idx+1);
            }}));
        panel.addView(btns);
        dlg.setContentView(panel);
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.width=dp(480);
            win.setAttributes(a); }
        dlg.show();
    }
    void notionUploadBatch(final List<File> books,
            final LinkedHashMap<File,String> plan){
        if(plan.isEmpty()){ toast("冇筆記本要上傳"); return; }
        final ProgressDialog pd=new ProgressDialog(this);
        pd.setTitle("上傳去 Notion");
        pd.setMessage("準備緊…");
        pd.setCancelable(true); exportCancel=false;
        pd.setOnCancelListener(new DialogInterface.OnCancelListener(){
            public void onCancel(DialogInterface d){ exportCancel=true; }});
        pd.show();
        new Thread(new Runnable(){public void run(){
            List<String> ok=new ArrayList<String>(), fail=new ArrayList<String>();
            int i=0;
            for(Map.Entry<File,String> e:plan.entrySet()){
                i++;
                if(exportCancel){ fail.add(bookName(e.getKey())+"：已取消"); continue; }
                String prefix="第 "+i+" / "+plan.size()+" 本「"
                    +bookName(e.getKey())+"」→ "+e.getValue()+"：";
                try{
                    syncBookBlocking(e.getKey(),e.getValue(),pd,prefix);
                    ok.add(bookName(e.getKey())+" → "+e.getValue()+"（ENote）");
                }catch(Throwable ex){
                    boolean network=ex instanceof java.net.UnknownHostException
                        ||ex instanceof java.net.ConnectException
                        ||ex instanceof java.net.SocketTimeoutException;
                    if(network) notionQueueAdd(e.getKey());
                    fail.add(bookName(e.getKey())+"："+notionErrText(ex,true)
                        +(network?"（已加入待同步）":""));
                }
            }
            final StringBuilder sb=new StringBuilder();
            sb.append("成功 ").append(ok.size()).append(" 本");
            for(String s:ok) sb.append("\n✓ ").append(s);
            if(!fail.isEmpty()){
                sb.append("\n\n失敗 ").append(fail.size()).append(" 本");
                for(String s:fail) sb.append("\n✗ ").append(s);
            }
            ui.post(new Runnable(){public void run(){ pd.dismiss();
                selectMode=false; selectedBooks.clear();
                confirmDialog("上傳完成",sb.toString(),"知喇",
                    new Runnable(){public void run(){ showHome(); }});
            }});
        }}).start();
    }
    void syncToNotion(final File book){
        if(book==null) return;
        if(notionToken().length()==0){
            confirmDialog("未連 Notion","去設定貼上 YogaNotes integration token 先，先同步到。",
                "去設定",new Runnable(){public void run(){ showSettings(canvas!=null); }});
            return;
        }
        // link/tag/folder/name reads on IO_EXEC, then continue on UI
        IO_EXEC.execute(new Runnable(){public void run(){
            final String[] link=notionLink(book);
            String tagSubj=bookSubjectTag(book);
            if(tagSubj.length()>0) link[1]=tagSubj;
            else if(link[1].length()==0){
                String fp=parseSubjectFromName(bookFolder(book));
                if(fp!=null) link[1]=fp;
                else if(parseAllSubjects(bookName(book)).size()==1)
                    link[1]=parseSubjectFromName(bookName(book));
            }
            ui.post(new Runnable(){public void run(){
                syncToNotionResolved(book,link); }});
        }});
    }
    int pendingPageSync=-1;
    void syncPageToNotion(final File book,final int pg){
        pendingPageSync=pg; syncToNotion(book);
    }
    void syncToNotionResolved(final File book,final String[] link){
        if(link[0].length()==0&&link[1].length()==0){
            // unlinked: choose subject first (from live database)
            final ProgressDialog pd0=new ProgressDialog(this);
            pd0.setTitle("同步去 Notion"); pd0.setMessage("讀緊科目…");
            pd0.setCancelable(true); pd0.show();
            new Thread(new Runnable(){public void run(){
                try{
                    List<NRow> rows=notionFetchRows();
                    final LinkedHashSet<String> subs=new LinkedHashSet<String>();
                    for(NRow r:rows) subs.add(r.subject);
                    ui.post(new Runnable(){public void run(){ pd0.dismiss();
                        final List<String> sl=new ArrayList<String>(subs);
                        List<String[]> items=new ArrayList<String[]>();
                        for(String s:sl) items.add(new String[]{s,"喺呢科開新行"});
                        items.add(new String[]{"＋ 新科目","自己打科目名"});
                        notionListDialog("同步去邊科？","會喺 Notion 嗰科開一行新 note",
                            items,new DialogInterface.OnClickListener(){
                            public void onClick(DialogInterface d,int w){
                                if(w==sl.size()) notionNewSubjectDialog(book);
                                else{ final String subj=sl.get(w);
                                    IO_EXEC.execute(new Runnable(){public void run(){
                                        saveNotionLink(book,"",subj,"");
                                        ui.post(new Runnable(){public void run(){
                                            syncToNotion(book); }});
                                    }});
                                }
                            }});
                    }});
                }catch(final Throwable e){
                    ui.post(new Runnable(){public void run(){ pd0.dismiss();
                        confirmDialog("讀唔到 Notion",notionErrText(e,false),"知喇",
                            new Runnable(){public void run(){}}); }});
                }
            }}).start();
            return;
        }
        if(canvas!=null&&book.equals(curBook)) canvas.flushSave();
        final ProgressDialog pd=new ProgressDialog(this);
        pd.setTitle("同步去 Notion");
        pd.setMessage("匯出 PDF 緊…");
        pd.setCancelable(true); exportCancel=false;
        pd.setOnCancelListener(new DialogInterface.OnCancelListener(){
            public void onCancel(DialogInterface d){ exportCancel=true; }});
        pd.show();
        new Thread(new Runnable(){public void run(){
            try{
                final int pgOnly=pendingPageSync; pendingPageSync=-1;
                syncBookBlocking(book,link[1],pd,"",pgOnly);
                final String fsub=link[1];
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    toast(pgOnly>=0?"第 "+(pgOnly+1)+" 頁已同步去 Notion「"+fsub+"」"
                        :"已同步去 Notion「"+fsub+"」（ENote，原檔保留）");
                    if(canvas==null) showHome(); }});
            }catch(final Throwable e){
                boolean network=e instanceof java.net.UnknownHostException
                    ||e instanceof java.net.ConnectException
                    ||e instanceof java.net.SocketTimeoutException;
                if(network) notionQueueAdd(book);
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    if(exportCancel||"cancelled".equals(e.getMessage())){
                        toast("同步已取消"); return; }
                    confirmDialog("同步失敗",
                        notionErrText(e,true)
                        +(network?"\n\n已加入待同步，主頁「Notion 筆記」可以再試。":""),
                        "知喇",new Runnable(){public void run(){
                            if(canvas==null) showHome(); }});
                }});
            }
        }}).start();
    }
    void notionNewSubjectDialog(final File book){
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(26),dp(24),dp(26),dp(18));
        panel.addView(tv("新科目名",19,C("onSurface"),true));
        final EditText et=new EditText(this); et.setHint("例如：Biology");
        et.setTextSize(16); et.setTextColor(C("onSurface"));
        et.setHintTextColor(C("onSurfaceVariant"));
        et.setBackground(round(C("surfaceContainerHigh"),12));
        et.setPadding(dp(16),dp(12),dp(16),dp(12));
        LinearLayout.LayoutParams ep=lp(-1,-2); ep.setMargins(0,dp(16),0,dp(18));
        panel.addView(et,ep);
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT);
        btns.addView(pillBtn("取消",0x00000000,C("primary"),
            new View.OnClickListener(){public void onClick(View v){ dlg.dismiss(); }}));
        btns.addView(pillBtn("同步",C("primary"),C("onPrimary"),
            new View.OnClickListener(){public void onClick(View v){
                String s=et.getText().toString().trim();
                if(s.length()==0){ toast("打科目名先"); return; }
                dlg.dismiss(); final String fs=s;
                IO_EXEC.execute(new Runnable(){public void run(){
                    writeText(new File(book,"folder.txt"),fs); ensureFolder(fs);
                    saveNotionLink(book,"",fs,"");
                    ui.post(new Runnable(){public void run(){ syncToNotion(book); }});
                }});
            }}));
        panel.addView(btns);
        dlg.setContentView(panel);
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.width=dp(480);
            win.setAttributes(a); }
        dlg.show();
    }
    void notionRetryQueue(){
        final List<String> q=notionQueue();
        if(q.isEmpty()){ toast("冇待同步"); return; }
        IO_EXEC.execute(new Runnable(){public void run(){
            final File book=new File(root,q.get(0));
            final boolean ok=book.isDirectory();
            final String name=ok?bookName(book):"";
            ui.post(new Runnable(){public void run(){
                if(!ok){ notionQueueRemove(book); notionRetryQueue(); return; }
                toast("同步緊「"+name+"」（仲有 "+q.size()+" 本）");
                syncToNotion(book);
            }});
        }});
    }

    // ---------- Settings (Material list) ----------

    View pageSizeCard(final boolean fromEditor){
        LinearLayout card=col(); card.setBackground(round(C("surfaceContainer"),24));
        card.setPadding(dp(20),dp(16),dp(20),dp(16));
        LinearLayout.LayoutParams cp=lp(-1,-2); cp.setMargins(0,dp(6),0,dp(6)); card.setLayoutParams(cp);
        card.addView(tv("新筆記頁面尺寸",16,C("onSurface"),true));
        String cur=prefs.getString("defaultPageSize","A4");
        card.addView(tv("預設 A4（210×297mm）。只影響之後開嘅新筆記，舊筆記唔會變形；匯出 PDF 跟返所揀尺寸。",13,C("onSurfaceVariant"),false));
        LinearLayout chips=row(); chips.setPadding(0,dp(12),0,0);
        for(String[] r:PAGE_SIZES){
            final String key=r[0];
            TextView ch=chip(r[1],key.equals(cur),new View.OnClickListener(){public void onClick(View v){
                prefs.edit().putString("defaultPageSize",key).apply(); showSettings(fromEditor); }});
            LinearLayout.LayoutParams chp=lp(-2,-2); chp.setMargins(0,0,dp(8),0);
            chips.addView(ch,chp);
        }
        card.addView(chips);
        LinearLayout crow=row(); crow.setPadding(0,dp(12),0,0); crow.setGravity(Gravity.CENTER_VERTICAL);
        crow.addView(tv("自訂（mm）",14,C("onSurfaceVariant"),true));
        final EditText wEt=new EditText(this), hEt=new EditText(this);
        for(EditText e:new EditText[]{wEt,hEt}){
            e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            e.setTextSize(14); e.setTextColor(C("onSurface")); e.setHintTextColor(C("onSurfaceVariant"));
            e.setBackground(round(C("surfaceContainerHigh"),12)); e.setPadding(dp(12),dp(8),dp(12),dp(8));
        }
        wEt.setHint("闊"); hEt.setHint("高");
        if(cur!=null&&cur.startsWith("custom:")){
            String[] a=cur.substring(7).split("x"); if(a.length==2){ wEt.setText(a[0]); hEt.setText(a[1]); } }
        LinearLayout.LayoutParams wp=lp(dp(90),-2); wp.setMargins(dp(12),0,dp(6),0); crow.addView(wEt,wp);
        crow.addView(tv("×",14,C("onSurfaceVariant"),false));
        LinearLayout.LayoutParams hp=lp(dp(90),-2); hp.setMargins(dp(6),0,dp(12),0); crow.addView(hEt,hp);
        crow.addView(pillBtn("用自訂",C("primary"),C("onPrimary"),new View.OnClickListener(){public void onClick(View v){
            try{ int w=Integer.parseInt(wEt.getText().toString().trim());
                 int h=Integer.parseInt(hEt.getText().toString().trim());
                 if(w<50||w>600||h<50||h>600) throw new Exception();
                 prefs.edit().putString("defaultPageSize","custom:"+w+"x"+h).apply();
                 toast("新筆記會用自訂 "+w+"×"+h+"mm"); showSettings(fromEditor);
            }catch(Exception e){ toast("自訂尺寸要 50–600mm"); }
        }}));
        if(cur!=null&&cur.startsWith("custom:"))
            crow.addView(tv("  而家用緊自訂",13,C("primary"),true));
        card.addView(crow);
        return card;
    }
    void showSettings(final boolean fromEditor){
        if(fromEditor) stashEditor();
        if(canvas!=null) canvas.flushSave();
        LinearLayout lay=col(); lay.setBackgroundColor(C("surface")); lay.setPadding(dp(28),dp(20),dp(28),dp(28));
        LinearLayout bar=row();
        bar.addView(iconBtn("back",false,new View.OnClickListener(){public void onClick(View v){
            if(fromEditor&&curBook!=null) openBook(curBook); else showHome(); }}),lp(dp(48),dp(48)));
        bar.addView(tv("  設定",24,C("onSurface"),true));
        lay.addView(bar);
        ScrollView sv=new ScrollView(this); LinearLayout list=col(); list.setPadding(0,dp(14),0,0);
        list.addView(settingRow("深色模式","紙變黑、字變白；試卷彩色圖案用智能深色保留原色（編輯器「⋯」可改）","dark",false,
            new Runnable(){public void run(){ showSettings(fromEditor); }}));
        list.addView(settingRow("省電模式","唔生成縮圖、唔自動查更新、紙頁唔加陰影、畫布用較少記憶體（唔影響落筆反應）","powerSave",false,null));
        list.addView(settingRow("筆尖除錯資訊","編輯器左上角顯示 toolType／壓感／傾斜／按鈕／取樣率，俾真機驗證壓感同筆尖偏移","debugPen",false,null));
        list.addView(settingRow("掌托防誤觸","寫緊或者筆尖接近時，唔理手指／手掌","palm",true,null));
        list.addView(settingRow("手指都可以寫","熄咗手指就係拖動／雙指縮放","finger",false,null));
        list.addView(settingRow("筆壓反應強啲","輕重力粗幼分別更大（預設開）","pressureStrong",true,null));
        list.addView(settingRow("擦完自動返筆","用橡皮擦完一筆、放手之後，自動返去之前支筆（預設開）","eraserReturnPen",true,null));
        list.addView(settingRow("停筆變形","用筆畫線／圓／矩形，尾段停低約半秒自動變靚（預設開；唔似圖形唔會變）","shapeSnapHold",true,null));
        list.addView(settingRow("塗改擦除","支筆喺一筆上面快速來回塗（至少三次轉向）就擦走嗰筆，可復原（預設開；手指唔會觸發）","scratchErase",true,null));
        list.addView(penTestCard());
        // pen feel
        LinearLayout feel=col(); feel.setBackground(round(C("surfaceContainer"),24));
        feel.setPadding(dp(20),dp(16),dp(20),dp(16));
        LinearLayout.LayoutParams feelp=lp(-1,-2); feelp.setMargins(0,dp(6),0,dp(6)); feel.setLayoutParams(feelp);
        feel.addView(tv("寫字手感",16,C("onSurface"),true));
        feel.addView(tv("Saber 式：低平滑、跟筆即時、筆尖預測；順滑啲線條圓啲但會覺得遲鈍。",13,C("onSurfaceVariant"),false));
        LinearLayout feelRow=row(); feelRow.setPadding(0,dp(12),0,0);
        String[] feelNames={"Saber 式（即時）","平衡","順滑"};
        for(int fi=0;fi<3;fi++){
            final int fv=fi;
            TextView ch=chip(feelNames[fi],prefs.getInt("penFeel",0)==fi,
                new View.OnClickListener(){public void onClick(View v){
                    prefs.edit().putInt("penFeel",fv).apply(); showSettings(fromEditor); }});
            LinearLayout.LayoutParams chp=lp(-2,-2); chp.setMargins(0,0,dp(8),0);
            feelRow.addView(ch,chp);
        }
        feel.addView(feelRow); list.addView(feel);
        // smoothing slider
        LinearLayout sm=col(); sm.setBackground(round(C("surfaceContainer"),24));
        sm.setPadding(dp(20),dp(16),dp(20),dp(12));
        LinearLayout.LayoutParams smp=lp(-1,-2); smp.setMargins(0,dp(6),0,dp(6)); sm.setLayoutParams(smp);
        sm.addView(tv("筆跡平滑",16,C("onSurface"),true));
        sm.addView(tv("平滑啲線條順啲，但太高會覺得筆尖遲鈍",13,C("onSurfaceVariant"),false));
        SeekBar sb=new SeekBar(this); tintSeek(sb); sb.setMax(10); sb.setProgress(prefs.getInt("smooth",0));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){ prefs.edit().putInt("smooth",p).apply(); }
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });
        sm.addView(sb); list.addView(sm);
        list.addView(languageCard(fromEditor));
        list.addView(pageSizeCard(fromEditor));
        list.addView(notionSettingsCard(fromEditor));
        // update card
        LinearLayout up=col(); up.setBackground(round(C("surfaceContainer"),24));
        up.setPadding(dp(20),dp(16),dp(20),dp(16));
        LinearLayout.LayoutParams upp=lp(-1,-2); upp.setMargins(0,dp(6),0,dp(6)); up.setLayoutParams(upp);
        up.addView(tv("更新",16,C("onSurface"),true));
        up.addView(tv("而家版本 "+VERSION_NAME+"。更新地址已預設好，唔使填；有新版撳「檢查更新」就會下載安裝，唔使經 Play Store。清空再撳會還原預設地址。",13,C("onSurfaceVariant"),false));
        final EditText urlEt=new EditText(this); urlEt.setSingleLine(true); urlEt.setHint("https://…/version.json");
        urlEt.setText(effectiveUpdateUrl());
        urlEt.setTextSize(14); urlEt.setTextColor(C("onSurface")); urlEt.setHintTextColor(C("onSurfaceVariant"));
        urlEt.setBackground(round(C("surfaceContainerHigh"),12)); urlEt.setPadding(dp(14),dp(10),dp(14),dp(10));
        LinearLayout.LayoutParams uep=lp(-1,-2); uep.setMargins(0,dp(12),0,dp(12)); up.addView(urlEt,uep);
        LinearLayout ub=row(); ub.setGravity(Gravity.RIGHT);
        ub.addView(pillBtn("檢查更新",C("primary"),C("onPrimary"),new View.OnClickListener(){public void onClick(View v){
            String u=urlEt.getText().toString().trim(); if(u.length()==0){ u=UPDATE_URL; urlEt.setText(u); } prefs.edit().putString("updateUrl",u).apply(); checkUpdate(true); }}));
        up.addView(ub); list.addView(up);
        // About / credit
        LinearLayout ab=col(); ab.setBackground(round(C("surfaceContainer"),24));
        ab.setPadding(dp(20),dp(16),dp(20),dp(16));
        LinearLayout.LayoutParams abp=lp(-1,-2); abp.setMargins(0,dp(6),0,dp(6)); ab.setLayoutParams(abp);
        LinearLayout abh=row();
        FrameLayout abic=new FrameLayout(this);
        abic.setBackground(round(C("primaryContainer"),16));
        abic.addView(new IconView("fountain",C("onPrimaryContainer")),
            new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
        LinearLayout.LayoutParams abicp=lp(dp(44),dp(44)); abicp.setMargins(0,0,dp(12),0);
        abh.addView(abic,abicp);
        abh.addView(tv("關於 Yoga 手寫筆記 "+VERSION_NAME,16,C("onSurface"),true));
        ab.addView(abh);
        TextView abt=tv("介面佈局同圖示風格受開源筆記 app Saber（GPL-3.0）啟發；所有圖示形狀同程式都係我哋自己重畫重寫，冇抄 Saber 嘅程式碼或者圖示檔案。筆劃算法用 perfect-freehand 嘅方法（MIT License）以 Java 重寫。",13,C("onSurfaceVariant"),false);
        abt.setPadding(0,dp(10),0,0); ab.addView(abt);
        list.addView(ab);
        sv.addView(list); lay.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(lay);
    }


    View languageCard(final boolean fromEditor){
        LinearLayout card=col(); card.setBackground(round(C("surfaceContainer"),24));
        card.setPadding(dp(20),dp(16),dp(20),dp(16));
        LinearLayout.LayoutParams cp=lp(-1,-2); cp.setMargins(0,dp(6),0,dp(6)); card.setLayoutParams(cp);
        card.addView(tv("語言",16,C("onSurface"),true));
        LinearLayout r=row(); r.setPadding(0,dp(12),0,0);
        String[][] langs={{"hk","繁體中文（香港）"},{"tw","繁體中文（台灣）"},{"cn","簡體中文"},{"en","English"}};
        for(final String[] lg:langs){
            TextView ch=chip(lg[1],lang().equals(lg[0]),new View.OnClickListener(){public void onClick(View v){
                prefs.edit().putString("lang",lg[0]).apply(); showSettings(fromEditor); }});
            LinearLayout.LayoutParams chp=lp(-2,-2); chp.setMargins(0,0,dp(8),0); r.addView(ch,chp);
        }
        card.addView(r); return card;
    }
    View penTestCard(){
        LinearLayout card=col(); card.setBackground(round(C("surfaceContainer"),24));
        card.setPadding(dp(20),dp(16),dp(20),dp(16));
        LinearLayout.LayoutParams cp=lp(-1,-2); cp.setMargins(0,dp(6),0,dp(6)); card.setLayoutParams(cp);
        card.addView(tv("筆壓測試",16,C("onSurface"),true));
        card.addView(tv("喺下面輕力同重力寫，睇壓感數字同粗幼變化。數字唔郁即係支筆冇俾壓感。",13,C("onSurfaceVariant"),false));
        PenTestView pt=new PenTestView(this);
        LinearLayout.LayoutParams pp=lp(-1,dp(180)); pp.setMargins(0,dp(12),0,0);
        card.addView(pt,pp);
        return card;
    }
    class PenTestView extends View{
        float pr=0,minPr=9,maxPr=0,lastX=-1,lastY=-1; int tool=-1;
        Paint pp=new Paint(Paint.ANTI_ALIAS_FLAG);
        PenTestView(Context c){ super(c); setBackground(round(C("surface"),16)); }
        public boolean onTouchEvent(MotionEvent e){
            int i=e.getActionIndex();
            pr=e.getPressure(i); tool=e.getToolType(i);
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){ minPr=pr; maxPr=pr; lastX=e.getX(); lastY=e.getY(); }
            else { minPr=Math.min(minPr,pr); maxPr=Math.max(maxPr,pr); }
            if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){ lastX=-1; }
            else lastX=e.getX();
            lastY=e.getY(); invalidate(); return true;
        }
        protected void onDraw(Canvas c){
            super.onDraw(c);
            pp.setColor(C("onSurfaceVariant")); pp.setTextSize(dp(15));
            String t="壓感 "+String.format("%.3f",pr)+"  最細 "+(minPr>8?"-":String.format("%.3f",minPr))
                +"  最大 "+String.format("%.3f",maxPr)+"  toolType="+tool+" (2=筆)";
            c.drawText(t,dp(16),dp(28),pp);
            // pressure bar
            pp.setColor(C("surfaceContainerHigh"));
            c.drawRoundRect(new RectF(dp(16),dp(40),getWidth()-dp(16),dp(56)),dp(8),dp(8),pp);
            pp.setColor(C("primary"));
            float w=(getWidth()-dp(32))*Math.max(0,Math.min(1,pr));
            if(w>0) c.drawRoundRect(new RectF(dp(16),dp(40),dp(16)+w,dp(56)),dp(8),dp(8),pp);
            // sample strokes light->heavy for fountain/ball/pencil
            String[] names={"鋼筆","原子筆","鉛筆"};
            int[] tools={PEN_FOUNTAIN,PEN_BALL,PEN_PENCIL};
            for(int k=0;k<3;k++){
                float y=dp(86)+k*dp(32);
                pp.setColor(C("onSurfaceVariant")); pp.setTextSize(dp(13));
                c.drawText(names[k],dp(16),y+dp(4),pp);
                Stroke st=new Stroke(tools[k],0xFF111111,6f);
                CanvasView cv=canvas;
                for(int x=0;x<=40;x++){
                    float pressure=0.15f+0.8f*x/40f;
                    float width=cv!=null?cv.widthForVel(st,pressure,10,16):6f;
                    pp.setColor(dark()?0xFFFFFFFF:0xFF111111);
                    c.drawCircle(dp(76)+x*(getWidth()-dp(110))/40f,y,width/2f,pp);
                }
            }
            if(lastX>=0){ pp.setColor(C("primary")); c.drawCircle(lastX,lastY,dp(4)+pr*dp(14),pp); }
        }
    }
    View settingRow(String title,String desc,final String key,boolean def,final Runnable after){
        LinearLayout r=row(); r.setBackground(ripple(C("surfaceContainer"),20));
        r.setPadding(dp(20),dp(14),dp(16),dp(14));
        LinearLayout.LayoutParams rp=lp(-1,-2); rp.setMargins(0,dp(6),0,dp(6)); r.setLayoutParams(rp);
        String sic=key.equals("dark")?"moon":key.equals("powerSave")?"sun":
            key.equals("debugPen")?"pen":key.equals("palm")?"hand":
            key.equals("finger")?"hand":key.equals("pressureStrong")?"fountain":"gear";
        FrameLayout sicF=new FrameLayout(this);
        sicF.setBackground(round(C("secondaryContainer"),20));
        sicF.addView(new IconView(sic,C("onSecondaryContainer")),
            new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
        LinearLayout.LayoutParams sicp=lp(dp(40),dp(40)); sicp.setMargins(0,0,dp(14),0);
        r.addView(sicF,sicp);
        LinearLayout texts=col();
        texts.addView(tv(title,16,C("onSurface"),true));
        texts.addView(tv(desc,13,C("onSurfaceVariant"),false));
        r.addView(texts,lpw(1));
        final ToggleView t=new ToggleView(prefs.getBoolean(key,def));
        r.addView(t);
        r.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            boolean nv=!prefs.getBoolean(key,def);
            prefs.edit().putBoolean(key,nv).apply(); t.on=nv; t.invalidate();
            if(after!=null) after.run();
        }});
        r.setClickable(true);
        return r;
    }

    // ---------- 匯入 PDF／圖片（操卷） ----------
    void pickInsertImage(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*");
        try{ startActivityForResult(i,REQ_INSERT_IMG); }
        catch(Exception e){
            Intent g=new Intent(Intent.ACTION_GET_CONTENT); g.setType("image/*");
            try{ startActivityForResult(Intent.createChooser(g,"揀圖片"),REQ_INSERT_IMG); }
            catch(Exception e2){ toast("開唔到檔案揀選器"); }
        }
    }
    void pickImport(int req){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*");
        // octet-stream + */* so .yoganotes backups stay selectable everywhere
        i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/png","image/jpeg",
            "application/octet-stream","application/zip","*/*"});
        try{ startActivityForResult(i,req); }
        catch(Exception e){
            Intent g=new Intent(Intent.ACTION_GET_CONTENT); g.setType("*/*");
            g.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/png","image/jpeg",
                "application/octet-stream","application/zip","*/*"});
            try{ startActivityForResult(Intent.createChooser(g,"揀試卷檔案"),req); }
            catch(Exception e2){ toast("開唔到檔案揀選器"); }
        }
    }
    String displayName(Uri u){
        try{ Cursor c=getContentResolver().query(u,null,null,null,null);
            if(c!=null){ if(c.moveToFirst()){ int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if(i>=0){ String n=c.getString(i); c.close(); if(n!=null) return n; } } c.close(); }
        }catch(Exception e){}
        String seg=u.getLastPathSegment();
        if(seg!=null&&seg.length()>0) return seg.substring(seg.lastIndexOf('/')+1);
        return "匯入試卷";
    }
    protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(req==99){ // returned from system installer
            loadInstalledVersion();
            int pending=prefs.getInt("pendingUpdateCode",0);
            if(pending>0&&VERSION_CODE>=pending){
                toast("更新完成，而家版本 "+VERSION_NAME);
                cleanupLeftoverUpdate();
            } else if(pending>VERSION_CODE)
                toast("安裝未完成，而家仲係 "+VERSION_NAME+"；更新檔保留喺 Download/YogaNotes/");
            return;
        }
        if(res!=RESULT_OK||data==null||data.getData()==null) return;
        if(req==REQ_INSERT_IMG){
            final Uri u=data.getData();
            new Thread(new Runnable(){public void run(){
                try{
                    InputStream in=getContentResolver().openInputStream(u);
                    BitmapFactory.Options o=new BitmapFactory.Options(); o.inJustDecodeBounds=true;
                    // need bytes twice: copy to cache first
                    File tmp=new File(getCacheDir(),"ins.tmp");
                    FileOutputStream fos=new FileOutputStream(tmp); byte[] buf=new byte[65536]; int r;
                    while((r=in.read(buf))>0) fos.write(buf,0,r);
                    in.close(); fos.close();
                    BitmapFactory.decodeFile(tmp.getAbsolutePath(),o);
                    int sample=1; while(Math.max(o.outWidth,o.outHeight)/sample>1000) sample*=2;
                    BitmapFactory.Options o2=new BitmapFactory.Options(); o2.inSampleSize=sample;
                    final Bitmap bm=BitmapFactory.decodeFile(tmp.getAbsolutePath(),o2);
                    if(bm==null) throw new Exception("bad");
                    ui.post(new Runnable(){public void run(){
                        try{ canvas.insertImage(bm); toast("圖片已插入，套索圈住可以拖動／放大縮細"); }
                        catch(Exception e){ toast("插入失敗"); }
                    }});
                }catch(Throwable e){ ui.post(new Runnable(){public void run(){
                    toast(e instanceof OutOfMemoryError?"圖片太大，記憶體唔夠":"圖片讀唔到"); }}); }
            }}).start();
            return;
        }
        if(req!=REQ_IMPORT_HOME&&req!=REQ_IMPORT_BOOK) return;
        startImport(data.getData(),req==REQ_IMPORT_BOOK&&curBook!=null);
    }
    void startImport(final Uri uri,final boolean toCurrent){
        final long importT0=System.currentTimeMillis();
        final ProgressDialog pd=new ProgressDialog(this);
        pd.setTitle("匯入緊"); pd.setMessage("讀緊檔案…（撳返回可以取消）");
        pd.setCancelable(true); importCancel=false;
        pd.setOnCancelListener(new DialogInterface.OnCancelListener(){
            public void onCancel(DialogInterface d){ importCancel=true; }});
        pd.show();
        final File[] createdBook=new File[1];
        new Thread(new Runnable(){public void run(){
            try{
                File tmp=new File(getCacheDir(),"import.tmp");
                InputStream in=getContentResolver().openInputStream(uri);
                if(in==null) throw new Exception("讀唔到檔案");
                FileOutputStream out=new FileOutputStream(tmp); byte[] buf=new byte[65536]; int r; long copied=0;
                while((r=in.read(buf))>0){ if(importCancel){ out.close(); in.close();
                        throw new Exception("cancelled"); }
                    copied+=r; if(copied>512L*1024*1024){ out.close(); in.close();
                        throw new Exception("檔案太大（超過 512MB）。"); }
                    out.write(buf,0,r); }
                in.close(); out.close();
                byte[] magic=new byte[4]; FileInputStream mf=new FileInputStream(tmp);
                int mn=mf.read(magic); mf.close();
                boolean isPdf=mn>=4&&magic[0]=='%'&&magic[1]=='P'&&magic[2]=='D'&&magic[3]=='F';
                boolean isZip=mn>=2&&magic[0]=='P'&&magic[1]=='K';
                if(isZip&&!toCurrent){
                    progress(pd,"讀緊壓縮包…");
                    final String summary=importZip(tmp,pd); tmp.delete();
                    ui.post(new Runnable(){public void run(){ try{pd.dismiss();}catch(Exception x){}
                        homeFolder="__recent"; homeQuery=""; showHome();
                        if(summary==null) toast("備份已還原");
                        else confirmDialog3("批量匯入完成",summary,"知喇","返主頁",
                            new Runnable(){public void run(){}},new Runnable(){public void run(){}});
                    }});
                    return;
                }
                String name=displayName(uri).replaceAll("\\.(pdf|png|jpe?g)$","");
                final File book=toCurrent?curBook:createBook(name.length()==0?"匯入試卷":name);
                if(!toCurrent) createdBook[0]=book;
                int added=isPdf?importPdf(tmp,book,pd):importImage(tmp,book,pd);
                if(!toCurrent){ File first=new File(book,"p0001.dat");
                    if(first.exists()&&first.length()==0&&bgFile(first)==null) first.delete(); }
                new File(book,"thumb.jpg").delete();
                tmp.delete();
                final int fa=added;
                android.util.Log.d("YogaPerf","import pages="+fa+" pdf="+isPdf
                    +" ms="+(System.currentTimeMillis()-importT0));
                final int targetPage=toCurrent
                    ?Math.max(0,listPages(book).size()-fa):0;
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    toast("匯入完成：加咗 "+fa+" 頁，喺上面直接寫就得");
                    if(toCurrent) openBookAt(book,targetPage);
                    else openBook(book);
                }});
            }catch(final Throwable e){
                // failed/cancelled import into a fresh book: remove the
                // empty shell instead of leaving a nameless notebook
                if(createdBook[0]!=null&&listPages(createdBook[0]).size()<=1
                   &&bgFile(listPages(createdBook[0]).get(0))==null)
                    deleteRec(createdBook[0]);
                ui.post(new Runnable(){public void run(){ try{pd.dismiss();}catch(Exception x){}
                    if(importCancel||"cancelled".equals(e.getMessage())){ toast("匯入已取消"); return; }
                    String m=e.getMessage();
                    if(e instanceof OutOfMemoryError) m="檔案太大／頁面太密，記憶體唔夠。試下拆細個 PDF 再匯入。";
                    else if(m!=null&&(m.toLowerCase().contains("password")||m.toLowerCase().contains("encrypt")))
                        m="呢個 PDF 有密碼／加密，開唔到。請先解除密碼再匯入。";
                    else if(m==null||m.length()==0) m="檔案可能損壞或者唔支援。";
                    confirmDialog("匯入失敗",m,"知喇",new Runnable(){public void run(){}});
                }});
            }
        }}).start();
    }
    long lastProgressMs=0; String lastProgressText="";
    void progress(final ProgressDialog pd,final String m){
        long now=System.currentTimeMillis();
        if(m.equals(lastProgressText)) return;
        if(now-lastProgressMs<200&&m.contains("%")) return; // % spam throttle
        lastProgressMs=now; lastProgressText=m;
        ui.post(new Runnable(){public void run(){ try{ pd.setMessage(m); }catch(Exception e){} }});
    }
    File nextPageFile(File book){
        int max=0; File[] fs=book.listFiles();
        if(fs!=null) for(File f:fs){ String n=f.getName();
            if(n.startsWith("p")&&n.endsWith(".dat")){
                try{ max=Math.max(max,Integer.parseInt(n.substring(1,n.length()-4))); }catch(Exception e){} } }
        File p=new File(book,String.format("p%04d.dat",max+1));
        try{p.createNewFile();}catch(Exception e){}
        return p;
    }
    String baseOf(File pageFile){ String n=pageFile.getName(); return n.substring(0,n.length()-4); }
    int importPdf(File tmp,File book,ProgressDialog pd) throws Exception{
        ParcelFileDescriptor pfd=ParcelFileDescriptor.open(tmp,ParcelFileDescriptor.MODE_READ_ONLY);
        PdfRenderer renderer;
        try{ renderer=new PdfRenderer(pfd); }
        catch(SecurityException e){ pfd.close();
            throw new Exception("呢個 PDF 有密碼／受保護，開唔到。請先解除密碼再匯入。"); }
        catch(Exception e){ pfd.close(); throw new Exception("PDF 開唔到，可能有密碼或者檔案損壞。"); }
        int count=renderer.getPageCount();
        if(count<=0){ renderer.close(); pfd.close(); throw new Exception("PDF 冇頁面。"); }
        if(count>300){ // warn + confirm on UI thread, wait here
            final boolean[] go=new boolean[1];
            final java.util.concurrent.CountDownLatch latch=new java.util.concurrent.CountDownLatch(1);
            final int fc=count;
            ui.post(new Runnable(){public void run(){
                confirmDialog2("呢個 PDF 有 "+fc+" 頁",
                    "頁數好多，匯入會耐啲、佔多啲空間，舊機開起上嚟亦會慢。照匯入？",
                    "照匯入",
                    new Runnable(){public void run(){ go[0]=true; latch.countDown(); }},
                    new Runnable(){public void run(){ latch.countDown(); }});
            }});
            while(!latch.await(200,java.util.concurrent.TimeUnit.MILLISECONDS)){
                if(importCancel){ renderer.close(); pfd.close();
                    throw new Exception("cancelled"); } }
            if(!go[0]){ renderer.close(); pfd.close(); throw new Exception("cancelled"); }
        }
        int added=0; Thread encThread=null; final Throwable[] encErrBox=new Throwable[1];
        try{
        for(int i=0;i<count;i++){
            if(importCancel) throw new Exception("cancelled");
            progress(pd,importPrefix+"匯入緊第 "+(i+1)+" / "+count+" 頁…（撳返回取消）");
            PdfRenderer.Page page=null;
            Bitmap bm=null; int w=0,h=0,pw=0,ph=0;
            try{
                page=renderer.openPage(i);
                pw=page.getWidth(); ph=page.getHeight(); // PDF points
                // preserve aspect ratio exactly: one scale for both axes,
                // never clamp width/height independently (that distorted)
                float sc=Math.min(2480f/Math.max(pw,ph),4.2f);
                w=Math.round(pw*sc); h=Math.round(ph*sc);
                if(Math.min(w,h)<200){ float up=200f/Math.min(w,h);
                    if(Math.max(w,h)*up<=4000){ w=Math.round(w*up); h=Math.round(h*up); } }
                w=Math.max(1,Math.min(4000,w)); h=Math.max(1,Math.min(4000,h));
                bm=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888); // PdfRenderer rejects RGB_565
                bm.eraseColor(Color.WHITE);
                page.render(bm,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            }finally{ if(page!=null) page.close(); }
            File pf=nextPageFile(book);
            final Bitmap fbm=bm; final File fpf=pf; final int fw=w,fh=h,fpw=pw,fph=ph;
            if(encThread!=null) while(encThread.isAlive()) encThread.join(200);
            if(encErrBox[0]!=null) throw new Exception(encErrBox[0].getMessage());
            encThread=new Thread(new Runnable(){public void run(){
                try{ saveBg(book,fpf,fbm,fw,fh,fpw,fph); }
                catch(Throwable e){ encErrBox[0]=e; }
                fbm.recycle(); }});
            encThread.start(); added++;
        }
        if(encThread!=null) while(encThread.isAlive()) encThread.join(200);
        if(encErrBox[0]!=null) throw new Exception(encErrBox[0].getMessage());
        }catch(Exception e){
            if(encThread!=null) try{ while(encThread.isAlive()) encThread.join(200); }catch(Exception x){}
            if("cancelled".equals(e.getMessage()))
                throw new Exception("cancelled");
            if(added>0) throw new Exception("匯入到第 "+added+" 頁出事（可能儲存空間不足），已匯入嘅頁保留咗。");
            throw e;
        }finally{ try{renderer.close();}catch(Exception e){} try{pfd.close();}catch(Exception e){} }
        return added;
    }
    int importImage(File tmp,File book,ProgressDialog pd) throws Exception{
        progress(pd,"匯入緊圖片…");
        BitmapFactory.Options o=new BitmapFactory.Options(); o.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(tmp.getAbsolutePath(),o);
        if(o.outWidth<=0) throw new Exception("圖片讀唔到，可能損壞或者格式唔支援（只支援 PNG／JPG）。");
        int sample=1;
        while(Math.max(o.outWidth,o.outHeight)/sample>1600) sample*=2;
        BitmapFactory.Options o2=new BitmapFactory.Options(); o2.inSampleSize=sample;
        Bitmap bm=BitmapFactory.decodeFile(tmp.getAbsolutePath(),o2);
        if(bm==null) throw new Exception("圖片讀唔到。");
        if(importCancel){ bm.recycle(); throw new Exception("cancelled"); }
        Bitmap flat=Bitmap.createBitmap(bm.getWidth(),bm.getHeight(),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(flat); c.drawColor(Color.WHITE); c.drawBitmap(bm,0,0,null);
        if(flat!=bm) bm.recycle();
        File pf=nextPageFile(book);
        saveBg(book,pf,flat,flat.getWidth(),flat.getHeight());
        flat.recycle();
        return 1;
    }
    void saveBg(File book,File pageFile,Bitmap bm,int w,int h) throws Exception{
        saveBg(book,pageFile,bm,w,h,0,0);
    }
    void saveBg(File book,File pageFile,Bitmap bm,int w,int h,int ptW,int ptH) throws Exception{
        String base=baseOf(pageFile);
        FileOutputStream fos=new FileOutputStream(new File(book,base+".jpg"));
        bm.compress(Bitmap.CompressFormat.JPEG,92,fos); fos.close();
        String meta=w+"x"+h+(ptW>0&&ptH>0?"@"+ptW+"x"+ptH:"");
        writeText(new File(book,base+".meta"),meta);
    }
    static int clampDim(int v){ return Math.max(200,Math.min(4000,v)); }
    int[] pageSize(File pageFile){
        try{ String t=readText(new File(pageFile.getParent(),baseOf(pageFile)+".meta"),"");
            String[] p=t.trim().split("@")[0].split("x");
            if(p.length==2) return new int[]{clampDim(Integer.parseInt(p[0])),
                                             clampDim(Integer.parseInt(p[1]))};
        }catch(Exception e){}
        int[] px=pageSizePx(bookPageSizeKey(pageFile.getParentFile()));
        if(px!=null) return px;
        return new int[]{PW,PH}; // old notebooks unchanged
    }
    /** Original PDF page size in points, or null if not stored. */
    int[] pagePoints(File pageFile){
        try{ String t=readText(new File(pageFile.getParent(),baseOf(pageFile)+".meta"),"");
            String[] a=t.trim().split("@");
            if(a.length==2){ String[] p=a[1].split("x");
                if(p.length==2){ int w=Integer.parseInt(p[0]),h=Integer.parseInt(p[1]);
                    if(w>=50&&w<=3000&&h>=50&&h<=3000) return new int[]{w,h}; } }
        }catch(Exception e){}
        return null;
    }
    File bgFile(File pageFile){
        File f=new File(pageFile.getParent(),baseOf(pageFile)+".jpg");
        return f.exists()?f:null;
    }

    // ---------- App 內更新 ----------
    /** Prefilled fixed update source; a blank saved value (old versions let
     *  the user save an empty field) falls back to the default, so nobody
     *  has to type the link. */
    String effectiveUpdateUrl(){
        String u=prefs.getString("updateUrl","");
        if(u==null||u.trim().length()==0) return UPDATE_URL;
        return u.trim();
    }
    static String resolveUrl(String base,String rel){
        if(rel==null) return "";
        rel=rel.trim(); if(rel.length()==0) return "";
        try{ return new URL(new URL(base),rel).toString(); }catch(Exception e){ return rel; }
    }
    /** Where the in-app updater downloads the new APK. */
    static File updateApkFile(){
        File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"YogaNotes");
        return new File(dir,"YogaNotes-update.apk");
    }
    /** Delete a leftover update APK (e.g. after a successful update the
     *  installer is done with it). Best-effort: no storage permission or no
     *  file just means nothing happens. Runs off the UI thread. */
    void cleanupLeftoverUpdate(){
        // Never delete a pending update the installer may still be
        // reading: only clean up once the installed version has caught
        // up with (or passed) the pending one.
        final int pending=prefs==null?0:prefs.getInt("pendingUpdateCode",0);
        if(pending>VERSION_CODE) return;
        new Thread(new Runnable(){public void run(){
            try{ File f=updateApkFile(); if(f.exists()) f.delete();
                if(prefs!=null) prefs.edit().remove("pendingUpdateCode").apply();
            }catch(Throwable e){}
        }}).start();
    }
    void checkUpdate(final boolean manual){
        if(!manual&&powerSave()) return; // 省電：開 app 唔自動查更新
        final String url=effectiveUpdateUrl();
        if(manual) toast("檢查更新緊…");
        new Thread(new Runnable(){public void run(){
            try{
                URLConnection con=new URL(url).openConnection();
                con.setConnectTimeout(8000); con.setReadTimeout(8000);
                if(con instanceof HttpURLConnection){
                    ((HttpURLConnection)con).setInstanceFollowRedirects(true);
                    if(((HttpURLConnection)con).getResponseCode()>=400) throw new Exception("http");
                }
                InputStream in=con.getInputStream();
                ByteArrayOutputStream bo=new ByteArrayOutputStream(); byte[] buf=new byte[4096]; int r;
                while((r=in.read(buf))>0){ bo.write(buf,0,r);
                    if(bo.size()>65536) throw new Exception("too large"); }
                in.close();
                JSONObject j=new JSONObject(bo.toString("UTF-8"));
                final int vc=j.optInt("versionCode",0);
                final String vn=j.optString("versionName",""), notes=j.optString("notes","");
                // direct APK (apkUrl/apk_url) and/or base64-text APK
                // (apkB64Url/apk_b64_url, used by the GitHub update source)
                String direct=j.optString("apkUrl",""); if(direct.length()==0) direct=j.optString("apk_url","");
                String b64=j.optString("apkB64Url",""); if(b64.length()==0) b64=j.optString("apk_b64_url","");
                final String apk=resolveUrl(url,direct), apkB64=resolveUrl(url,b64);
                final String sha=j.optString("sha256","");
                ui.post(new Runnable(){public void run(){
                    if(vc>VERSION_CODE&&(apk.length()>0||apkB64.length()>0)){
                        confirmDialog("有新版本 "+vn,
                            (notes.length()>0?notes+"\n":"")+"而家版本 "+VERSION_NAME+"。下載完會自動彈安裝，唔使去 Play Store。",
                            "下載更新",new Runnable(){public void run(){ downloadUpdate(apk,apkB64,sha,vc,vn); }});
                    } else if(manual) toast("已經係最新版本（"+VERSION_NAME+"）");
                }});
            }catch(final Throwable e){
                if(manual) ui.post(new Runnable(){public void run(){ toast("檢查更新失敗：連唔到更新地址"); }});
            }
        }}).start();
    }
    void downloadUpdate(final String apkUrl,final String apkB64Url,final String sha256,final int expectCode,final String expectName){
        if(checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},2);
            toast("俾咗儲存權限之後，再撳檢查更新"); return;
        }
        final ProgressDialog pd=new ProgressDialog(this);
        pd.setTitle("下載更新"); pd.setMessage("下載緊…"); pd.setCancelable(false); pd.show();
        new Thread(new Runnable(){public void run(){
            File out=null;
            try{
                out=updateApkFile();
                out.getParentFile().mkdirs();
                if(out.exists()) out.delete(); // 清走舊更新檔先下載新嘅
                final boolean useB64=apkUrl.length()==0&&apkB64Url.length()>0;
                URLConnection con=new URL(useB64?apkB64Url:apkUrl).openConnection();
                con.setConnectTimeout(10000); con.setReadTimeout(30000);
                if(con instanceof HttpURLConnection){
                    ((HttpURLConnection)con).setInstanceFollowRedirects(true);
                    if(((HttpURLConnection)con).getResponseCode()>=400) throw new Exception("http");
                }
                final int total=con.getContentLength();
                InputStream in=con.getInputStream();
                FileOutputStream fos=new FileOutputStream(out);
                if(useB64){
                    // GitHub update source stores the APK as base64 text;
                    // stream-decode it straight back to the .apk file.
                    UpdateUtil.decodeBase64Stream(in,fos,total,new UpdateUtil.Progress(){
                        public void onProgress(long read,long tot){
                            if(tot>0) progress(pd,"下載緊… "+(read*100/tot)+"%"); }});
                } else {
                    byte[] buf=new byte[65536]; int r; long done=0;
                    while((r=in.read(buf))>0){ fos.write(buf,0,r); done+=r;
                        if(total>0) progress(pd,"下載緊… "+(done*100/total)+"%"); }
                }
                fos.flush(); try{ fos.getFD().sync(); }catch(Exception e){}
                fos.close(); in.close();
                if(out.length()==0) throw new Exception("empty");
                progress(pd,"驗證緊…");
                if(!UpdateUtil.verifySha256(out,sha256)){
                    out.delete();
                    ui.post(new Runnable(){public void run(){ pd.dismiss();
                        toast("更新檔驗證失敗（SHA-256 唔啱），唔會安裝"); }});
                    return;
                }
                // Verify the downloaded APK really is the promised
                // version before handing it to the installer.
                android.content.pm.PackageInfo ai=getPackageManager()
                    .getPackageArchiveInfo(out.getAbsolutePath(),0);
                if(ai==null||!getPackageName().equals(ai.packageName)
                   ||ai.versionCode!=expectCode||ai.versionCode<=VERSION_CODE
                   ||(expectName!=null&&expectName.length()>0
                      &&!expectName.equals(ai.versionName))){
                    final String got=ai==null?"讀唔到":(ai.versionName+" ("+ai.versionCode+")");
                    out.delete();
                    ui.post(new Runnable(){public void run(){ pd.dismiss();
                        toast("更新檔版本唔啱（下載到 "+got+"，應該係 "
                            +expectName+" ("+expectCode+")），唔會安裝"); }});
                    return;
                }
                prefs.edit().putInt("pendingUpdateCode",expectCode).apply();
                final File apkFile=out;
                ui.post(new Runnable(){public void run(){ pd.dismiss();
                    Intent i=new Intent(Intent.ACTION_INSTALL_PACKAGE);
                    i.setDataAndType(Uri.fromFile(apkFile),"application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE,true);
                    i.putExtra(Intent.EXTRA_RETURN_RESULT,true);
                    try{ startActivityForResult(i,99); }
                    catch(Exception e){
                        try{ Intent v=new Intent(Intent.ACTION_VIEW);
                            v.setDataAndType(Uri.fromFile(apkFile),
                                "application/vnd.android.package-archive");
                            v.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                |Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(v);
                        }catch(Exception e2){ toast("開唔到安裝程式，APK 喺 Download/YogaNotes/"); }
                    }
                }});
            }catch(Throwable e){
                if(out!=null) out.delete();
                ui.post(new Runnable(){public void run(){ try{pd.dismiss();}catch(Exception x){} toast("下載更新失敗，檢查網絡再試"); }});
            }
        }}).start();
    }

    // ---------- Editor (Saber-like floating toolbar) ----------
    static final int[] COLORS={0xFF111111,0xFFFFFFFF,0xFF1450C8,0xFFD9261C,0xFF1A8A3C,0xFFF07D00,0xFF7B2CBF,0xFF7A4A21,0xFF777777,
        0xFFFFE14D,0xFF7ED957,0xFF4DC3FF,0xFFFF8FAB};

    // Per-tool width+colour (Saber): fountain/ball/pencil/highlighter each
    // remember their own; eraser size is already separate (eraserSize).
    // Saber-mapped sizes: Saber page is 1000 units wide, pen base ~5,
    // highlighter much wider. Our A4 page is 1240px, so x1.24: pen ~6.2px
    // (~1.0mm), highlighter ~30px. Nonlinear steps: fine in the middle
    // where handwriting lives, coarser at extremes (old 1..20 linear was
    // hair-thin at the bottom and marker-fat at the top).
    static final float[] PEN_SIZES={1.2f,1.5f,1.8f,2.1f,2.5f,3f,3.5f,4f,4.5f,5f,5.5f,6.2f,7f,8f,9.5f,11f,13f,16f};
    static final float[] HL_SIZES={14f,18f,22f,26f,30f,36f,42f,50f,60f};
    static float[] sizeSteps(int pt){ return pt==PEN_HL?HL_SIZES:PEN_SIZES; }
    static float defaultSize(int pt){
        return pt==PEN_HL?30f:pt==PEN_FOUNTAIN?6.2f:pt==PEN_PENCIL?5.5f:5f; }
    static int nearestStep(int pt,float v){
        float[] a=sizeSteps(pt); int best=0;
        for(int i=1;i<a.length;i++) if(Math.abs(a[i]-v)<Math.abs(a[best]-v)) best=i;
        return best;
    }
    float toolSize(int pt){
        // one-time reset to Saber defaults (v3.8): old range was wrong
        if(!prefs.getBoolean("penSizeV38",false)){
            SharedPreferences.Editor e=prefs.edit().putBoolean("penSizeV38",true);
            for(int t:new int[]{PEN_BALL,PEN_HL,PEN_FOUNTAIN,PEN_PENCIL})
                e.putFloat("penSize_"+t,defaultSize(t));
            e.apply();
        }
        float v=prefs.getFloat("penSize_"+pt,defaultSize(pt));
        float[] a=sizeSteps(pt);
        return Math.max(a[0],Math.min(a[a.length-1],v));
    }
    int toolColor(int pt){
        if(prefs.contains("penColor_"+pt)) return prefs.getInt("penColor_"+pt,0xFF111111);
        // migrate legacy shared colour only to the tool it belonged to
        if(prefs.getInt("penType",PEN_BALL)==pt&&prefs.contains("penColor"))
            return prefs.getInt("penColor",0xFF111111);
        return pt==PEN_HL?0xFFFFE14D:0xFF111111;
    }
    void applyTool(int pt){
        canvas.toolMode=0; canvas.penType=pt;
        canvas.color=toolColor(pt); canvas.baseSize=toolSize(pt);
        prefs.edit().putInt("penType",pt).apply();
    }
    void saveTool(){
        prefs.edit().putFloat("penSize_"+canvas.penType,canvas.baseSize)
            .putInt("penColor_"+canvas.penType,canvas.color)
            .putFloat("penSize",canvas.baseSize)
            .putInt("penColor",canvas.color)
            .putInt("penType",canvas.penType).apply();
    }
    // baseSize is stroke DIAMETER in page px at normal pressure (0.5).
    // A4 page 1240px = 210mm, so mm = px*210/1240. Two decimals under
    // 1mm so 0.40mm does not round-hide the real size.
    static String mmLabel(float px){ float mm=px*210f/1240f;
        return mm<1f?String.format("%.2fmm",mm):String.format("%.1fmm",mm); }
    String toolName(int pt){
        return pt==PEN_FOUNTAIN?"鋼筆":pt==PEN_PENCIL?"鉛筆":
            pt==PEN_HL?"螢光筆":"原子筆";
    }
    void openBook(File b){ openBookAt(b,prefs.getInt("lastPage_"+b.getName(),0)); }
    void openBookAt(final File b,final int startPage){
        long openT0=System.currentTimeMillis();
        // Same book+page reopen (settings back, dark toggle, dialog actions):
        // snapshot viewport/tool before disposing the old canvas.
        if(canvas!=null&&curBook!=null&&curBook.getAbsolutePath().equals(b.getAbsolutePath())
           &&startPage==pageIdx) stashEditor();
        if(canvas!=null){ canvas.flushSave(); canvas.dispose(); canvas=null; }
        // v4.0: editor shell first; page list / paper / name / Notion
        // label are scanned on IO_EXEC (was listPages+paperSpec+bookName
        // on the UI thread in the tap handler). Seed harness (syncLoad)
        // scans inline so screenshots/tests stay deterministic.
        curBook=b; pages=new ArrayList<File>(); pageIdx=Math.max(0,startPage);
        BookInfo cachedInfo=bookInfoCache.get(b.getAbsolutePath());
        curBookName=cachedInfo!=null?cachedInfo.name:"載入緊…";
        curNotionLabel="";
        final int gen=++openGen;
        final EditorState restore=(pendingEditor!=null
            &&pendingEditor.book.equals(b.getAbsolutePath())&&pendingEditor.page==startPage)
            ?pendingEditor:null;
        if(restore!=null) pendingEditor=null;
        toolbarHidden=restore!=null&&restore.hidden;
        FrameLayout rootLay=new FrameLayout(this); editorRoot=rootLay;
        rootLay.setBackgroundColor(C("canvasBg"));
        canvas=new CanvasView(this);
        canvas.paper=prefs.getInt("lastPaper",1); canvas.paperColor=prefs.getInt("lastPaperColor",0);
        canvas.lineH=prefs.getInt("lastLineH",56);
        applyTool(prefs.getInt("penType",PEN_BALL));
        if(restore!=null){ canvas.toolMode=restore.toolMode; canvas.penType=restore.penType;
            canvas.color=restore.color; canvas.baseSize=restore.baseSize;
            canvas.restoreState=restore; }
        rootLay.addView(canvas,new FrameLayout.LayoutParams(-1,-1));
        // ---- Saber layout (v3.0, matching user's screenshot) ----
        pageLocked=restore!=null&&restore.locked; panMode=restore!=null&&restore.pan;
        // top bar: back + title left; print / page grid / overflow right
        LinearLayout bar=row();
        bar.setBackgroundColor(C("surface"));
        bar.setPadding(dp(6),dp(4),dp(6),dp(2));
        bar.addView(iconBtn("back",false,new View.OnClickListener(){public void onClick(View v){
            saveViewport(); canvas.flushSave();
            final File cb=curBook;
            IO_EXEC.execute(new Runnable(){public void run(){
                new File(cb,"thumb.jpg").delete();
                new File(cb,"thumb-dark.jpg").delete(); }});
            THUMB_CACHE.remove(curBook.getAbsolutePath()); showHome(); }}),lp(dp(48),dp(48)));
        titleTv=tv(curBookName,16,C("onSurface"),false);
        titleTv.setSingleLine(true); titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleTv.setPadding(dp(2),0,dp(8),0);
        bar.addView(titleTv,lp(dp(360),-2));
        pageTv=tv("",13,C("onSurfaceVariant"),false);
        bar.addView(pageTv);
        savedTv=tv("",11.5f,C("onSurfaceVariant"),false); savedTv.setPadding(dp(10),0,0,0);
        bar.addView(savedTv,lpw(1));
        bar.addView(iconBtn("print",false,new View.OnClickListener(){public void onClick(View v){ exportDialog(); }}),lp(dp(48),dp(48)));
        bar.addView(iconBtn("grid",false,new View.OnClickListener(){public void onClick(View v){ pagesDialog(); }}),lp(dp(48),dp(48)));
        bar.addView(iconBtn("more",false,new View.OnClickListener(){public void onClick(View v){ editorMenu(); }}),lp(dp(48),dp(48)));
        editorBar=bar;
        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);
        rootLay.addView(bar,bp);
        // zoom indicator below top bar, right (Saber 1.0x)
        zoomTv=tv("1.0x",13,C("onSurfaceVariant"),false);
        FrameLayout.LayoutParams zp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);
        zp.setMargins(0,dp(56),dp(14),0); rootLay.addView(zoomTv,zp);
        // left vertical mini tools: lock / hand pan / expand-fit
        LinearLayout left=col();
        left.addView(iconBtn("unlock",false,new View.OnClickListener(){public void onClick(View v){
            pageLocked=!pageLocked; buildLeftTools();
            toast(pageLocked?"已鎖定頁面位置（唔會拖郁／縮放，照寫得）":"已解鎖頁面"); }}),lp(dp(46),dp(46)));
        left.addView(iconBtn("hand",false,new View.OnClickListener(){public void onClick(View v){
            panMode=!panMode; buildLeftTools();
            toast(panMode?"拖頁模式：筆同手指都拖紙":"寫字模式"); }}),lp(dp(46),dp(46)));
        left.addView(iconBtn("fit",false,new View.OnClickListener(){public void onClick(View v){
            canvas.fit(); canvas.invalidate(); updateZoom(); }}),lp(dp(46),dp(46)));
        leftTools=left;
        FrameLayout.LayoutParams ltp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);
        ltp.setMargins(dp(4),dp(64),0,0); rootLay.addView(left,ltp);
        // bottom: colour dot row + centred tool row (Saber)
        LinearLayout bottom=col();
        bottom.setBackgroundColor(C("surface"));
        bottom.setPadding(0,dp(2),0,dp(6));
        colorRow=row(); colorRow.setGravity(Gravity.CENTER);
        bottom.addView(colorRow);
        buildColorRow();
        toolRow=row(); toolRow.setGravity(Gravity.CENTER);
        toolRow.setPadding(0,dp(4),0,0);
        bottom.addView(toolRow);
        buildToolRow();
        bottomBar=bottom;
        FrameLayout.LayoutParams bbp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
        rootLay.addView(bottom,bbp);
        pagePill=null;
        selBar=buildSelBar(); selBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams sbp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        sbp.setMargins(0,0,0,dp(132)); rootLay.addView(selBar,sbp);
        // bottom sheet: pen size / eraser size / smoothing (long-press tools)
        sheetPanel=buildSheet(null);
        sheetPanel.setVisibility(View.GONE);
        FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(dp(640),-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        sp.setMargins(0,0,0,dp(132)); rootLay.addView(sheetPanel,sp);
        // tiny restore pill, only visible while chrome hidden (fullscreen)
        LinearLayout rb=row(); rb.setBackground(round(C("surfaceContainer"),24));
        rb.setPadding(dp(4),dp(2),dp(4),dp(2)); rb.setElevation(dp(4));
        rb.addView(iconBtn("chevU",false,new View.OnClickListener(){public void onClick(View v){
            setToolbarHidden(false); }}),lp(dp(40),dp(40)));
        rb.setVisibility(View.GONE); restoreBtn=rb;
        FrameLayout.LayoutParams rbp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);
        rbp.setMargins(0,dp(10),dp(12),0); rootLay.addView(rb,rbp);
        setContentView(rootLay);
        if(restore!=null){ buildToolRow(); buildColorRow(); buildLeftTools();
            if(toolbarHidden) setToolbarHidden(true); updateZoom(); }
        maybeShowHints(rootLay);
        final CanvasView openCanvas=canvas;
        Runnable scan=new Runnable(){public void run(){
            final List<File> ps=listPages(b);
            final int[] paper=paperSpec(b);
            final String name=bookName(b);
            final String label=notionLinkLabel(b);
            scanBook(b);
            Runnable apply=new Runnable(){public void run(){
                if(gen!=openGen||canvas!=openCanvas||curBook==null
                   ||!curBook.getAbsolutePath().equals(b.getAbsolutePath())) return;
                pages=ps;
                pageIdx=Math.max(0,Math.min(startPage,pages.size()-1));
                canvas.paper=paper[0]; canvas.lineH=paper[1]; canvas.paperColor=paper.length>2?paper[2]:0;
                curBookName=name; curNotionLabel=label;
                if(titleTv!=null) titleTv.setText(name);
                loadPage();
            }};
            if(syncLoad) apply.run(); else ui.post(apply);
        }};
        if(syncLoad) scan.run(); else IO_EXEC.execute(scan);
        logMainOp("openBookShell",openT0);
    }
    void setToolbarHidden(boolean hide){
        toolbarHidden=hide;
        int vis=hide?View.GONE:View.VISIBLE;
        if(editorBar!=null) editorBar.setVisibility(vis);
        if(bottomBar!=null) bottomBar.setVisibility(vis);
        if(leftTools!=null) leftTools.setVisibility(vis);
        if(zoomTv!=null) zoomTv.setVisibility(vis);
        if(restoreBtn!=null) restoreBtn.setVisibility(hide?View.VISIBLE:View.GONE);
        if(hide&&sheetPanel!=null) sheetPanel.setVisibility(View.GONE);
        if(hide&&selBar!=null) selBar.setVisibility(View.GONE);
        else updateSelBar();
    }
    void updateZoom(){
        if(zoomTv!=null&&canvas!=null)
            zoomTv.setText(String.format("%.1fx",canvas.scale/Math.max(0.01f,canvas.fitScale)));
        saveViewport();
    }
    void buildLeftTools(){
        if(!(leftTools instanceof LinearLayout)) return;
        LinearLayout left=(LinearLayout)leftTools;
        left.removeAllViews();
        left.addView(saberBtn(pageLocked?"lock":"unlock",pageLocked,new View.OnClickListener(){public void onClick(View v){
            pageLocked=!pageLocked; buildLeftTools();
            toast(pageLocked?"已鎖定頁面位置（唔會拖郁／縮放，照寫得）":"已解鎖頁面"); }}),lp(dp(46),dp(46)));
        left.addView(saberBtn("hand",panMode,new View.OnClickListener(){public void onClick(View v){
            panMode=!panMode; buildLeftTools();
            toast(panMode?"拖頁模式：筆同手指都拖紙":"寫字模式"); }}),lp(dp(46),dp(46)));
        left.addView(saberBtn("fit",false,new View.OnClickListener(){public void onClick(View v){
            canvas.fit(); canvas.invalidate(); updateZoom(); }}),lp(dp(46),dp(46)));
    }
    /** Saber colour row: pen colours, waterdrop, highlighter colours. */
    static final int[] PEN_COLORS={0xFFD9261C,0xFFFFFFFF,0xFF2E9E4F,0xFFF07D00,0xFF9B4DCA,
        0xFF111111,0xFF1450C8,0xFF00A8A8,0xFFE84393,0xFF7A4A21};
    static final int[] HL_COLORS={0xFFFFE14D,0xFFFF8FAB,0xFF7ED957,0xFF4DC3FF,0xFFFFB84D,
        0xFFC39BFF,0xFF8CE8D5,0xFFFF6B6B};
    void buildColorRow(){
        if(colorRow==null||canvas==null) return;
        colorRow.removeAllViews();
        for(final int colr:PEN_COLORS) colorRow.addView(colorDot(colr,false),lp(dp(40),dp(40)));
        IconView drop=new IconView("drop",C("onSurfaceVariant"));
        FrameLayout dw=new FrameLayout(this);
        dw.addView(drop,new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER));
        dw.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            applyTool(PEN_HL); buildToolRow(); buildColorRow();
            toast("螢光筆：揀右邊啲色"); }});
        dw.setClickable(true);
        colorRow.addView(dw,lp(dp(36),dp(40)));
        for(final int colr:HL_COLORS) colorRow.addView(colorDot(colr,true),lp(dp(40),dp(40)));
    }
    View colorDot(final int colr,final boolean hl){
        View d=new View(this){
            protected void onDraw(Canvas c){
                Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                boolean sel=canvas.color==colr&&(hl?(canvas.penType==PEN_HL):(canvas.penType!=PEN_HL));
                // dot shows the colour as it appears on the paper now
                // (dark paper: stored black shows white, stored white black)
                p.setColor(displayColor(colr));
                c.drawCircle(getWidth()/2,getHeight()/2,dp(sel?12:10.5f),p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(sel?C("onSurface"):((C("outline")&0x00FFFFFF)|0x66000000));
                p.setStrokeWidth(dp(sel?2.6f:1.2f));
                c.drawCircle(getWidth()/2,getHeight()/2,dp(sel?15:10.5f),p);
            }
        };
        d.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            int target=hl?PEN_HL:(canvas.penType==PEN_HL?PEN_BALL:canvas.penType);
            applyTool(target); canvas.color=colr; saveTool();
            if(canvas.hasSelection()) canvas.recolorSelected();
            buildToolRow(); buildColorRow();
            String hint=darkColorHint(colr); if(hint!=null) toast(hint);
        }});
        d.setContentDescription(colorDesc(colr));
        d.setOnLongClickListener(new View.OnLongClickListener(){public boolean onLongClick(View v){
            toggleSheet(); return true; }});
        d.setClickable(true); d.setLongClickable(true);
        return d;
    }
    void maybeShowHints(final FrameLayout rootLay){
        if(prefs.getBoolean("hintsShown",false)) return;
        prefs.edit().putBoolean("hintsShown",true).apply();
        final LinearLayout card=col();
        card.setBackground(round(C("surfaceContainer"),24));
        card.setPadding(dp(24),dp(18),dp(24),dp(14)); card.setElevation(dp(8));
        card.addView(tv("第一次寫，記住三樣嘢",17,C("onSurface"),true));
        String[] hints={"1. 底部顏色圓點揀色；再撳一次揀緊嘅筆，調粗幼同橡皮大小",
            "2. 手指拖動頁面、雙指縮放；Real Pen 先係寫字，掌托唔會誤觸",
            "3. 撳「⋯」匯入試卷、匯出 PDF／PNG、改底紙同試卷深色"};
        for(String h:hints){ TextView t=tv(h,14.5f,C("onSurfaceVariant"),false);
            t.setPadding(0,dp(8),0,0); card.addView(t); }
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT); btns.setPadding(0,dp(12),0,0);
        btns.addView(pillBtn("知喇，開始寫",C("primary"),C("onPrimary"),
            new View.OnClickListener(){public void onClick(View v){ rootLay.removeView(card); }}));
        card.addView(btns);
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(dp(640),-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        cp.setMargins(dp(16),0,dp(16),dp(84)); rootLay.addView(card,cp);
    }
    /** Saber bottom tool row: fountain, ballpoint, pencil, highlighter,
     *  eraser (big), lasso, shape, image, text, undo, redo, share.
     *  Tap selected pen again (or long-press eraser) for size sheet. */
    void buildToolRow(){
        if(toolRow==null||canvas==null) return;
        toolRow.removeAllViews();
        final int[] pens={PEN_FOUNTAIN,PEN_BALL,PEN_PENCIL,PEN_HL};
        final String[] icons={"fountain","pen","pencil","hl"};
        for(int i=0;i<pens.length;i++){
            final int pt=pens[i];
            boolean sel=canvas.toolMode==0&&canvas.penType==pt;
            FrameLayout b=saberBtn(icons[i],sel,new View.OnClickListener(){public void onClick(View v){
                if(canvas.toolMode==0&&canvas.penType==pt) toggleSheet();
                else{ applyTool(pt); panMode=false;
                    canvas.clearSelection();
                    buildToolRow(); buildColorRow(); buildLeftTools(); }
            }});
            toolRow.addView(b,lp(dp(52),dp(52)));
        }
        FrameLayout er=saberBtn("eraser",canvas.toolMode==1,new View.OnClickListener(){public void onClick(View v){
            if(canvas.toolMode==1) toggleSheet();
            else{ prevPenType=canvas.penType; canvas.toolMode=1; panMode=false; buildToolRow(); buildLeftTools(); } }});
        toolRow.addView(er,lp(dp(58),dp(58)));
        toolRow.addView(saberBtn("lasso",canvas.toolMode==2,new View.OnClickListener(){public void onClick(View v){
            canvas.toolMode=2; panMode=false; buildToolRow(); buildLeftTools();
            toast("套索：圈住筆跡，之後可以拖動／改色／複製"); }}),lp(dp(52),dp(52)));
        toolRow.addView(saberBtn("shape",canvas.toolMode==3,new View.OnClickListener(){public void onClick(View v){
            canvas.toolMode=3; panMode=false; buildToolRow(); buildLeftTools();
            toast("圖形：畫完自動修直線／矩形／圓形"); }}),lp(dp(52),dp(52)));
        toolRow.addView(saberBtn("image",false,new View.OnClickListener(){public void onClick(View v){
            pickInsertImage(); }}),lp(dp(52),dp(52)));
        toolRow.addView(saberBtn("text",canvas.toolMode==4,new View.OnClickListener(){public void onClick(View v){
            canvas.toolMode=4; panMode=false; buildToolRow(); buildLeftTools();
            toast("文字：撳紙面邊度，文字就放邊度"); }}),lp(dp(52),dp(52)));
        toolRow.addView(saberBtn("tape",canvas.toolMode==5,new View.OnClickListener(){public void onClick(View v){
            canvas.toolMode=5; panMode=false; buildToolRow(); buildLeftTools();
            toast("遮答案膠紙：喺答案上面畫一條膠紙遮住；輕撳膠紙顯示／遮返"); }}),lp(dp(52),dp(52)));
        toolRow.addView(saberBtn("undo",false,new View.OnClickListener(){public void onClick(View v){ canvas.undo(); }}),lp(dp(52),dp(52)));
        toolRow.addView(saberBtn("redo",false,new View.OnClickListener(){public void onClick(View v){ canvas.redo(); }}),lp(dp(52),dp(52)));
        toolRow.addView(saberBtn("share",false,new View.OnClickListener(){public void onClick(View v){ exportDialog(); }}),lp(dp(52),dp(52)));
    }
    View buildSheet(final View dot){
        LinearLayout panel=col();
        panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(24),dp(14),dp(24),dp(20)); panel.setElevation(dp(6));
        View handle=new View(this); handle.setBackground(round(C("outline"),2));
        LinearLayout.LayoutParams hp=lp(dp(36),dp(4)); hp.gravity=Gravity.CENTER; hp.setMargins(0,0,0,dp(14));
        panel.addView(handle,hp);
        panel.addView(tv("筆",14,C("onSurfaceVariant"),true));
        final LinearLayout penChips=row(); penChips.setPadding(0,dp(8),0,dp(14));
        panel.addView(penChips);
        final String[] penNames={"原子筆","鋼筆","鉛筆","螢光筆"};
        final int[] penVals={PEN_BALL,PEN_FOUNTAIN,PEN_PENCIL,PEN_HL};
        final Runnable[] rebuild=new Runnable[1];
        rebuild[0]=new Runnable(){public void run(){
            penChips.removeAllViews();
            for(int i=0;i<penNames.length;i++){
                final int v=penVals[i];
                TextView ch=chip(penNames[i],canvas.toolMode==0&&canvas.penType==v,new View.OnClickListener(){
                    public void onClick(View x){ applyTool(v);
                        buildToolRow(); buildColorRow(); refreshSheet(); }});
                LinearLayout.LayoutParams cp=lp(-2,-2); cp.setMargins(0,0,dp(8),0);
                penChips.addView(ch,cp);
            }
        }};
        rebuild[0].run();
        panel.addView(tv("顏色",14,C("onSurfaceVariant"),true));
        LinearLayout colors=row(); colors.setPadding(0,dp(10),0,dp(14));
        for(final int colr:COLORS){
            final View d=new View(this){
                protected void onDraw(Canvas c){
                    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                    p.setColor(displayColor(colr)); c.drawCircle(getWidth()/2,getHeight()/2,dp(15),p);
                    p.setStyle(Paint.Style.STROKE);
                    if(canvas.color==colr){ p.setColor(C("onSurface")); p.setStrokeWidth(dp(2.6f));
                        c.drawCircle(getWidth()/2,getHeight()/2,dp(19),p); }
                    else{ p.setColor((C("outline")&0x00FFFFFF)|0x66000000); p.setStrokeWidth(dp(1.2f));
                        c.drawCircle(getWidth()/2,getHeight()/2,dp(15),p); }
                }
            };
            d.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
                canvas.color=colr; if(canvas.toolMode==1) canvas.toolMode=0;
                saveTool();
                if(canvas.hasSelection()) canvas.recolorSelected();
                buildToolRow(); if(dot!=null) dot.invalidate(); buildColorRow();
                ViewGroup parent=(ViewGroup)v.getParent();
                for(int i=0;i<parent.getChildCount();i++) parent.getChildAt(i).invalidate();
                String hint=darkColorHint(colr); if(hint!=null) toast(hint);
            }});
            d.setContentDescription(colorDesc(colr));
            d.setClickable(true);
            colors.addView(d,lp(dp(44),dp(44)));
        }
        panel.addView(colors);
        LinearLayout sizeRow=row();
        sizeRow.addView(tv("粗幼（"+toolName(canvas.penType)+"）",14,C("onSurfaceVariant"),true),lpw(1));
        sizeLabel=tv(mmLabel(canvas.baseSize),14,C("onSurface"),true);
        sizeRow.addView(sizeLabel);
        panel.addView(sizeRow);
        final float[] steps=sizeSteps(canvas.penType);
        SeekBar sb=new SeekBar(this); tintSeek(sb); sb.setMax(steps.length-1);
        sb.setProgress(nearestStep(canvas.penType,canvas.baseSize));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){
                canvas.baseSize=steps[p];
                sizeLabel.setText(mmLabel(steps[p]));
                saveTool();
            }
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });
        panel.addView(sb);
        panel.addView(tv("橡皮大小（局部擦，唔會成筆刪走）",14,C("onSurfaceVariant"),true));
        final LinearLayout erRow=row(); erRow.setPadding(0,dp(8),0,0);
        panel.addView(erRow);
        final int[] erSizes={14,26,44,70};
        final String[] erNames={"細","中","大","特大"};
        final Runnable[] erRebuild=new Runnable[1];
        erRebuild[0]=new Runnable(){public void run(){
            erRow.removeAllViews();
            for(int i=0;i<erSizes.length;i++){
                final int sz=erSizes[i];
                TextView ch=chip(erNames[i],prefs.getInt("eraserSize",26)==sz,
                    new View.OnClickListener(){public void onClick(View x){
                        prefs.edit().putInt("eraserSize",sz).apply();
                        if(canvas.toolMode!=1) prevPenType=canvas.penType; canvas.toolMode=1; buildToolRow(); erRebuild[0].run(); }});
                LinearLayout.LayoutParams cp2=lp(-2,-2); cp2.setMargins(0,0,dp(8),0);
                erRow.addView(ch,cp2);
            }
        }};
        erRebuild[0].run();
        return panel;
    }
    View buildSelBar(){
        LinearLayout bar=row();
        bar.setBackground(round(C("surfaceContainerHigh"),24));
        bar.setPadding(dp(10),dp(6),dp(10),dp(6)); bar.setElevation(dp(5));
        String[][] acts={{"改色","recolor"},{"複製","copy"},{"貼上","paste"},{"放大","bigger"},{"縮細","smaller"},{"刪除","delete"},{"完成","done"}};
        for(final String[] a:acts){
            TextView b=pillBtn(a[0],0x00000000,C("primary"),new View.OnClickListener(){public void onClick(View v){
                if(a[1].equals("recolor")) canvas.recolorSelected();
                else if(a[1].equals("copy")){ canvas.copySelected(); toast("已複製，撳貼上或者去另一頁貼"); }
                else if(a[1].equals("paste")) canvas.pasteClipboard();
                else if(a[1].equals("bigger")) canvas.scaleSelected(1.2f);
                else if(a[1].equals("smaller")) canvas.scaleSelected(0.83f);
                else if(a[1].equals("delete")) canvas.deleteSelected();
                else canvas.clearSelection();
                updateSelBar();
            }});
            b.setTextSize(14); bar.addView(b);
        }
        return bar;
    }
    void updateSelBar(){
        if(selBar==null||canvas==null) return;
        selBar.setVisibility(canvas.hasSelection()||canvas.hasClipboard()?View.VISIBLE:View.GONE);
    }
    void refreshSheet(){
        if(sheetPanel==null||editorRoot==null) return;
        boolean vis=sheetPanel.getVisibility()==View.VISIBLE;
        ViewGroup.LayoutParams lp=sheetPanel.getLayoutParams();
        editorRoot.removeView(sheetPanel);
        sheetPanel=buildSheet(null);
        sheetPanel.setVisibility(vis?View.VISIBLE:View.GONE);
        editorRoot.addView(sheetPanel,lp);
    }
    void toggleSheet(){
        if(sheetPanel.getVisibility()!=View.VISIBLE) refreshSheet();
        sheetPanel.setVisibility(sheetPanel.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);
    }
    /** Text tool: type text, rendered as a movable page image at tap. */
    void textDialog(final float px,final float py){
        final EditText et=new EditText(this);
        et.setHint("輸入文字"); et.setTextColor(C("onSurface"));
        et.setHintTextColor(C("onSurfaceVariant")); et.setTextSize(18);
        et.setPadding(dp(20),dp(16),dp(20),dp(16));
        new AlertDialog.Builder(this).setTitle("加文字").setView(et)
            .setPositiveButton("放落頁面",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){
                    String t=et.getText().toString().trim();
                    if(t.length()==0) return;
                    try{ canvas.insertText(t,px,py); }
                    catch(Exception e){ toast("加文字失敗"); }
                }})
            .setNegativeButton("取消",null).show();
    }
    void editorMenu(){
        if(pages.isEmpty()){ toast("載入緊，等等先"); return; }
        sheetMenu(curBookName,new String[]{
            "頁面清單","底紙："+(canvas.hasBg?"試卷頁（唔使底紙）":PAPER_NAMES[canvas.paper]),
            "試卷深色："+PDF_DARK_NAMES[pdfDarkMode()],
            "匯入試卷 PDF／圖片","插入圖片落呢頁","匯出…（原色）",
            "同步去 Notion"+curNotionLabel,"呢頁同步去 Notion","呢頁關鍵字（搜尋用）",
            "插入空白頁（呢頁後面）","上一頁","下一頁",
            dark()?"淺色模式":"深色模式","全屏寫字（收起工具列）","設定"},
            new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                if(w==0) pagesDialog();
                else if(w==1) paperDialog();
                else if(w==2) pdfDarkDialog();
                else if(w==3){ canvas.flushSave(); pickImport(REQ_IMPORT_BOOK); }
                else if(w==4) pickInsertImage();
                else if(w==5) exportDialog();
                else if(w==6) syncToNotion(curBook);
                else if(w==7) syncPageToNotion(curBook,pageIdx);
                else if(w==8) pageKeywordsDialog();
                else if(w==9) insertPageAfter();
                else if(w==10) gotoPage(pageIdx-1);
                else if(w==11) gotoPage(pageIdx+1);
                else if(w==12){ canvas.flushSave();
                    prefs.edit().putBoolean("dark",!dark()).apply(); openBookAt(curBook,pageIdx); }
                else if(w==13) setToolbarHidden(true);
                else showSettings(true);
            }});
    }

    void pageKeywordsDialog(){
        if(pages.isEmpty()) return;
        final File kwf=new File(curBook,baseOfStatic(pages.get(pageIdx))+".kw.txt");
        final EditText et=new EditText(this);
        et.setHint("例如：光合作用 photosynthesis"); et.setTextColor(C("onSurface"));
        et.setHintTextColor(C("onSurfaceVariant")); et.setTextSize(17);
        et.setPadding(dp(20),dp(16),dp(20),dp(16));
        IO_EXEC.execute(new Runnable(){public void run(){
            final String old=readText(kwf,"");
            ui.post(new Runnable(){public void run(){ et.setText(old); }}); }});
        new AlertDialog.Builder(this)
            .setTitle("呢頁關鍵字（第 "+(pageIdx+1)+" 頁）")
            .setMessage("手寫字本身未有離線辨識；俾呢頁幾個關鍵字，之後喺主頁搜尋就搵得返呢頁。打字工具打嘅字會自動入索引。")
            .setView(et)
            .setPositiveButton("儲存",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){
                    final String t=et.getText().toString().trim();
                    IO_EXEC.execute(new Runnable(){public void run(){
                        if(t.length()==0) kwf.delete(); else writeText(kwf,t); }});
                    toast("關鍵字已儲存，主頁搜尋搵到呢頁");
                }})
            .setNegativeButton("取消",null).show();
    }
    void pdfDarkDialog(){
        sheetMenu("試卷／紙面深色點變？（只影響睇，匯出照原色）",PDF_DARK_NAMES,
            new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                // 原色 (2) must not force dark UI; smart/invert imply dark on
                SharedPreferences.Editor ed=prefs.edit().putInt("pdfDarkMode",w);
                if(w!=2) ed.putBoolean("dark",true);
                ed.apply();
                canvas.flushSave(); openBookAt(curBook,pageIdx);
                toast(w==0?"智能深色：紙變黑、字變白，彩色圖案保留原色":PDF_DARK_NAMES[w]);
            }});
    }
    void loadPage(){
        if(canvas==null||pages.isEmpty()) return;
        if(canvas.restoreState==null) canvas.restoreState=savedViewport();
        canvas.load(pages.get(pageIdx)); pageTv.setText((pageIdx+1)+" / "+pages.size());
        if(curBook!=null) prefs.edit().putInt("lastPage_"+curBook.getName(),pageIdx).apply(); }
    void gotoPage(int i){ if(i<0||i>=pages.size()||i==pageIdx) return;
        saveViewport(); canvas.flushSave(); canvas.restoreState=null;
        pageIdx=i; loadPage(); }
    void addPage(){ insertPageAfter(); }
    static int pageNum(File f){
        try{ return Integer.parseInt(baseOfStatic(f).substring(1)); }catch(Exception e){ return 0; }
    }
    static String baseOfStatic(File f){ String n=f.getName(); return n.substring(0,n.length()-4); }
    /** Insert a blank page right after the current one, shifting later
     *  page files up by one number (dat/jpg/meta/images/img files). */
    boolean pageOpBusy=false;
    void insertPageAfter(){
        if(pages.isEmpty()||canvas==null){ toast("載入緊，等等先"); return; }
        if(pageOpBusy) return;
        pageOpBusy=true;
        canvas.flushSave();
        final File book=curBook;
        final List<File> snapPages=new ArrayList<File>(pages);
        final int curNum=pageNum(pages.get(pageIdx));
        toast("插入空白頁緊…");
        IO_EXEC.execute(new Runnable(){public void run(){
            awaitSaveBarrierBg(); // in-flight save cannot resurrect/rename-clash
            int newNum=curNum+1;
            List<Integer> nums=new ArrayList<Integer>();
            for(File f:snapPages){ int n=pageNum(f); if(n>=newNum) nums.add(n); }
            Collections.sort(nums,Collections.reverseOrder());
            for(int n:nums){
                String from=String.format("p%04d",n), to=String.format("p%04d",n+1);
                cancelSavesFor(new File(book,from+".dat"));
                File[] fs=book.listFiles();
                if(fs!=null) for(File x:fs){
                    String nm=x.getName();
                    if(nm.equals(from+".dat")||nm.equals(from+".jpg")||nm.equals(from+".meta")
                        ||nm.equals(from+".kw.txt")
                        ||nm.equals(from+".images")||nm.startsWith(from+"_img")){
                        x.renameTo(new File(book,to+nm.substring(from.length())));
                        if(nm.equals(from+".images")){
                            try{ StringBuilder sb=new StringBuilder();
                                BufferedReader br=new BufferedReader(new InputStreamReader(
                                    new FileInputStream(new File(book,to+".images")),"UTF-8"));
                                String ln; while((ln=br.readLine())!=null) sb.append(ln).append("\n");
                                br.close();
                                writeText(new File(book,to+".images"),
                                    sb.toString().replace(from+"_img",to+"_img"));
                            }catch(Exception e){}
                        }
                    }
                }
            }
            final File np=new File(book,String.format("p%04d.dat",newNum));
            try{ np.createNewFile(); }catch(Exception e){}
            int[] npx=pageSizePx(bookPageSizeKey(book));
            if(npx!=null) writeText(new File(book,String.format("p%04d.meta",newNum)),npx[0]+"x"+npx[1]);
            new File(book,"thumb.jpg").delete();
            new File(book,"thumb-dark.jpg").delete();
            final List<File> newPages=listPages(book);
            ui.post(new Runnable(){public void run(){
                pageOpBusy=false;
                if(curBook==null||!curBook.equals(book)||canvas==null) return;
                THUMB_CACHE.remove(book.getAbsolutePath());
                pages=newPages; pageIdx=pages.indexOf(np);
                if(pageIdx<0) pageIdx=0;
                loadPage();
                toast("已喺呢頁後面插入空白頁（第 "+(pageIdx+1)+" 頁）");
            }});
        }});
    }
    void pagesDialog(){
        if(pages.isEmpty()){ toast("載入緊，等等先"); return; }
        final Dialog dlg=new Dialog(this);
        LinearLayout panel=col(); panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(24),dp(20),dp(24),dp(18));
        LinearLayout head=row();
        head.addView(tv("頁面（"+pages.size()+" 頁）",19,C("onSurface"),true),lpw(1));
        head.addView(pillBtn("插入空白頁",C("secondaryContainer"),C("onSecondaryContainer"),
            new View.OnClickListener(){public void onClick(View v){ dlg.dismiss(); insertPageAfter(); }}));
        panel.addView(head);
        ScrollView sv=new ScrollView(this);
        LinearLayout grid=col(); grid.setPadding(0,dp(14),0,0);
        for(int i=0;i<pages.size();i+=4){
            LinearLayout r=row(); r.setGravity(Gravity.TOP);
            for(int j=0;j<4;j++){
                if(i+j<pages.size()){
                    final int idx=i+j;
                    LinearLayout cell=col();
                    cell.setBackground(round(idx==pageIdx?C("secondaryContainer"):C("surface"),14));
                    cell.setPadding(dp(6),dp(6),dp(6),dp(4));
                    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);
                    cp.setMargins(dp(4),dp(4),dp(4),dp(4)); cell.setLayoutParams(cp);
                    final ImageView iv=new ImageView(this);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    iv.setBackground(round(dark()?0xFF222222:0xFFFFFFFF,10));
                    iv.setTag("page:"+pages.get(idx).getAbsolutePath());
                    cell.addView(iv,lp(-1,dp(96)));
                    loadPageThumb(pages.get(idx),iv);
                    TextView lb=tv("第 "+(idx+1)+" 頁"+(idx==pageIdx?"（而家）":""),13,
                        idx==pageIdx?C("onSecondaryContainer"):C("onSurfaceVariant"),idx==pageIdx);
                    lb.setGravity(Gravity.CENTER); lb.setPadding(0,dp(5),0,dp(3));
                    cell.addView(lb);
                    cell.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
                        dlg.dismiss(); gotoPage(idx); }});
                    cell.setClickable(true);
                    r.addView(cell);
                } else r.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            }
            grid.addView(r);
        }
        sv.addView(grid);
        panel.addView(sv,new LinearLayout.LayoutParams(-1,dp(430)));
        LinearLayout btns=row(); btns.setGravity(Gravity.RIGHT); btns.setPadding(0,dp(12),0,0);
        btns.addView(pillBtn("刪除呢頁",0x00000000,0xFFD9261C,new View.OnClickListener(){
            public void onClick(View v){
                dlg.dismiss();
                if(pages.size()<=1){ toast("得一頁，唔刪得"); return; }
                final int delIdx=pageIdx;
                confirmDialog("刪除第 "+(delIdx+1)+" 頁？","呢頁筆跡會冇晒，唔可以還原。","刪除",new Runnable(){public void run(){
                    final File del=pages.get(delIdx);
                    final File book=curBook;
                    cancelSavesFor(del); // pending save must not resurrect it
                    if(canvas!=null&&canvas.pageFile!=null&&canvas.pageFile.equals(del))
                        canvas.cancelPendingSave();
                    IO_EXEC.execute(new Runnable(){public void run(){
                        awaitSaveBarrierBg();
                        del.delete();
                        new File(book,baseOf(del)+".jpg").delete();
                        new File(book,baseOf(del)+".meta").delete();
                        new File(book,baseOf(del)+".images").delete();
                        File[] bf=book.listFiles();
                        if(bf!=null) for(File x:bf) if(x.getName().startsWith(baseOf(del)+"_img")) x.delete();
                        new File(book,"thumb.jpg").delete();
                        new File(book,"thumb-dark.jpg").delete();
                        final List<File> newPages=listPages(book);
                        ui.post(new Runnable(){public void run(){
                            if(curBook==null||!curBook.equals(book)||canvas==null) return;
                            THUMB_CACHE.remove(book.getAbsolutePath());
                            pages=newPages;
                            if(pageIdx>=pages.size()) pageIdx=pages.size()-1;
                            loadPage();
                        }});
                    }});
                }});
            }}));
        btns.addView(pillBtn("關閉",C("primary"),C("onPrimary"),new View.OnClickListener(){
            public void onClick(View v){ dlg.dismiss(); }}));
        panel.addView(btns);
        dlg.setContentView(panel);
        Window win=dlg.getWindow();
        if(win!=null){ win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            WindowManager.LayoutParams a=win.getAttributes(); a.width=dp(920); win.setAttributes(a); }
        dlg.show();
    }
    void loadPageThumb(final File pf,final ImageView iv){
        final String key="page:"+pf.getAbsolutePath()+"@"+pf.lastModified();
        Bitmap hit=THUMB_CACHE.get(key);
        if(hit!=null&&!hit.isRecycled()){ iv.setImageBitmap(hit); return; }
        if(!THUMB_QUEUED.add(key)) return;
        THUMB_EXEC.execute(new Runnable(){public void run(){
            try{
                awaitSaveBarrierBg();
                CanvasView tmp=new CanvasView(MainActivity.this);
                int[] ps=paperSpec(pf.getParentFile()); tmp.paper=ps[0]; tmp.lineH=ps[1];
                final Bitmap bm=tmp.renderBitmapScaled(pf,tmp.readStrokes(pf),tmp.paper,300,dark());
                tmp.dispose();
                THUMB_CACHE.put(key,bm);
                ui.post(new Runnable(){public void run(){
                    if(("page:"+pf.getAbsolutePath()).equals(iv.getTag())) iv.setImageBitmap(bm); }});
            }catch(Throwable e){}
            finally{ THUMB_QUEUED.remove(key); }
        }});
    }
    void paperDialog(){
        if(canvas.hasBg){ toast("呢頁係匯入嘅試卷，唔使底紙"); return; }
        if(paperPanel!=null){ editorRoot.removeView(paperPanel); paperPanel=null; return; }
        LinearLayout panel=col();
        panel.setBackground(round(C("surfaceContainer"),28));
        panel.setPadding(dp(24),dp(18),dp(24),dp(18)); panel.setElevation(dp(8));
        LinearLayout head=row();
        head.addView(tv("揀底紙",19,C("onSurface"),true),lpw(1));
        head.addView(iconBtn("check",false,new View.OnClickListener(){public void onClick(View v){
            editorRoot.removeView(paperPanel); paperPanel=null; }}),lp(dp(48),dp(48)));
        panel.addView(head);
        final LinearLayout grid=col();
        final Runnable[] rebuild=new Runnable[1];
        rebuild[0]=new Runnable(){public void run(){
            grid.removeAllViews();
            for(int r=0;r<(PAPER_NAMES.length+2)/3;r++){
                LinearLayout rowL=row();
                for(int cix=0;cix<3;cix++){
                    final int pat=r*3+cix;
                    if(pat>=PAPER_NAMES.length){ rowL.addView(new View(MainActivity.this),
                        new LinearLayout.LayoutParams(0,1,1)); continue; }
                    LinearLayout cell=col();
                    final boolean sel=canvas.paper==pat;
                    GradientDrawable bg=round(0xFFFFFFFF,12);
                    bg.setStroke(dp(sel?3:1),sel?C("primary"):C("outline"));
                    cell.setBackground(bg); cell.setPadding(dp(6),dp(6),dp(6),dp(4));
                    View prev=new View(MainActivity.this){
                        protected void onDraw(Canvas c){
                            c.save(); c.scale(getWidth()/800f,getHeight()/500f);
                            canvas.drawPaper(c,pat,800,500,canvas.lineH);
                            c.restore();
                        }};
                    cell.addView(prev,lp(-1,dp(86)));
                    TextView nm=tv(PAPER_NAMES[pat],13,sel?C("primary"):C("onSurfaceVariant"),sel);
                    nm.setGravity(Gravity.CENTER); nm.setPadding(0,dp(5),0,dp(3));
                    cell.addView(nm);
                    cell.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
                        canvas.paper=pat;
                        final File bk=curBook; final int lh=canvas.lineH;
                        IO_EXEC.execute(new Runnable(){public void run(){
                            savePaperSpec(bk,pat,lh);
                            new File(bk,"thumb.jpg").delete();
                            new File(bk,"thumb-dark.jpg").delete(); }});
                        canvas.fullRedraw(); rebuild[0].run();
                    }});
                    cell.setClickable(true);
                    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);
                    cp.setMargins(dp(5),dp(5),dp(5),dp(5)); rowL.addView(cell,cp);
                }
                grid.addView(rowL);
            }
        }};
        rebuild[0].run();
        ScrollView gsv=new ScrollView(this);
        gsv.addView(grid);
        panel.addView(gsv,new LinearLayout.LayoutParams(-1,dp(430)));
        // custom templates + line colour
        LinearLayout tplRow=row(); tplRow.setPadding(0,dp(10),0,0);
        tplRow.addView(tv("自訂底紙範本",14,C("onSurfaceVariant"),true),lpw(1));
        tplRow.addView(pillBtn("儲存做範本",C("secondaryContainer"),C("onSecondaryContainer"),
            new View.OnClickListener(){public void onClick(View v){
                final EditText et=new EditText(MainActivity.this);
                et.setHint("範本名"); et.setTextColor(C("onSurface"));
                new AlertDialog.Builder(MainActivity.this).setTitle("儲存做範本").setView(et)
                    .setPositiveButton("儲存",new DialogInterface.OnClickListener(){
                        public void onClick(DialogInterface d,int w){
                            String nm=et.getText().toString().trim();
                            if(nm.length()==0) nm=PAPER_NAMES[canvas.paper]+" "+canvas.lineH;
                            savePaperTemplate(nm,canvas.paper,canvas.lineH,canvas.paperColor);
                            toast("已儲存範本「"+nm+"」"); }})
                    .setNegativeButton("取消",null).show();
            }}));
        panel.addView(tplRow);
        HorizontalScrollView thsv=new HorizontalScrollView(this);
        LinearLayout trow=row();
        for(final String[] tp:paperTemplates()){
            TextView ch=chip(tp[0],false,new View.OnClickListener(){public void onClick(View v){
                try{ canvas.paper=Integer.parseInt(tp[1]);
                    canvas.lineH=Integer.parseInt(tp[2]);
                    canvas.paperColor=(int)Long.parseLong(tp[3],16);
                }catch(Exception e){}
                final File bk=curBook;
                IO_EXEC.execute(new Runnable(){public void run(){
                    savePaperSpec(bk,canvas.paper,canvas.lineH,canvas.paperColor);
                    new File(bk,"thumb.jpg").delete();
                    new File(bk,"thumb-dark.jpg").delete(); }});
                canvas.fullRedraw(); rebuild[0].run();
            }});
            LinearLayout.LayoutParams chp=lp(-2,-2); chp.setMargins(0,dp(6),dp(8),0);
            trow.addView(ch,chp);
        }
        thsv.addView(trow); panel.addView(thsv);
        LinearLayout crow=row(); crow.setPadding(0,dp(10),0,0);
        crow.addView(tv("底紙線色",14,C("onSurfaceVariant"),true),lpw(1));
        final int[] pcols={0,0xFFB9CFE4,0xFF9DBE9C,0xFFE3B7B7,0xFFC9B8E3,0xFF8A8A8A};
        for(final int pc:pcols){
            View dot=new View(this);
            GradientDrawable dg=round(pc==0?0xFFB9CFE4:pc,18);
            if(canvas.paperColor==pc) dg.setStroke(dp(3),C("primary"));
            dot.setBackground(dg); dot.setClickable(true);
            dot.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
                canvas.paperColor=pc;
                final File bk=curBook;
                IO_EXEC.execute(new Runnable(){public void run(){
                    savePaperSpec(bk,canvas.paper,canvas.lineH,pc);
                    new File(bk,"thumb.jpg").delete();
                    new File(bk,"thumb-dark.jpg").delete(); }});
                canvas.fullRedraw(); rebuild[0].run();
            }});
            LinearLayout.LayoutParams dp2=lp(dp(36),dp(36)); dp2.setMargins(dp(6),0,0,0);
            crow.addView(dot,dp2);
        }
        panel.addView(crow);
        LinearLayout srow=row(); srow.setPadding(0,dp(12),0,0);
        srow.addView(tv("線距",14,C("onSurfaceVariant"),true),lpw(1));
        final TextView lhTv=tv(""+canvas.lineH,14,C("onSurface"),true);
        srow.addView(lhTv); panel.addView(srow);
        SeekBar sb=new SeekBar(this); tintSeek(sb); sb.setMax(72); sb.setProgress(canvas.lineH-28);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int prog,boolean u){
                // v4.0: no disk write / dense redraw / grid rebuild per
                // seek tick (that flooded the UI thread); apply on stop
                canvas.lineH=prog+28; lhTv.setText(""+canvas.lineH);
            }
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){
                final File bk=curBook; final int pat=canvas.paper, lh=canvas.lineH;
                IO_EXEC.execute(new Runnable(){public void run(){
                    savePaperSpec(bk,pat,lh);
                    new File(bk,"thumb.jpg").delete();
                    new File(bk,"thumb-dark.jpg").delete(); }});
                canvas.fullRedraw(); rebuild[0].run();
            }
        });
        panel.addView(sb);
        panel.addView(tv("新筆記會自動用返上次揀嘅底紙同線距",12.5f,C("onSurfaceVariant"),false));
        paperPanel=panel;
        FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(dp(900),-2,Gravity.CENTER);
        editorRoot.addView(panel,pp);
    }
    volatile boolean exportCancel=false;
    void exportDialog(){
        if(pages.isEmpty()||canvas==null){ toast("載入緊，等等先"); return; }
        sheetMenu("匯出（照原色，深色只係睇）",new String[]{"呢頁做 PNG","成個筆記本做 PDF","分享呢頁 PNG"},new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface d,int w){
                if(checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                    requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},1); toast("俾咗權限之後再撳匯出"); return;
                }
                canvas.flushSave();
                final int what=w;
                // snapshot isolation: export works on copies, live editing
                // (or page switches) during export cannot corrupt it
                final List<File> snapPages=new ArrayList<File>(pages);
                final int snapIdx=pageIdx, snapPaper=canvas.paper;
                // shallow snapshot on UI (point arrays shared); the deep
                // copy happens on the export thread, not in the tap handler
                final List<Stroke> snapStrokes=canvas.snapshotStrokes(canvas.strokes,false);
                final String exportBase=curBookName.replaceAll("[\\/:*?\"<>|]","_");
                final ProgressDialog pd=new ProgressDialog(MainActivity.this);
                pd.setTitle("匯出緊"); pd.setMessage("準備緊…");
                pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
                pd.setMax(Math.max(1,pages.size())); pd.setCancelable(true);
                exportCancel=false;
                pd.setOnCancelListener(new DialogInterface.OnCancelListener(){
                    public void onCancel(DialogInterface dd){ exportCancel=true; }});
                pd.show();
                new Thread(new Runnable(){public void run(){
                    File out=null;
                    try{
                        awaitSaveBarrierBg(); // disk pages include latest ink
                        // deep-copy points here (background), isolating export
                        List<Stroke> deep=new ArrayList<Stroke>();
                        for(Stroke st:snapStrokes){ Stroke n=copyStrokeMeta(st);
                            for(float[] q:st.pts) n.pts.add(new float[]{q[0],q[1],q[2]});
                            deep.add(n); }
                        final List<Stroke> deepStrokes=deep;
                        File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"YogaNotes"); dir.mkdirs();
                        String base=exportBase;
                        if(what==1){
                            out=uniqueFile(dir,base,".pdf");
                            long expT0=System.currentTimeMillis();
                            exportPdf(out,pd,snapPages,snapPaper);
                            android.util.Log.d("YogaPerf","exportPdf pages="+snapPages.size()
                                +" bytes="+out.length()+" ms="+(System.currentTimeMillis()-expT0));
                        }else{
                            out=uniqueFile(dir,base+"-p"+(snapIdx+1),".png");
                            Bitmap bm=canvas.renderBitmap(snapPages.get(snapIdx),deepStrokes,snapPaper,false);
                            FileOutputStream fos=new FileOutputStream(out);
                            bm.compress(Bitmap.CompressFormat.PNG,100,fos); fos.close(); bm.recycle();
                            if(exportCancel){ out.delete(); throw new Exception("cancelled"); }
                        }
                        final File fout=out;
                        ui.post(new Runnable(){public void run(){ pd.dismiss();
                            if(exportCancel){ fout.delete(); toast("匯出已取消"); return; }
                            if(what==2){
                                Intent i=new Intent(Intent.ACTION_SEND); i.setType("image/png");
                                i.putExtra(Intent.EXTRA_STREAM,Uri.fromFile(fout));
                                startActivity(Intent.createChooser(i,"分享"));
                            } else exportDoneDialog(fout,what==1?"application/pdf":"image/png");
                        }});
                    }catch(final Throwable e){
                        if(out!=null) out.delete();
                        ui.post(new Runnable(){public void run(){ pd.dismiss();
                            toast(exportCancel?"匯出已取消":"匯出失敗："+e.getMessage()); }});
                    }
                }}).start();
            }});
    }
    File uniqueFile(File dir,String base,String ext){
        File f=new File(dir,base+ext); int n=2;
        while(f.exists()) f=new File(dir,base+" ("+(n++)+")"+ext);
        return f;
    }
    void exportDoneDialog(final File f,final String mime){
        confirmDialog3("已匯出","Download/YogaNotes/"+f.getName()+"（"+fmtSize(f.length())+"）",
            "分享","開啟",
            new Runnable(){public void run(){
                Intent i=new Intent(Intent.ACTION_SEND); i.setType(mime);
                i.putExtra(Intent.EXTRA_STREAM,Uri.fromFile(f));
                try{ startActivity(Intent.createChooser(i,"分享")); }
                catch(Exception e){ toast("開唔到分享"); } }},
            new Runnable(){public void run(){
                Intent i=new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(Uri.fromFile(f),mime);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try{ startActivity(i); }catch(Exception e){ toast("冇 app 開到，檔案喺 Download/YogaNotes/"); } }});
    }
    /** PDF page size in points: imported pages keep their original PDF
     *  points; blank pages scale to A4 (595x842 / 842x595) proportionally. */
    int[] exportPoints(File pf,int[] sz){
        int[] pt=pagePoints(pf);
        if(pt!=null) return pt;
        String key=bookPageSizeKey(pf.getParentFile());
        int[] px=pageSizePx(key);
        if(px!=null&&px[0]==sz[0]&&px[1]==sz[1]) return pageSizePt(key);
        boolean land=sz[0]>=sz[1];
        float sc=Math.min((land?842f:595f)/sz[0],(land?595f:842f)/sz[1]);
        return new int[]{Math.max(50,Math.round(sz[0]*sc)),Math.max(50,Math.round(sz[1]*sc))};
    }
    /** Fast PDF export: strokes are vector paths drawn straight into the
     *  PdfDocument canvas (page size in points, drawing scaled from page
     *  pixels). Dense pages rasterise at ~175dpi (vector would balloon).
     *  Snapshot-isolated: works on copied page list + strokes read from
     *  disk after a flush; displayMode is a parameter, never mutated.
     *  Background thread + progress + cancel; temp file, cancel-safe. */
    /** Normal export: NO compression, ever -- full vector ink and full
     *  photo quality regardless of file size (v5.0 rule). Compression
     *  exists ONLY in the Notion sync path (compress=true below). */
    void exportPdf(File out,final ProgressDialog pd,List<File> snapPages,int snapPaper) throws Exception{
        exportPdf(out,pd,snapPages,snapPaper,0,0,0,false);
    }
    /** simplifyEps>0: RDP-simplify stroke points (page px) for export
     *  only -- stored ink untouched. bgMaxW>0: decode exam/photo
     *  backgrounds downscaled to that width. rasterDpi>0: rasterise
     *  pages at that dpi. All three are Notion-sync-only compression;
     *  compress=false ignores them and always writes full quality. */
    void exportPdf(File out,final ProgressDialog pd,List<File> snapPages,int snapPaper,int rasterDpi,float simplifyEps,int bgMaxW,boolean compress) throws Exception{
        if(!compress){ rasterDpi=0; simplifyEps=0; bgMaxW=0; }
        File tmp=new File(out.getParent(),out.getName()+".tmp");
        PdfDocument doc=new PdfDocument();
        Paint ep=new Paint(Paint.ANTI_ALIAS_FLAG);
        ep.setStrokeCap(Paint.Cap.ROUND); ep.setStrokeJoin(Paint.Join.ROUND);
        try{
            for(int i=0;i<snapPages.size();i++){
                if(exportCancel) throw new Exception("cancelled");
                final int fi=i, fcount=snapPages.size();
                if(pd!=null) ui.post(new Runnable(){public void run(){
                    pd.setProgress(fi); pd.setMessage("匯出緊第 "+(fi+1)+" / "+fcount+" 頁…"); }});
                File pf=snapPages.get(i);
                int[] sz=pageSize(pf);
                int[] pt=exportPoints(pf,sz);
                List<Stroke> st=canvas.readStrokes(pf);
                if(simplifyEps>0) st=simplifyForExport(st,simplifyEps);
                PdfDocument.PageInfo info=new PdfDocument.PageInfo.Builder(pt[0],pt[1],i+1).create();
                PdfDocument.Page pg=doc.startPage(info);
                Canvas c=pg.getCanvas();
                long totalPts=0; for(Stroke x:st) totalPts+=x.pts.size();
                // dense-page rasterising is compression: Notion path only.
                // Normal export stays vector however dense the page is.
                if(compress&&(rasterDpi>0||(simplifyEps<=0&&(totalPts>25000||st.size()>800))
                        ||totalPts>120000)){
                    // dense/compressed: raster at dpi of the point size
                    int dpi=rasterDpi>0?rasterDpi:200;
                    int tw=Math.max(200,Math.min(2600,Math.round(pt[0]*dpi/72f)));
                    Bitmap bm=canvas.renderBitmapScaled(pf,st,snapPaper,tw);
                    c.drawBitmap(bm,null,new Rect(0,0,pt[0],pt[1]),
                        canvas.filterPaint);
                    bm.recycle();
                    doc.finishPage(pg); continue;
                }
                c.save(); c.scale((float)pt[0]/sz[0],(float)pt[1]/sz[1]);
                File bg=bgFile(pf);
                boolean drewBg=false;
                if(bg!=null){ BitmapFactory.Options bo=new BitmapFactory.Options();
                    bo.inPreferredConfig=Bitmap.Config.ARGB_8888; // photo quality
                    if(bgMaxW>0){ bo.inJustDecodeBounds=true;
                        BitmapFactory.decodeFile(bg.getAbsolutePath(),bo);
                        bo.inJustDecodeBounds=false; bo.inSampleSize=1;
                        while(bo.outWidth/bo.inSampleSize>bgMaxW*2) bo.inSampleSize*=2; }
                    Bitmap b=null;
                    try{ b=BitmapFactory.decodeFile(bg.getAbsolutePath(),bo); }
                    catch(OutOfMemoryError oom){ bo.inSampleSize=2;
                        b=BitmapFactory.decodeFile(bg.getAbsolutePath(),bo); }
                    if(b!=null&&bgMaxW>0&&b.getWidth()>bgMaxW){
                        Bitmap sc=Bitmap.createScaledBitmap(b,bgMaxW,
                            Math.max(1,b.getHeight()*bgMaxW/b.getWidth()),true);
                        if(sc!=b){ b.recycle(); b=sc; } }
                    if(b!=null){ c.drawBitmap(b,null,new Rect(0,0,sz[0],sz[1]),
                        canvas.filterPaint); b.recycle(); drewBg=true; } }
                if(!drewBg) canvas.drawPaper(c,snapPaper,sz[0],sz[1],
                    paperSpec(pf.getParentFile())[1],false);
                for(PageImage im:canvas.readImages(pf)){
                    BitmapFactory.Options io=new BitmapFactory.Options();
                    if(bgMaxW>0){ io.inJustDecodeBounds=true;
                        BitmapFactory.decodeFile(new File(pf.getParent(),im.file).getAbsolutePath(),io);
                        io.inJustDecodeBounds=false; io.inSampleSize=1;
                        while(io.outWidth/io.inSampleSize>bgMaxW) io.inSampleSize*=2; }
                    Bitmap b=BitmapFactory.decodeFile(new File(pf.getParent(),im.file).getAbsolutePath(),io);
                    if(b!=null&&bgMaxW>0&&b.getWidth()>bgMaxW){
                        Bitmap sc=Bitmap.createScaledBitmap(b,bgMaxW,
                            Math.max(1,b.getHeight()*bgMaxW/b.getWidth()),true);
                        if(sc!=b){ b.recycle(); b=sc; } }
                    if(b!=null){ c.drawBitmap(b,null,new RectF(im.x,im.y,im.x+im.w,im.y+im.h),
                        canvas.filterPaint); b.recycle(); }
                }
                RectF hlBox=null;
                for(Stroke x:st) if(x.tool==PEN_HL){ x.ensureBBox();
                    RectF r=new RectF(x.minX,x.minY,x.maxX,x.maxY);
                    if(hlBox==null) hlBox=r; else hlBox.union(r); }
                if(hlBox!=null){
                    hlBox.inset(-40,-40);
                    Paint layerPaint=new Paint(); layerPaint.setAlpha(96);
                    int layer=c.saveLayer(hlBox,layerPaint,Canvas.ALL_SAVE_FLAG);
                    for(Stroke x:st) if(x.tool==PEN_HL) canvas.drawStroke(c,x,false,ep);
                    c.restoreToCount(layer);
                }
                for(Stroke x:st) if(x.tool!=PEN_HL&&x.layer!=LAYER_TAPE) canvas.drawStroke(c,x,false,ep);
                for(Stroke x:st) if(x.layer==LAYER_TAPE) canvas.drawStroke(c,x,false,ep); // tape shown as tape
                c.restore();
                doc.finishPage(pg);
            }
            if(pd!=null) ui.post(new Runnable(){public void run(){
                pd.setMessage("寫入檔案…"); }});
            FileOutputStream fos=new FileOutputStream(tmp); doc.writeTo(fos); fos.close();
        }finally{ doc.close(); }
        if(exportCancel){ tmp.delete(); throw new Exception("cancelled"); }
        if(!tmp.renameTo(out)){ tmp.delete(); throw new Exception("寫唔到檔案（儲存空間不足？）"); }
    }
    /** Export-only stroke simplification (RDP, eps in page px), used
     *  ONLY for Notion-sync compression. Returns copies; stored ink is
     *  never mutated. No stroke thinning (v5.0):
     *  - pressure peaks are kept as real points (local maxima), so the
     *    widest part of the stroke survives simplification;
     *  - velocity thinning is disabled on the copy (noVelocity) and
     *    radius smoothing is off, so densified points cannot thin ink;
     *  - a small radius compensation offsets RDP corner-cutting.
     *  Verified in tests: rendered ink width within ~2% of original. */
    List<Stroke> simplifyForExport(List<Stroke> src,float eps){
        List<Stroke> out=new ArrayList<Stroke>(src.size());
        for(Stroke x:src){
            int n=x.pts.size();
            if(n<8||x.layer==LAYER_TAPE){ out.add(x); continue; }
            boolean[] keep=new boolean[n]; keep[0]=keep[n-1]=true;
            simplifyRecExport(x.pts,0,n-1,eps,keep,0);
            // preserve pressure peaks: local maxima with real prominence
            for(int i=1;i<n-1;i++){
                float pr=x.pts.get(i)[2];
                if(pr<0.35f) continue;
                boolean peak=true; float lo=pr;
                for(int k=Math.max(0,i-6);k<=Math.min(n-1,i+6);k++){
                    float pk=x.pts.get(k)[2];
                    if(pk>pr+0.001f){ peak=false; break; }
                    if(pk<lo) lo=pk;
                }
                if(peak&&pr-lo>0.07f) keep[i]=true;
            }
            Stroke c=copyStrokeMeta(x);
            // densify RDP polyline so the outline renderer sees even
            // spacing like real pen input; step grows on very long
            // strokes so the outline stride never skips kept peaks
            float totalLen=0; float[] prevK=null;
            for(int i=0;i<n;i++) if(keep[i]){ float[] q=x.pts.get(i);
                if(prevK!=null) totalLen+=(float)Math.hypot(q[0]-prevK[0],q[1]-prevK[1]);
                prevK=q; }
            float origLen=0;
            for(int i=1;i<n;i++){ float[] a2=x.pts.get(i-1),b2=x.pts.get(i);
                origLen+=(float)Math.hypot(b2[0]-a2[0],b2[1]-a2[1]); }
            // never densify finer than the original sampling: sparse
            // strokes would grow instead of shrinking the PDF
            float step=Math.max(6f,Math.max(totalLen/420f,origLen/(n-1)));
            float[] prev=null;
            for(int i=0;i<n;i++) if(keep[i]){
                float[] q=x.pts.get(i);
                if(prev!=null){
                    float d=(float)Math.hypot(q[0]-prev[0],q[1]-prev[1]);
                    int steps=(int)(d/step);
                    for(int k=1;k<steps;k++){ float t=(float)k/steps;
                        c.pts.add(new float[]{prev[0]+(q[0]-prev[0])*t,
                            prev[1]+(q[1]-prev[1])*t,
                            prev[2]+(q[2]-prev[2])*t}); }
                }
                c.pts.add(q); prev=q;
            }
            if(c.pts.size()<2){ out.add(x); continue; }
            c.noStream=true; c.noVelocity=true;
            c.radiusComp=Math.max(-0.11f,Math.min(0.22f,eps*0.06f-0.14f)); // tuned: ink area within ~2%
            c.ensureBBox(); out.add(c);
        }
        return out;
    }
    void simplifyRecExport(List<float[]> pts,int a,int b,float eps,boolean[] keep,int depth){
        if(b<=a+1||depth>48) return;
        float[] A=pts.get(a), B=pts.get(b);
        float dx=B[0]-A[0], dy=B[1]-A[1];
        float len=(float)Math.sqrt(dx*dx+dy*dy);
        float maxD=-1; int maxI=-1;
        for(int i=a+1;i<b;i++){
            float[] q=pts.get(i);
            float d=len<0.001f?(float)Math.hypot(q[0]-A[0],q[1]-A[1])
                :Math.abs(dy*q[0]-dx*q[1]+B[0]*A[1]-B[1]*A[0])/len;
            if(d>maxD){ maxD=d; maxI=i; }
        }
        if(maxD>eps&&maxI>0){ keep[maxI]=true;
            simplifyRecExport(pts,a,maxI,eps,keep,depth+1);
            simplifyRecExport(pts,maxI,b,eps,keep,depth+1); }
    }
    /** Old bitmap export, kept for before/after timing harness only. */
    void exportPdfOldBitmap(File out) throws Exception{
        PdfDocument doc=new PdfDocument();
        for(int i=0;i<pages.size();i++){
            List<Stroke> st=canvas.readStrokes(pages.get(i));
            Bitmap bm=canvas.renderBitmap(pages.get(i),st,canvas.paper);
            PdfDocument.PageInfo info=new PdfDocument.PageInfo.Builder(bm.getWidth(),bm.getHeight(),i+1).create();
            PdfDocument.Page pg=doc.startPage(info);
            pg.getCanvas().drawBitmap(bm,0,0,null);
            doc.finishPage(pg); bm.recycle();
        }
        FileOutputStream fos=new FileOutputStream(out); doc.writeTo(fos); fos.close(); doc.close();
    }

    // ---------- 智能深色 (smart dark for imported PDF/image backgrounds) ----------
    // Saber inverts every channel: coloured diagrams become negatives.
    // Here: low-saturation pixels (paper/text/grey) invert lightness
    // (white paper -> near black, black text -> white); saturated pixels
    // (diagrams/photos) keep their hue, lightness is compressed into a
    // range that sits on black, so colours stay recognisable.
    // Applied once to the decoded background bitmap (never per frame),
    // via a 15-bit (5/5/5) LUT: 32768 entries computed once, then lookup.
    static int[] smartLut=null, invertLut=null;
    static int hslToRgb(float h,float sat,float l){
        float c=(1-Math.abs(2*l-1))*sat;
        float x=c*(1-Math.abs((h/60f)%2-1));
        float m=l-c/2, r=0,g=0,b=0;
        if(h<60){r=c;g=x;} else if(h<120){r=x;g=c;} else if(h<180){g=c;b=x;}
        else if(h<240){g=x;b=c;} else if(h<300){r=x;b=c;} else {r=c;b=x;}
        return 0xFF000000|((int)((r+m)*255)<<16)|((int)((g+m)*255)<<8)|(int)((b+m)*255);
    }
    static int smartPixel(int r,int g,int b){
        int mx=Math.max(r,Math.max(g,b)), mn=Math.min(r,Math.min(g,b));
        float l=(mx+mn)/510f;
        float d=(mx-mn)/255f;
        float sat=d<0.001f?0:(l<0.5f? d/(2*l+0.001f) : d/(2-2*l+0.001f));
        // paper / text / grey / anti-alias edge pixels: invert lightness.
        // Near-white and near-black are grey regardless of JPEG-chroma
        // noise, which used to leave coloured confetti along text edges.
        if(sat<0.22f||l>0.86f||l<0.10f){
            int v=Math.max(8,Math.min(245,(int)((1-l)*255)));
            return 0xFF000000|(v<<16)|(v<<8)|v;
        }
        float h;
        if(mx==r) h=60*(((g-b)/255f)/d); else if(mx==g) h=60*((b-r)/255f/d)+120;
        else h=60*((r-g)/255f/d)+240;
        if(h<0) h+=360;
        // blend zone so near-grey colours do not jump: mix factor by saturation
        float t=Math.min(1f,(sat-0.22f)/0.22f);
        // lightness floor lifted: dark saturated colours (labels, dark
        // blue/red ink) stay readable on black, and white text printed on
        // a saturated label (inverted to near-black) contrasts with the
        // lifted label background instead of vanishing into it
        float nl=Math.min(0.52f,0.26f+0.30f*l);
        float ns=Math.min(0.85f,sat*1.05f+0.03f);
        int col=hslToRgb(h,ns,nl);
        int grey=Math.max(8,Math.min(245,(int)((1-l)*255)));
        int cr=(col>>16)&255, cg=(col>>8)&255, cb=col&255;
        cr=(int)(grey+(cr-grey)*t); cg=(int)(grey+(cg-grey)*t); cb=(int)(grey+(cb-grey)*t);
        return 0xFF000000|(cr<<16)|(cg<<8)|cb;
    }
    static int[] darkLut(boolean smart){
        if(smart&&smartLut!=null) return smartLut;
        if(!smart&&invertLut!=null) return invertLut;
        int[] lut=new int[32768];
        for(int i=0;i<32768;i++){
            int r=((i>>10)&31)*255/31, g=((i>>5)&31)*255/31, b=(i&31)*255/31;
            lut[i]=smart?smartPixel(r,g,b):(0xFF000000|((255-r)<<16)|((255-g)<<8)|(255-b));
        }
        if(smart) smartLut=lut; else invertLut=lut;
        return lut;
    }
    /** mode: 0 智能深色, 1 反轉色 (Saber式), 2 原色. In-place, row chunks. */
    static Bitmap transformDark(Bitmap bm,int mode){
        if(bm==null||mode==2) return bm;
        if(!bm.isMutable()){ Bitmap cp=bm.copy(Bitmap.Config.ARGB_8888,true);
            if(cp==null) return bm; bm.recycle(); bm=cp; }
        int[] lut=darkLut(mode==0);
        int w=bm.getWidth(), h=bm.getHeight();
        int[] px=new int[w*h];
        bm.getPixels(px,0,w,0,0,w,h);
        for(int i=0;i<px.length;i++){
            int v=px[i];
            int r5=Math.min(31,(((v>>16)&255)+4)>>3);
            int g5=Math.min(31,(((v>>8)&255)+4)>>3);
            int b5=Math.min(31,((v&255)+4)>>3);
            px[i]=lut[(r5<<10)|(g5<<5)|b5];
        }
        bm.setPixels(px,0,w,0,0,w,h);
        return bm;
    }
    int pdfDarkMode(){ return prefs.getInt("pdfDarkMode",0); }
    static final String[] PDF_DARK_NAMES={"智能深色（圖案唔變負片）","反轉色（Saber式）","原色（唔變）"};
    /** Stored colour is the light-paper / export colour. Palette dots and
     *  strokes on dark paper show displayColor(): stored black appears
     *  white, stored white appears black. Export always uses stored. */
    String darkColorHint(int colr){
        if(!dark()||pdfDarkMode()==2) return null;
        if(colr==0xFF111111) return "黑色：深色紙面顯示白色，匯出係黑色";
        if(colr==0xFFFFFFFF) return "白色：深色紙面顯示黑色，匯出係白色";
        return null;
    }
    String colorDesc(int colr){
        String h=darkColorHint(colr);
        return h!=null?h:String.format("顏色 #%06X",colr&0xFFFFFF);
    }
    /** Ink colour on dark paper: same rule as background. */
    int displayColor(int argb){
        if(!dark()||pdfDarkMode()==2) return argb;
        int r=(argb>>16)&255,g=(argb>>8)&255,b=argb&255;
        if(r<=0x22&&g<=0x22&&b<=0x22) return (argb&0xFF000000)|0x00FFFFFF;
        if(r>=0xF0&&g>=0xF0&&b>=0xF0) return (argb&0xFF000000)|0x00111111;
        int out=pdfDarkMode()==0?smartPixel(r,g,b)
            :(0xFF000000|((255-r)<<16)|((255-g)<<8)|(255-b));
        return (argb&0xFF000000)| (out&0x00FFFFFF);
    }

    static class PageImage{
        String file; float x,y,w,h; Bitmap bmp; boolean darkDone=false;
        PageImage(String f,float x,float y,float w,float h){file=f;this.x=x;this.y=y;this.w=w;this.h=h;}
        PageImage copy(){ return new PageImage(file,x,y,w,h); }
    }
    class CanvasView extends View{
        List<Stroke> strokes=new ArrayList<Stroke>();
        List<Object[]> undoStack=new ArrayList<Object[]>(), redoStack=new ArrayList<Object[]>();
        int toolMode=0; //0 pen 1 eraser 2 lasso 3 shape
        List<Stroke> selected=new ArrayList<Stroke>();
        List<PageImage> images=new ArrayList<PageImage>(), selImages=new ArrayList<PageImage>();
        List<float[]> lassoPts=null; boolean movingSel=false; float moveStartX,moveStartY,dragDX,dragDY;
        RectF selBounds=null;
        int penType=PEN_BALL, color=0xFF111111, paper=1, lineH=56, paperColor=0; float baseSize=4;
        Bitmap cache, hlCache; Canvas cacheCanvas, hlCanvas;
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint shadowPaint=new Paint(Paint.ANTI_ALIAS_FLAG); Paint hlAlphaPaint=new Paint(); boolean displayMode=true;
        int pageW=PW, pageH=PH; Bitmap bgBmp=null; boolean hasBg=false; float pressureCurve=0.85f;
        float scale=1, offX=0, offY=0, fitScale=1; boolean fitted=false;
        EditorState restoreState=null;
        Stroke cur=null; int activePointer=-1; boolean stylusNear=false; long stylusTime=0;
        float lastX,lastY,lastDist=0,smoothX,smoothY,lastMidX,lastMidY; int curFeel=0,curSmooth=0,hlDrawn=0; boolean panning=false,hasSmooth=false,panStylus=false,pinching=false; int pinchId0=-1,pinchId1=-1;
        File pageFile;
        boolean loading=false, disposed=false, bgOwned=true;
        int loadGen=0; java.util.concurrent.CountDownLatch loadLatch=null;
        boolean erasing=false, eraseSnapTaken=false; float eraserX=-1,eraserY=-1;
        // v5.0 tape tap / shape-hold / scratch-erase state
        Stroke tapeTapCand=null; float tapeDownX,tapeDownY; long tapeDownTime=0;
        boolean tapeTapFinger=false, curSnapped=false, scratchDone=false;
        float holdAnchorX,holdAnchorY; long holdSince=0;
        final Runnable shapeHoldCheck=new Runnable(){public void run(){
            tryShapeHoldSnap(); }};
        // debug overlay state
        int dbgTool=-1, dbgButton=0; float dbgPressure=0, dbgTilt=0, dbgRawX=0, dbgRawY=0;
        long[] dbgSamples=new long[64]; int dbgSampleIdx=0;
        // reusable draw objects: zero allocation in onDraw/drawStroke hot path
        Paint lassoPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Path lassoPath=new Path(); RectF tmpRect=new RectF();
        Path curPath=new Path();
        Paint textPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint filterPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
        Paint clearPaint=new Paint();
        CanvasView(Context c){ super(c);
            paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND); paint.setStyle(Paint.Style.STROKE);
            lassoPaint.setStyle(Paint.Style.STROKE); lassoPaint.setColor(0xFF006A6A);
            lassoPaint.setPathEffect(new DashPathEffect(new float[]{14,10},0));
            clearPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR)); }
        // one-entry cache of the transformed background: flipping back to
        // a page (or toggling dark) does not re-decode/re-transform
        int redrawGen=0; boolean redrawPosted=false, decodingImages=false;
        int strokeGen=0; // bumped on every ink mutation (save/insert)
        /** Shallow stroke snapshot for background rendering/saving: new
         *  Stroke + copied point-list (point arrays are immutable once
         *  added, except selection move/scale which re-render after). */
        List<Stroke> snapshotStrokes(List<Stroke> src,boolean excludeCur){
            List<Stroke> copy=new ArrayList<Stroke>(src.size());
            for(Stroke st:src){ if(excludeCur&&st==cur) continue;
                Stroke n=copyStrokeMeta(st);
                n.pts.addAll(st.pts); copy.add(n); }
            return copy;
        }
        List<PageImage> snapshotImages(List<PageImage> src){
            List<PageImage> copy=new ArrayList<PageImage>(src.size());
            for(PageImage im:src){ PageImage n=im.copy();
                n.bmp=im.bmp; n.darkDone=im.darkDone; copy.add(n); }
            return copy;
        }
        /** Render page caches into fresh bitmaps. Safe on a background
         *  thread (software bitmap canvas, local Paint, snapshot data);
         *  the UI only swaps the finished bitmaps in. No decode here:
         *  images without a bitmap are skipped and decoded separately. */
        Bitmap[] renderCaches(List<Stroke> st,List<PageImage> imgs,int w,int h){
            Bitmap c1=null,c2=null;
            try{
                c1=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                c2=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            }catch(OutOfMemoryError e){
                THUMB_CACHE.evictAll();
                if(c1==null) c1=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                if(c2==null) c2=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            }
            Canvas cc=new Canvas(c1), hc=new Canvas(c2);
            Paint fp=new Paint(Paint.ANTI_ALIAS_FLAG);
            for(PageImage im:imgs){
                if(im.bmp!=null&&!im.bmp.isRecycled())
                    cc.drawBitmap(im.bmp,null,
                        new RectF(im.x,im.y,im.x+im.w,im.y+im.h),filterPaint);
            }
            for(Stroke x:st) if(x.tool==PEN_HL) drawStroke(hc,x,true,fp);
            for(Stroke x:st) if(x.tool!=PEN_HL&&x.layer!=LAYER_TAPE) drawStroke(cc,x,true,fp);
            for(Stroke x:st) if(x.layer==LAYER_TAPE) drawStroke(cc,x,true,fp); // tape layer on top
            return new Bitmap[]{c1,c2};
        }
        void swapCaches(Bitmap[] nc){
            if(cache!=null&&cache!=nc[0]) cache.recycle();
            if(hlCache!=null&&hlCache!=nc[1]) hlCache.recycle();
            cache=nc[0]; cacheCanvas=new Canvas(cache);
            hlCache=nc[1]; hlCanvas=new Canvas(hlCache);
        }
        /** Decode any page images that have no bitmap yet, off UI, then
         *  redraw. This is the ONLY path that fills im.bmp after load;
         *  onDraw/fullRedraw never decode (v4.0). */
        void decodeMissingImages(){
            if(decodingImages||pageFile==null) return;
            boolean any=false;
            for(PageImage im:images) if(im.bmp==null){ any=true; break; }
            if(!any) return;
            decodingImages=true;
            final File pf=pageFile; final int gen=loadGen;
            final List<PageImage> targets=new ArrayList<PageImage>();
            for(PageImage im:images) if(im.bmp==null) targets.add(im);
            IO_EXEC.execute(new Runnable(){public void run(){
                // restore any .trash-renamed files first (undo of delete)
                try{ File[] fs=pf.getParentFile().listFiles();
                    if(fs!=null) for(PageImage im:targets){
                        File orig=new File(pf.getParent(),im.file);
                        if(!orig.exists()) for(File x:fs)
                            if(x.getName().startsWith(im.file+".trash")){
                                x.renameTo(orig); break; }
                    }
                }catch(Exception e){}
                final boolean dk=dark(); final int dm=pdfDarkMode();
                for(PageImage im:targets){
                    Bitmap bm=BitmapFactory.decodeFile(
                        new File(pf.getParent(),im.file).getAbsolutePath());
                    if(bm!=null&&dk&&!im.darkDone){ bm=transformDark(bm,dm); im.darkDone=true; }
                    im.bmp=bm;
                }
                ui.post(new Runnable(){public void run(){
                    decodingImages=false;
                    if(gen==loadGen&&!disposed&&pf.equals(pageFile)) fullRedraw();
                }});
            }});
        }
        void load(final File f){
            long t0=System.currentTimeMillis();
            pressureCurve=prefs.getBoolean("pressureStrong",true)?1.25f:1.0f;
            pageFile=f; undoStack.clear(); redoStack.clear(); fitted=false;
            selected.clear(); selImages.clear(); selBounds=null; updateSelBar();
            strokes=new ArrayList<Stroke>(); images=new ArrayList<PageImage>();
            hasBg=false;
            if(bgBmp!=null&&bgOwned) bgBmp.recycle();
            bgBmp=null; bgOwned=true;
            // drop old caches now: placeholder paper shows while the
            // background thread reads/decodes/renders (no UI disk IO,
            // no UI decode, no dense fullRedraw on the main thread)
            if(cache!=null){ cache.recycle(); cache=null; cacheCanvas=null; }
            if(hlCache!=null){ hlCache.recycle(); hlCache=null; hlCanvas=null; }
            if(hlOverlay!=null){ hlOverlay.recycle(); hlOverlay=null;
                hlOverlayCanvas=null; hlOverlayDirty=null; }
            loading=true;
            final int gen=++loadGen; redrawGen++;
            final java.util.concurrent.CountDownLatch latch=
                new java.util.concurrent.CountDownLatch(1);
            loadLatch=latch;
            invalidate();
            final boolean dk=dark(); final int dm=pdfDarkMode();
            final long loadT0=System.currentTimeMillis();
            Runnable work=new Runnable(){public void run(){
                awaitSaveBarrierBg(); // queued save of this page lands first
                int[] sz=pageSize(f);
                // purge deferred image deletions now undo snapshots are gone
                try{ File[] fs=f.getParentFile().listFiles();
                    if(fs!=null) for(File x:fs) if(x.getName().contains(".trash")) x.delete();
                }catch(Exception e){}
                List<Stroke> st=readStrokes(f);
                final boolean corrupt=lastLoadCorrupt;
                List<PageImage> imgs=readImages(f);
                for(PageImage im:imgs){
                    im.bmp=BitmapFactory.decodeFile(new File(f.getParent(),im.file).getAbsolutePath());
                    if(im.bmp!=null&&dk){ im.bmp=transformDark(im.bmp,dm); im.darkDone=true; }
                }
                Bitmap bg=null; boolean owned=true;
                File bgf=bgFile(f);
                if(bgf!=null){
                    String key=bgf.getAbsolutePath()+"@"+bgf.lastModified()+"@"+(dk?dm:-1);
                    synchronized(MainActivity.class){
                        if(key.equals(bgCacheKey)&&bgCacheBmp!=null&&!bgCacheBmp.isRecycled()){
                            bg=bgCacheBmp; owned=false;
                        }
                    }
                    if(bg==null){
                        bg=BitmapFactory.decodeFile(bgf.getAbsolutePath());
                        if(bg!=null&&dk) bg=transformDark(bg,dm);
                        if(bg!=null) synchronized(MainActivity.class){
                            if(bgCacheBmp!=null&&bgCacheBmp!=bg&&!bgCacheBmp.isRecycled()
                                &&(canvas==null||canvas.bgBmp!=bgCacheBmp)) bgCacheBmp.recycle();
                            bgCacheBmp=bg; bgCacheKey=key; owned=false;
                        }
                    }
                }
                // dense-page cache rendering happens here, not in apply
                Bitmap[] nc=null;
                try{ nc=renderCaches(st,imgs,sz[0],sz[1]); }catch(Throwable e){}
                final List<Stroke> fst=st; final List<PageImage> fimgs=imgs;
                final Bitmap fbg=bg; final boolean fowned=owned;
                final int[] fsz=sz; final Bitmap[] fnc=nc;
                Runnable apply=new Runnable(){public void run(){
                    long a0=System.currentTimeMillis();
                    if(gen!=loadGen||disposed){
                        if(fnc!=null){ fnc[0].recycle(); fnc[1].recycle(); }
                        for(PageImage im:fimgs) if(im.bmp!=null) im.bmp.recycle();
                        if(fbg!=null&&fowned) fbg.recycle();
                        latch.countDown(); return;
                    }
                    pageW=fsz[0]; pageH=fsz[1];
                    // fitted stays false from load() start; onDraw fits
                    // once loading clears, consuming restoreState with
                    // the correct page size (zoom-restore regression)
                    strokes=fst; images=fimgs; bgBmp=fbg; bgOwned=fowned;
                    hasBg=fbg!=null;
                    loading=false;
                    if(fnc!=null) swapCaches(fnc); else fullRedraw();
                    if(corrupt) toast("呢頁檔案有損壞，已保留原檔備份，讀到幾多顯示幾多");
                    invalidate();
                    android.util.Log.d("YogaPerf","loadPage strokes="+fst.size()
                        +" ms="+(System.currentTimeMillis()-loadT0));
                    logMainOp("loadApply",a0);
                    latch.countDown();
                }};
                if(syncLoad) apply.run(); else ui.post(apply);
            }};
            if(syncLoad) work.run(); else new Thread(work).start();
            logMainOp("loadStart",t0);
        }
        void awaitLoad(){
            java.util.concurrent.CountDownLatch l=loadLatch;
            if(l==null) return;
            // v4.0: main thread waits at most 90ms (was 5s). Real use
            // never needs this -- the load result posts to the UI when
            // ready; only the seed/test harness calls awaitLoad, where
            // syncLoad has already completed inline.
            long capMs=isMainThread()?90:5000;
            try{ l.await(capMs,java.util.concurrent.TimeUnit.MILLISECONDS); }
            catch(Exception e){}
        }
        void dispose(){
            disposed=true; loadGen++; redrawGen++;
            cancelPendingSave();
            if(cache!=null){ cache.recycle(); cache=null; cacheCanvas=null; }
            if(hlCache!=null){ hlCache.recycle(); hlCache=null; hlCanvas=null; }
            if(hlOverlay!=null){ hlOverlay.recycle(); hlOverlay=null; hlOverlayCanvas=null; }
            if(bgBmp!=null&&bgOwned) bgBmp.recycle();
            bgBmp=null;
            for(PageImage im:images) if(im.bmp!=null){ im.bmp.recycle(); im.bmp=null; }
        }
        boolean lastLoadCorrupt=false;
        List<Stroke> readStrokes(File f){
            List<Stroke> r=new ArrayList<Stroke>();
            lastLoadCorrupt=false;
            try{
                if(f.length()==0) return r;
                if(f.length()>64L*1024*1024) throw new Exception("page too large");
                byte[] data=new byte[(int)f.length()];
                FileInputStream fis=new FileInputStream(f);
                int off=0,rd; while(off<data.length&&(rd=fis.read(data,off,data.length-off))>0) off+=rd;
                fis.close();
                java.nio.ByteBuffer bb=java.nio.ByteBuffer.wrap(data);
                int first=bb.getInt();
                boolean v5=first==PAGE_MAGIC; // v5: layer+flags per stroke
                int n=v5?bb.getInt():first;   // pre-v5 files read as before
                if(n<0||n>200000) throw new Exception("bad count");
                for(int i=0;i<n;i++){
                    Stroke s;
                    if(v5){ int tl=bb.get(); int ly=bb.get(); int fl=bb.get();
                        s=new Stroke(tl,bb.getInt(),bb.getFloat());
                        s.layer=ly; s.revealed=(fl&1)!=0;
                    }else s=new Stroke(bb.get(),bb.getInt(),bb.getFloat());
                    int m=bb.getInt();
                    if(m<0||m>2000000) throw new Exception("bad pts");
                    s.pts.ensureCapacity(m);
                    for(int j=0;j<m;j++){
                        float x=bb.getFloat(),y=bb.getFloat(),pr=bb.getFloat();
                        if(Float.isNaN(x)||Float.isNaN(y)||Float.isInfinite(x)||Float.isInfinite(y)) continue;
                        s.pts.add(new float[]{x,y,pr});
                    }
                    if(!s.pts.isEmpty()) r.add(s);
                }
            }catch(Exception e){
                lastLoadCorrupt=true;
                try{ File bak=new File(f.getParent(),f.getName()+".corrupt");
                    if(!bak.exists()){ InputStream in2=new FileInputStream(f);
                        FileOutputStream o2=new FileOutputStream(bak);
                        byte[] buf=new byte[65536]; int rr;
                        while((rr=in2.read(buf))>0) o2.write(buf,0,rr);
                        in2.close(); o2.close(); }
                }catch(Exception e2){}
            }
            return r;
        }
        Runnable pendingSave=null; volatile boolean dirty=false;
        /** Debounced autosave on the single-thread save queue: FIFO order
         *  + sequence numbers mean an older snapshot can never overwrite a
         *  newer one, and deleting a page cancels its queued saves. */
        void save(){
            if(pageFile==null||disposed) return;
            strokeGen++;
            dirty=true;
            if(pendingSave!=null) ui.removeCallbacks(pendingSave);
            pendingSave=new Runnable(){public void run(){ pendingSave=null; saveNow(); }};
            ui.postDelayed(pendingSave,1200);
        }
        void cancelPendingSave(){
            if(pendingSave!=null){ ui.removeCallbacks(pendingSave); pendingSave=null; }
        }
        void saveNow(){
            if(pageFile==null) return;
            cancelPendingSave();
            final File f=pageFile;
            final List<Stroke> copy=new ArrayList<Stroke>();
            for(Stroke st:strokes){ Stroke n=copyStrokeMeta(st);
                n.pts.addAll(st.pts); copy.add(n); } // point arrays immutable once added
            final long seq=SAVE_SEQ.incrementAndGet();
            setSaved("儲存緊…");
            SAVE_EXEC.execute(new Runnable(){public void run(){
                Long cancelled=SAVE_CANCELLED.get(f.getAbsolutePath());
                if(cancelled!=null&&seq<=cancelled) return; // page deleted
                try{
                    File tmp=new File(f.getParent(),f.getName()+".tmp"+seq);
                    DataOutputStream out=new DataOutputStream(
                        new BufferedOutputStream(new FileOutputStream(tmp),65536));
                    out.writeInt(PAGE_MAGIC); out.writeInt(copy.size());
                    for(Stroke st:copy){ out.writeByte(st.tool);
                        out.writeByte(st.layer);
                        out.writeByte(st.revealed?1:0);
                        out.writeInt(st.color);
                        out.writeFloat(st.base);
                        List<float[]> pts=st.pts; out.writeInt(pts.size());
                        for(float[] q:pts){ out.writeFloat(q[0]); out.writeFloat(q[1]);
                            out.writeFloat(q[2]); } }
                    out.close();
                    cancelled=SAVE_CANCELLED.get(f.getAbsolutePath());
                    if(cancelled!=null&&seq<=cancelled){ tmp.delete(); return; }
                    if(!tmp.renameTo(f)){ tmp.delete(); throw new Exception("rename"); }
                    if(seq==SAVE_SEQ.get()) dirty=false;
                    ui.post(new Runnable(){public void run(){
                        if(seq==SAVE_SEQ.get()) setSaved("已儲存"); }});
                }catch(final Throwable e){
                    ui.post(new Runnable(){public void run(){
                        setSaved("儲存失敗");
                        toast("儲存失敗，筆跡未寫入檔案（儲存空間不足？）"); }});
                }
            }});
        }
        /** v4.0: enqueue current state and return immediately -- the UI
         *  thread NEVER waits for disk (old code awaited up to 3s here,
         *  called from onPause/showHome/openBook/gotoPage/export/...,
         *  a prime idle-ANR suspect on the Atom Yoga Book). Ordering for
         *  disk readers is kept by awaitSaveBarrierBg() on their own
         *  background threads; the save queue is FIFO + sequence-checked
         *  so a queued write can never overwrite a newer one. */
        void flushSave(){
            long t0=System.currentTimeMillis();
            if(pageFile!=null&&(dirty||pendingSave!=null)) saveNow();
            logMainOp("flushSave",t0);
        }
        /** Flush, then run afterUi on the UI thread once the write has
         *  actually landed (for flows that must read the file back). */
        void flushSaveThen(final Runnable afterUi){
            flushSave();
            SAVE_EXEC.execute(new Runnable(){public void run(){
                if(afterUi!=null) ui.post(afterUi); }});
        }
        Bitmap renderBitmap(File pf,List<Stroke> st,int pap){
            return renderBitmap(pf,st,pap,false);
        }
        Bitmap renderBitmap(File pf,List<Stroke> st,int pap,boolean dm){
            int[] sz=pageSize(pf);
            return renderBitmapInner(pf,st,pap,dm,sz[0],sz[1]);
        }
        /** Render scaled to target width (dense PDF raster ~175dpi). */
        Bitmap renderBitmapScaled(File pf,List<Stroke> st,int pap,int targetW){
            return renderBitmapScaled(pf,st,pap,targetW,false);
        }
        Bitmap renderBitmapScaled(File pf,List<Stroke> st,int pap,int targetW,boolean dm){
            int[] sz=pageSize(pf);
            int th=Math.max(1,Math.round(sz[1]*(float)targetW/sz[0]));
            return renderBitmapInner(pf,st,pap,dm,targetW,th);
        }
        Bitmap renderBitmapInner(File pf,List<Stroke> st,int pap,boolean dm,int tw,int th){
            int[] sz=pageSize(pf);
            Bitmap bm=Bitmap.createBitmap(tw,th,Bitmap.Config.ARGB_8888); // keep photo/ink quality
            Canvas c=new Canvas(bm);
            c.scale((float)tw/sz[0],(float)th/sz[1]);
            Paint rp=new Paint(Paint.ANTI_ALIAS_FLAG);
            rp.setStrokeCap(Paint.Cap.ROUND); rp.setStrokeJoin(Paint.Join.ROUND);
            File bg=bgFile(pf);
            boolean drewBg=false;
            if(bg!=null){ Bitmap b=BitmapFactory.decodeFile(bg.getAbsolutePath());
                if(b!=null){ if(dm) b=transformDark(b,pdfDarkMode());
                    c.drawBitmap(b,null,new Rect(0,0,sz[0],sz[1]),
                        filterPaint); b.recycle(); drewBg=true; } }
            if(!drewBg) drawPaper(c,pap,sz[0],sz[1],paperSpec(pf.getParentFile())[1],dm);
            for(PageImage im:readImages(pf)){
                Bitmap b=BitmapFactory.decodeFile(new File(pf.getParent(),im.file).getAbsolutePath());
                if(b!=null){ if(dm) b=transformDark(b,pdfDarkMode());
                    c.drawBitmap(b,null,new RectF(im.x,im.y,im.x+im.w,im.y+im.h),
                        filterPaint); b.recycle(); }
            }
            // highlighter: bbox-sized layer composited once, overlaps never darken
            RectF hlBox=null;
            for(Stroke x:st) if(x.tool==PEN_HL){ x.ensureBBox();
                RectF r=new RectF(x.minX,x.minY,x.maxX,x.maxY);
                if(hlBox==null) hlBox=r; else hlBox.union(r); }
            if(hlBox!=null){
                hlBox.inset(-40,-40);
                hlBox.left=Math.max(0,hlBox.left); hlBox.top=Math.max(0,hlBox.top);
                hlBox.right=Math.min(sz[0],hlBox.right); hlBox.bottom=Math.min(sz[1],hlBox.bottom);
                float scx=(float)tw/sz[0];
                int hw=Math.max(1,Math.round(hlBox.width()*scx));
                int hh=Math.max(1,Math.round(hlBox.height()*scx));
                Bitmap hl=Bitmap.createBitmap(hw,hh,Bitmap.Config.ARGB_8888);
                Canvas hc=new Canvas(hl);
                hc.scale(scx,scx); hc.translate(-hlBox.left,-hlBox.top);
                for(Stroke x:st) if(x.tool==PEN_HL) drawStroke(hc,x,dm,rp);
                Paint ap=new Paint(); ap.setAlpha(96);
                c.drawBitmap(hl,null,hlBox,ap); hl.recycle();
            }
            for(Stroke x:st) if(x.tool!=PEN_HL&&x.layer!=LAYER_TAPE) drawStroke(c,x,dm,rp);
            for(Stroke x:st) if(x.layer==LAYER_TAPE) drawStroke(c,x,dm,rp);
            return bm;
        }
        void drawPaper(Canvas c,int pap){ drawPaper(c,pap,pageW,pageH,lineH); }
        void drawPaper(Canvas c,int pap,int w,int h){ drawPaper(c,pap,w,h,lineH); }
        /** All Saber background patterns, reimplemented from pattern descriptions.
         *  0 none, 1 lined, 2 grid, 3 dots, 4 collegeLtr, 5 collegeRtl,
         *  6 staffs (5-line), 7 tablature (6-line), 8 cornell. lh = line spacing. */
        void drawPaper(Canvas c,int pap,int w,int h,int lh){
            drawPaper(c,pap,w,h,lh,displayMode);
        }
        void drawPaper(Canvas c,int pap,int w,int h,int lh,boolean dm){
            boolean dk=dm&&dark()&&pdfDarkMode()!=2;
            c.drawColor(dk?0xFF000000:0xFFFFFEF8);
            if(pap==0) return;
            Paint p=new Paint(); p.setStrokeWidth(Math.max(1.2f,lh/36f));
            p.setColor(dk?0xFF45402F:(paperColor!=0?paperColor:0xFFB9CFE4));
            Paint sec=new Paint(); sec.setStrokeWidth(p.getStrokeWidth());
            sec.setColor(dk?0xFF5A3436:0xFFE8B4B0); // secondary (margin line)
            if(pap==1||pap==4||pap==5){
                for(int y=lh*2;y<h;y+=lh) c.drawLine(0,y,w,y,p);
                if(pap==4) c.drawLine(lh*2,0,lh*2,h,sec);
                if(pap==5) c.drawLine(w-lh*2,0,w-lh*2,h,sec);
            }else if(pap==2){
                for(int y=lh*2;y<h;y+=lh) c.drawLine(0,y,w,y,p);
                for(int x=0;x<w;x+=lh) c.drawLine(x,lh*2,x,h,p);
            }else if(pap==3){
                p.setStyle(Paint.Style.FILL); p.setColor(dk?0xFF45402F:0xFFA9C2D8);
                float r=Math.max(2.2f,lh/18f);
                for(int y=lh*2;y<=h;y+=lh) for(int x=0;x<=w;x+=lh) c.drawCircle(x,y,r,p);
            }else if(pap==6||pap==7){
                int spaces=pap==6?4:5;              // 5 lines / 6 lines
                int staffH=lh*spaces, gap=lh*3;
                for(int top=gap-lh;top+staffH<h;top+=staffH+gap){
                    for(int i=0;i<=spaces;i++) c.drawLine(lh,top+lh*i,w-lh,top+lh*i,p);
                    c.drawLine(lh,top,lh,top+staffH,p);
                    c.drawLine(w-lh,top,w-lh,top+staffH,p);
                }
            }else if(pap==8){ // Cornell: name/date header, title, cue column, summary
                c.drawLine(lh,lh*2,w/2-lh/2,lh*2,p);
                c.drawLine(w/2+lh/2,lh*2,w-lh,lh*2,p);
                c.drawLine(lh,lh*3,w-lh,lh*3,p);
                float left=w*0.35f, bottom=h*0.7f;
                for(int y=lh*5;y<bottom;y+=lh) c.drawLine(left,y,w-lh,y,p);
                c.drawLine(left,lh*3,left,bottom,sec);          // cue column divider
                c.drawLine(lh,bottom,w-lh,bottom,sec);          // summary divider
            }else if(pap==9){ // small grid
                int g=Math.max(14,lh/2);
                for(int y=g;y<h;y+=g) c.drawLine(0,y,w,y,p);
                for(int x=g;x<w;x+=g) c.drawLine(x,0,x,h,p);
            }else if(pap==10){ // manuscript 原稿紙: cells + centre line
                int cell=Math.max(28,lh);
                for(int y=cell;y<h;y+=cell) c.drawLine(0,y,w,y,p);
                for(int x=cell;x<w;x+=cell) c.drawLine(x,0,x,h,p);
                c.drawLine(w/2f,0,w/2f,h,sec);
            }else if(pap==11){ // day planner: hour rows + time gutter
                for(int y=lh*2;y<h;y+=lh) c.drawLine(0,y,w,y,p);
                c.drawLine(lh*2,0,lh*2,h,sec);
                Paint tp=new Paint(); tp.setColor(p.getColor());
                tp.setTextSize(Math.max(16,lh*0.42f));
                for(int hr=6,y=lh*2;hr<=23&&y<h;hr++,y+=lh)
                    c.drawText(String.format("%02d:00",hr),lh*0.25f,y-lh*0.25f,tp);
            }else if(pap==12){ // checklist: checkbox + ruled line
                for(int y=lh*2;y<h;y+=lh){
                    float bs=lh*0.55f;
                    c.drawRect(lh,y-bs,lh+bs,y,p);
                    c.drawLine(lh*2,y,w-lh,y,p);
                }
            }else if(pap==13){ // two columns ruled
                for(int y=lh*2;y<h;y+=lh) c.drawLine(0,y,w,y,p);
                c.drawLine(w/2f,lh,w/2f,h,sec);
            }
        }
        float widthFor(Stroke s,float pressure,float segLen){
            return widthForVel(s,pressure,segLen,16f);
        }
        /** pressure clamped, NaN-proof, min radius; velocity = distance/time */
        float widthForVel(Stroke s,float pressure,float segLen,float dtMs){
            if(Float.isNaN(pressure)||Float.isInfinite(pressure)) pressure=0.5f;
            float pr=Math.max(0.05f,Math.min(1.2f,pressure));
            if(Float.isNaN(segLen)||segLen<0) segLen=0;
            if(s.tool==PEN_HL||s.tool==PEN_TAPE) return s.base; // diameter, no hidden multiplier
            float curve=pressureCurve;
            // v4.1: pressure was too subtle in the normal 0.2-0.9 range.
            // Wider min/max ratios, Saber-like: fountain strongest,
            // ballpoint moderate, pencil in between. curve scales the
            // pressure term (strong setting default on).
            // v4.2: normalise so factor=1.0 at normal pressure 0.5 --
            // displayed mm then equals actual average diameter. Before,
            // ballpoint at 0.9 pressure was 1.55x the label (0.4mm drew
            // ~0.66mm) and highlighter had a hidden 3.2x multiplier.
            if(s.tool==PEN_FOUNTAIN){
                // export-simplified strokes: velocity thinning OFF, or the
                // densified points thin the ink vs the original (v5.0 fix)
                float vel=s.noVelocity?0f:Math.min(1f,(segLen/Math.max(1f,dtMs))/2.2f);
                float raw=0.26f+curve*1.50f*(float)Math.pow(pr,0.85);
                float norm=0.26f+curve*1.50f*(float)Math.pow(0.5f,0.85);
                return Math.max(0.6f,s.base*(raw/norm)*(1f-0.22f*vel));
            }
            if(s.tool==PEN_PENCIL){
                float raw=0.34f+curve*1.08f*(float)Math.pow(pr,0.9);
                float norm=0.34f+curve*1.08f*(float)Math.pow(0.5f,0.9);
                return Math.max(0.5f,s.base*(raw/norm));
            }
            float raw=0.44f+curve*0.98f*(float)Math.pow(pr,0.9);
            float norm=0.44f+curve*0.98f*(float)Math.pow(0.5f,0.9);
            return Math.max(0.6f,s.base*(raw/norm));
        }
        // ---- perfect-freehand-style outline rendering (MIT method, see header) ----
        // Input points -> streamline-smoothed centreline -> per-point radius from
        // pressure/velocity thinning (widthFor) -> left/right perpendicular offsets
        // -> round caps + taper -> filled anti-aliased polygon. No segment joints,
        // so sharp turns no longer show 棱角 the way stroked line segments did.
        Paint fillPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Bitmap hlOverlay=null; Canvas hlOverlayCanvas=null; RectF hlOverlayDirty=null;
        Path strokePath(Stroke s){
            if(s!=cur&&s.cachedPath!=null&&s.cachedPts==s.pts.size()) return s.cachedPath;
            // committed strokes render into the page cache bitmap, which is
            // then scaled to screen: filtering softens/thins the dark core
            // vs the live vector preview. +0.10px radius compensates so
            // lift-off does not look like the stroke shrank.
            Path p=strokePath(s,s==cur?0f:0.10f);
            if(s!=cur){ s.cachedPath=p; s.cachedPts=s.pts.size(); }
            return p;
        }
        Path strokePath(Stroke s,float radiusBoost){
            // committed strokes: cached Path; live stroke: reused curPath.
            // Outline points live in reusable buffers - no per-frame allocs.
            Path path=(s==cur)?curPath:new Path();
            path.reset();
            int n=s.pts.size();
            if(n==0) return path;
            int stride=1; while(n/stride>450) stride++; // cap outline work
            int feel=(s==cur)?curFeel:prefs.getInt("penFeel",0);
            // Saber/perfect-freehand shape comes from moderate streamline
            // (centreline smoothing), NOT near-1.0 raw following which
            // kept every jitter/corner. Live tip is forced to raw point
            // below + prediction, so shape smoothing does not feel laggy.
            float stream;
            if(s.noStream) stream=s.noVelocity?0.65f:1.0f; // gentle smoothing, no facets
            else             if(feel==2) stream=s.tool==PEN_HL?0.85f:(s.tool==PEN_FOUNTAIN?0.42f:(s.tool==PEN_PENCIL?0.52f:0.48f));
            else if(feel==1) stream=s.tool==PEN_HL?0.92f:(s.tool==PEN_FOUNTAIN?0.62f:(s.tool==PEN_PENCIL?0.72f:0.68f));
            else stream=(s.tool==PEN_HL||s.tool==PEN_TAPE)?0.95f:(s.tool==PEN_FOUNTAIN?0.55f:(s.tool==PEN_PENCIL?0.65f:0.60f));
            float[][] bufs=BUFS.get();
            if(bufs==null){ bufs=new float[8][512]; BUFS.set(bufs); }
            float[] bufX=bufs[0],bufY=bufs[1],bufR=bufs[2],bufLX=bufs[3],
                    bufLY=bufs[4],bufRX=bufs[5],bufRY=bufs[6],bufCum=bufs[7];
            int m=0;
            float sx=0,sy=0,sr=-1;
            long lastT=-1;
            for(int i=0;i<n;i+=stride){
                float[] q=s.pts.get(i);
                if(m==0){ sx=q[0]; sy=q[1]; }
                else{ sx+=(q[0]-sx)*stream; sy+=(q[1]-sy)*stream; }
                float seg=0;
                if(m>0){ seg=(float)Math.hypot(sx-bufX[m-1],sy-bufY[m-1]);
                    if(seg<0.8f&&i+stride<n) continue; }
                float dt=16f*stride;
                if(s.times!=null&&i<s.times.size()){
                    long t=s.times.get(i);
                    if(lastT>0) dt=Math.max(1f,Math.min(200f,t-lastT));
                    lastT=t;
                }
                float r=widthForVel(s,q[2],seg,dt)/2+radiusBoost+s.radiusComp;
                // simplified export: no radius smoothing, it shaves pressure peaks
                if(sr>=0) r=sr+(r-sr)*(s.noVelocity?0.85f:0.65f); // width follows pressure, no bulges
                sr=r;
                bufX[m]=sx; bufY[m]=sy; bufR[m]=Math.max(0.35f,r);
                bufCum[m]=(m==0)?0:bufCum[m-1]+seg;
                m++;
            }
            float[] lastPt=s.pts.get(n-1);
            if(m>1){ bufX[m-1]=lastPt[0]; bufY[m-1]=lastPt[1]; }
            // live-tip prediction (~10ms along velocity, capped): offsets
            // streamline/input latency so ink sits under the pen. Virtual
            // point only, never stored; committed stroke has no prediction.
            if(s==cur&&feel<2&&m>1&&m<500&&s.times!=null&&s.times.size()>=2){
                float[] prev=s.pts.get(n-2);
                long dtp=s.times.get(s.times.size()-1)-s.times.get(s.times.size()-2);
                if(dtp>=1&&dtp<=60){
                    float vx=(lastPt[0]-prev[0])/dtp, vy=(lastPt[1]-prev[1])/dtp;
                    float px=vx*10f, py=vy*10f;
                    float pl=(float)Math.hypot(px,py);
                    if(pl>2f){ if(pl>14f){ px*=14f/pl; py*=14f/pl; }
                        bufX[m]=lastPt[0]+px; bufY[m]=lastPt[1]+py;
                        bufR[m]=bufR[m-1]*0.92f;
                        bufCum[m]=bufCum[m-1]+Math.min(pl,14f); m++; }
                }
            }
            if(m==1){ path.addCircle(bufX[0],bufY[0],bufR[0],Path.Direction.CW); return path; }
            // distance-based taper (not point count): fountain 70px, others 20px
            float taperDist=s.tool==PEN_FOUNTAIN?34f:((s.tool==PEN_HL||s.tool==PEN_TAPE)?0:14f);
            float taperMin=s.tool==PEN_FOUNTAIN?0.38f:0.70f;
            float total=bufCum[m-1];
            if(taperDist>0) for(int i=0;i<m;i++){
                float f=1f;
                if(bufCum[i]<taperDist)
                    f=Math.min(f,taperMin+(1-taperMin)*bufCum[i]/taperDist);
                float fromEnd=total-bufCum[i];
                if(fromEnd<taperDist)
                    f=Math.min(f,taperMin+(1-taperMin)*fromEnd/taperDist);
                bufR[i]*=f;
            }
            for(int i=0;i<m;i++){
                int a=Math.max(0,i-2), b=Math.min(m-1,i+2); // wider direction window = rounder turns
                float dx=bufX[b]-bufX[a], dy=bufY[b]-bufY[a];
                float len=(float)Math.hypot(dx,dy);
                if(len<0.001f){ dx=1; dy=0; len=1; }
                float nx=-dy/len, ny=dx/len;
                bufLX[i]=bufX[i]+nx*bufR[i]; bufLY[i]=bufY[i]+ny*bufR[i];
                bufRX[i]=bufX[i]-nx*bufR[i]; bufRY[i]=bufY[i]-ny*bufR[i];
            }
            // quadratic through outline midpoints: corners round off
            // instead of polygon angles (起角), endpoints stay exact.
            path.moveTo(bufLX[0],bufLY[0]);
            for(int i=1;i<m-1;i++)
                path.quadTo(bufLX[i],bufLY[i],(bufLX[i]+bufLX[i+1])/2,(bufLY[i]+bufLY[i+1])/2);
            path.lineTo(bufLX[m-1],bufLY[m-1]);
            capArc(path,bufX[m-1],bufY[m-1],bufR[m-1],bufLX[m-1],bufLY[m-1],bufRX[m-1],bufRY[m-1],true);
            for(int i=m-2;i>=1;i--)
                path.quadTo(bufRX[i],bufRY[i],(bufRX[i]+bufRX[i-1])/2,(bufRY[i]+bufRY[i-1])/2);
            path.lineTo(bufRX[0],bufRY[0]);
            capArc(path,bufX[0],bufY[0],bufR[0],bufRX[0],bufRY[0],bufLX[0],bufLY[0],false);
            path.close();
            return path;
        }
        void capArc(Path path,float cx,float cy,float r,float fx,float fy,float tx,float ty,boolean end){
            double a0=Math.atan2(fy-cy,fx-cx);
            double a1=Math.atan2(ty-cy,tx-cx);
            double sweep=a1-a0;
            while(sweep>Math.PI) sweep-=2*Math.PI;
            while(sweep<-Math.PI) sweep+=2*Math.PI;
            // L/R points are opposite; polygon runs L-side forward then
            // R-side back, so BOTH caps sweep -PI: end cap bulges forward,
            // start cap bulges backward. Old start sign swept +PI through
            // the stroke interior = concave dent at stroke start (worst
            // on wide highlighter).
            if(sweep>0) sweep-=2*Math.PI;
            int steps=8;
            for(int i=1;i<=steps;i++){
                double a=a0+sweep*i/steps;
                path.lineTo(cx+(float)Math.cos(a)*r,cy+(float)Math.sin(a)*r);
            }
        }
        void drawStroke(Canvas c,Stroke s){ drawStroke(c,s,displayMode,fillPaint); }
        void drawStroke(Canvas c,Stroke s,boolean dm,Paint fp){
            if(s.pts.isEmpty()) return;
            if(s.legacy){ drawStrokeLegacy(c,s); return; }
            fp.setStyle(Paint.Style.FILL);
            int dc=dm?displayColor(s.color):s.color;
            if(s.tool==PEN_TAPE){
                // masking tape: translucent warm strip; revealed = faint
                // outline only so the answer shows through. Export draws
                // the same state (hidden tape stays hiding in the PDF).
                Path tp=strokePath(s);
                int tc=s.color!=0?s.color:0xFFF2C14E;
                if(s.revealed){
                    fp.setColor((tc&0x00FFFFFF)|0x24000000); c.drawPath(tp,fp);
                    fp.setStyle(Paint.Style.STROKE); fp.setStrokeWidth(2f);
                    fp.setColor((tc&0x00FFFFFF)|0x99000000); c.drawPath(tp,fp);
                    fp.setStyle(Paint.Style.FILL);
                }else{
                    fp.setColor((tc&0x00FFFFFF)|0xF7000000); c.drawPath(tp,fp); // translucent, answer hidden
                    // torn-edge highlight line along the strip centre
                    fp.setStyle(Paint.Style.STROKE); fp.setStrokeWidth(2f);
                    fp.setColor(0x66FFFFFF);
                    Path cl=new Path();
                    for(int i=0;i<s.pts.size();i++){ float[] q=s.pts.get(i);
                        if(i==0) cl.moveTo(q[0],q[1]); else cl.lineTo(q[0],q[1]); }
                    c.drawPath(cl,fp); fp.setStyle(Paint.Style.FILL);
                }
            }else if(s.tool==PEN_HL){
                fp.setColor(dc|0xFF000000);
                c.drawPath(strokePath(s),fp);
            }else if(s.tool==PEN_PENCIL){
                Path pp=strokePath(s);
                fp.setColor((dc&0x00FFFFFF)|0x8C000000);
                c.drawPath(pp,fp);
                c.save(); c.translate(1.2f,0.8f);
                fp.setColor((dc&0x00FFFFFF)|0x33000000);
                c.drawPath(pp,fp); c.restore();
            }else{
                fp.setColor(dc);
                c.drawPath(strokePath(s),fp);
            }
        }
        // pre-v2.3 segment rendering, kept only for before/after seed comparison
        void drawStrokeLegacy(Canvas c,Stroke s){
            if(s.pts.size()==1){ float[] p=s.pts.get(0);
                paint.setColor(s.color); paint.setStyle(Paint.Style.FILL);
                c.drawCircle(p[0],p[1],widthFor(s,p[2],0)/2,paint);
                paint.setStyle(Paint.Style.STROKE); return; }
            for(int i=1;i<s.pts.size();i++){
                float[] a=s.pts.get(i-1), b=s.pts.get(i);
                float seg=(float)Math.hypot(b[0]-a[0],b[1]-a[1]);
                paint.setStrokeWidth(widthFor(s,(a[2]+b[2])/2,seg));
                paint.setColor(s.color);
                c.drawLine(a[0],a[1],b[0],b[1],paint);
            }
        }
        long totalPoints(){
            long n=0; for(Stroke st:strokes) n+=st.pts.size(); return n;
        }
        /** v4.0: never decode here, and dense pages render on
         *  RENDER_EXEC with only a bitmap swap on the UI. Small pages
         *  stay synchronous for instant feedback. Old code decoded
         *  images + redrew every stroke on the UI thread (and onDraw
         *  could trigger it), which is an ANR on a dense page. */
        void fullRedraw(){
            long t0=System.currentTimeMillis();
            redrawPosted=false;
            if(pageFile==null){ invalidate(); return; }
            decodeMissingImages();
            long pts=totalPoints();
            if(syncLoad||(pts<=25000&&strokes.size()<=400)){
                Bitmap[] nc=renderCaches(snapshotStrokes(strokes,true),
                    snapshotImages(images),pageW,pageH);
                swapCaches(nc);
                invalidate();
                logMainOp("fullRedrawSync",t0);
                return;
            }
            final int gen=++redrawGen;
            final int lgen=loadGen;
            final int sgen=strokeGen;
            final File pf=pageFile;
            final List<Stroke> snap=snapshotStrokes(strokes,true);
            final List<PageImage> snapImgs=snapshotImages(images);
            final int w=pageW,h=pageH;
            RENDER_EXEC.execute(new Runnable(){public void run(){
                if(gen!=redrawGen) return; // superseded, skip stale work
                Bitmap[] nc=null;
                try{ nc=renderCaches(snap,snapImgs,w,h); }catch(Throwable e){}
                final Bitmap[] fnc=nc;
                ui.post(new Runnable(){public void run(){
                    if(fnc==null) return;
                    if(gen!=redrawGen||lgen!=loadGen||disposed||!pf.equals(pageFile)){
                        fnc[0].recycle(); fnc[1].recycle(); return;
                    }
                    swapCaches(fnc);
                    invalidate();
                    // ink committed while rendering was drawn into the
                    // old cache; render again so the swap cannot hide it
                    if(sgen!=strokeGen) fullRedraw();
                }});
            }});
            invalidate(); // old cache stays visible until swap
            logMainOp("fullRedrawQueue",t0);
        }
        /** Redraw only a page-space region of both caches (clipped),
         *  drawing just strokes whose bbox intersects it. If the region
         *  is dense, fall back to the async full redraw instead of
         *  blocking the UI. Never decodes. */
        void redrawRegion(RectF region){
            if(cache==null||hlCache==null){ fullRedraw(); return; }
            long t0=System.currentTimeMillis();
            RectF r=new RectF(region); r.inset(-40,-40);
            long hitPts=0;
            for(Stroke st:strokes){ if(st==cur) continue; st.ensureBBox();
                if(st.maxX>=r.left&&st.minX<=r.right&&st.maxY>=r.top&&st.minY<=r.bottom)
                    hitPts+=st.pts.size(); }
            if(hitPts>25000){ fullRedraw(); return; }
            cacheCanvas.save(); cacheCanvas.clipRect(r);
            cacheCanvas.drawRect(r,clearPaint);
            for(PageImage im:images){
                if(im.bmp!=null&&RectF.intersects(r,new RectF(im.x,im.y,im.x+im.w,im.y+im.h)))
                    cacheCanvas.drawBitmap(im.bmp,null,new RectF(im.x,im.y,im.x+im.w,im.y+im.h),filterPaint);
            }
            for(Stroke st:strokes){ if(st.tool==PEN_HL||st.layer==LAYER_TAPE||st==cur) continue;
                if(st.maxX>=r.left&&st.minX<=r.right&&st.maxY>=r.top&&st.minY<=r.bottom) drawStroke(cacheCanvas,st); }
            for(Stroke st:strokes){ if(st.layer!=LAYER_TAPE||st==cur) continue;
                if(st.maxX>=r.left&&st.minX<=r.right&&st.maxY>=r.top&&st.minY<=r.bottom) drawStroke(cacheCanvas,st); }
            cacheCanvas.restore();
            hlCanvas.save(); hlCanvas.clipRect(r);
            hlCanvas.drawRect(r,clearPaint);
            for(Stroke st:strokes){ if(st.tool!=PEN_HL||st==cur) continue;
                if(st.maxX>=r.left&&st.minX<=r.right&&st.maxY>=r.top&&st.minY<=r.bottom) drawStroke(hlCanvas,st); }
            hlCanvas.restore();
            invalidateScreen(r);
            logMainOp("redrawRegion",t0);
        }
        void invalidateScreen(RectF pageRect){
            int l=(int)(offX+pageRect.left*scale)-8, t=(int)(offY+pageRect.top*scale)-8;
            int rr=(int)(offX+pageRect.right*scale)+8, bb=(int)(offY+pageRect.bottom*scale)+8;
            invalidate(l,t,rr,bb);
        }
        void fit(){
            // Saber chrome: top bar, left tools, bottom colour+tool rows.
            float availW=getWidth()-dp(64), availH=getHeight()-dp(64)-dp(128);
            float sx=availW/pageW, sy=availH/pageH;
            fitScale=Math.min(sx,sy);
            if(restoreState!=null){
                EditorState e=restoreState; restoreState=null;
                if(e.viewW==getWidth()&&e.viewH==getHeight()){
                    scale=e.scale; offX=e.offX; offY=e.offY; // exact
                }else{ // viewport changed: same zoom ratio, same centre page point
                    scale=fitScale*(e.scale/Math.max(0.01f,e.fitScale));
                    offX=getWidth()/2f-e.centerPageX*scale;
                    offY=getHeight()/2f-e.centerPageY*scale;
                }
            }else{
                scale=fitScale;
                offX=dp(56)+(availW-pageW*scale)/2;
                offY=dp(64)+(availH-pageH*scale)/2;
            }
            fitted=true;
            updateZoom();
        }
        protected void onDraw(Canvas c){
            long drawT0=System.currentTimeMillis();
            c.drawColor(C("canvasBg"));
            // never fit against a stale page size / before the page
            // exists: that would consume restoreState at the wrong zoom
            if(!fitted&&getWidth()>0&&!loading&&pageFile!=null) fit();
            // v4.0: onDraw NEVER decodes or renders the page. If caches
            // are missing (load in flight / trimmed), draw paper +
            // loading text and queue one async redraw.
            if(cache==null&&!loading&&pageFile!=null&&!redrawPosted){
                redrawPosted=true;
                ui.post(new Runnable(){public void run(){ fullRedraw(); }});
            }
            // paper boundary: warm dark surround vs black paper (dark, Saber) /
            // warm canvas vs cream paper (light), plus shadow + border
            shadowPaint.setStyle(Paint.Style.FILL);
            shadowPaint.setColor(dark()?0x00000000:0x40000000);
            tmpRect.set(offX+dp(3),offY+dp(7),offX+pageW*scale+dp(3),offY+pageH*scale+dp(7));
            c.drawRoundRect(tmpRect,dark()?0:dp(6),dark()?0:dp(6),shadowPaint);
            shadowPaint.setColor(dark()?0x00000000:0x26000000);
            tmpRect.set(offX+dp(1),offY+dp(3),offX+pageW*scale+dp(1),offY+pageH*scale+dp(3));
            c.drawRoundRect(tmpRect,dark()?0:dp(6),dark()?0:dp(6),shadowPaint);
            c.save(); c.translate(offX,offY); c.scale(scale,scale);
            c.save(); c.clipRect(0,0,pageW,pageH);
            if(hasBg&&bgBmp!=null){ c.drawColor(dark()&&pdfDarkMode()!=2?0xFF000000:Color.WHITE);
                c.drawBitmap(bgBmp,null,new Rect(0,0,pageW,pageH),filterPaint); }
            else drawPaper(c,paper); // page-coordinate pattern: spacing/anchor fixed at any zoom
            c.restore();
            // blit only the dirty clip region of the page bitmaps, not the
            // whole A4 page every frame (old GPU/software path)
            // getClipBounds() is already in transformed (page) coordinates
            // here; applying offX/scale again made ink vanish when zoomed/panned.
            Rect clip=c.getClipBounds();
            int sx0=Math.max(0,clip.left-2);
            int sy0=Math.max(0,clip.top-2);
            int sx1=Math.min(pageW,clip.right+2);
            int sy1=Math.min(pageH,clip.bottom+2);
            // v4.6 crisp ink: settled view draws strokes as vectors at
            // device resolution (cached paths, clip-culled) instead of
            // upscaling the page-size bitmap cache, which blurred ink
            // when zoomed. Bitmap cache still used while pinching/
            // panning and on very dense pages for frame rate.
            boolean vectorInk=!pinching&&!panning&&totalPoints()<=60000&&cache!=null;
            if(sx1>sx0&&sy1>sy0&&vectorInk){
                for(PageImage im:images){
                    if(im.bmp!=null&&!im.bmp.isRecycled()
                        &&im.x+im.w>=sx0&&im.x<=sx1&&im.y+im.h>=sy0&&im.y<=sy1)
                        c.drawBitmap(im.bmp,null,new RectF(im.x,im.y,im.x+im.w,im.y+im.h),filterPaint);
                }
                boolean anyHl=false;
                for(Stroke st:strokes){ if(st.tool==PEN_HL&&st!=cur){ st.ensureBBox();
                    if(st.maxX>=sx0&&st.minX<=sx1&&st.maxY>=sy0&&st.minY<=sy1){ anyHl=true; break; } } }
                if(anyHl){
                    int sc2=c.saveLayerAlpha(sx0,sy0,sx1,sy1,96,Canvas.ALL_SAVE_FLAG);
                    for(Stroke st:strokes){ if(st.tool!=PEN_HL||st==cur) continue; st.ensureBBox();
                        if(st.maxX>=sx0&&st.minX<=sx1&&st.maxY>=sy0&&st.minY<=sy1) drawStroke(c,st); }
                    c.restoreToCount(sc2);
                }
                for(Stroke st:strokes){ if(st.tool==PEN_HL||st.layer==LAYER_TAPE||st==cur) continue; st.ensureBBox();
                    if(st.maxX>=sx0&&st.minX<=sx1&&st.maxY>=sy0&&st.minY<=sy1) drawStroke(c,st); }
                for(Stroke st:strokes){ if(st.layer!=LAYER_TAPE||st==cur) continue; st.ensureBBox();
                    if(st.maxX>=sx0&&st.minX<=sx1&&st.maxY>=sy0&&st.minY<=sy1) drawStroke(c,st); }
                if(cur!=null&&cur.tool==PEN_HL&&hlOverlay!=null){
                    Rect src=new Rect(sx0,sy0,sx1,sy1);
                    hlAlphaPaint.setAlpha(96);
                    c.drawBitmap(hlOverlay,src,new RectF(sx0,sy0,sx1,sy1),hlAlphaPaint);
                }
            }else if(sx1>sx0&&sy1>sy0&&cache!=null&&hlCache!=null){
                Rect src=new Rect(sx0,sy0,sx1,sy1);
                RectF dst=new RectF(sx0,sy0,sx1,sy1);
                c.drawBitmap(cache,src,dst,filterPaint);
                hlAlphaPaint.setAlpha(96);
                c.drawBitmap(hlCache,src,dst,hlAlphaPaint);
                if(cur!=null&&cur.tool==PEN_HL&&hlOverlay!=null)
                    c.drawBitmap(hlOverlay,src,dst,hlAlphaPaint);
            }
            if(cur!=null&&cur.tool!=9&&!cur.pts.isEmpty()&&cur.tool!=PEN_HL)
                drawStroke(c,cur);
            lassoPaint.setStrokeWidth(2.5f/scale);
            if(lassoPts!=null&&lassoPts.size()>1){
                lassoPath.reset();
                lassoPath.moveTo(lassoPts.get(0)[0],lassoPts.get(0)[1]);
                for(float[] pt:lassoPts) lassoPath.lineTo(pt[0],pt[1]);
                c.drawPath(lassoPath,lassoPaint);
            }
            if(selBounds!=null){
                tmpRect.set(selBounds); tmpRect.offset(dragDX,dragDY); tmpRect.inset(-16,-16);
                c.drawRoundRect(tmpRect,18,18,lassoPaint);
            }
            if(toolMode==1&&eraserX>=0){ // eraser radius preview
                lassoPaint.setStrokeWidth(2f/scale);
                c.drawCircle(eraserX,eraserY,prefs.getInt("eraserSize",26),lassoPaint);
            }
            c.restore();
            shadowPaint.setStyle(Paint.Style.STROKE);
            shadowPaint.setStrokeWidth(dp(1.5f));
            shadowPaint.setColor(dark()?0xFF000000:0xFFB3A17E);
            tmpRect.set(offX,offY,offX+pageW*scale,offY+pageH*scale);
            c.drawRoundRect(tmpRect,dark()?0:dp(4),dark()?0:dp(4),shadowPaint);
            shadowPaint.setStyle(Paint.Style.FILL);
            if(loading){
                textPaint.setColor(C("onSurfaceVariant")); textPaint.setTextSize(dp(16));
                textPaint.setTextAlign(Paint.Align.CENTER);
                c.drawText("載入緊…",getWidth()/2,getHeight()/2,textPaint);
                textPaint.setTextAlign(Paint.Align.LEFT);
            }
            if(prefs.getBoolean("debugPen",false)) drawDebug(c);
            logMainOp("canvasOnDraw",drawT0);
        }
        void drawDebug(Canvas c){
            long now=System.currentTimeMillis(); int cnt=0;
            for(long t:dbgSamples) if(now-t<1000) cnt++;
            int[] loc=new int[2]; getLocationOnScreen(loc);
            String[] lines={
                "toolType="+dbgTool+" (2=stylus 4=eraser 1=finger)",
                "pressure="+String.format("%.3f",dbgPressure)
                    +" tilt="+String.format("%.3f",dbgTilt)
                    +" button="+dbgButton,
                "samples/s="+cnt+" scale="+String.format("%.2f",scale),
                "raw="+String.format("%.0f,%.0f",dbgRawX,dbgRawY)
                    +" viewLoc="+loc[0]+","+loc[1],
                "stylusNear="+stylusNear+" page="+pageW+"x"+pageH};
            textPaint.setTextSize(dp(13));
            float w=0; for(String l:lines) w=Math.max(w,textPaint.measureText(l));
            shadowPaint.setColor(0xCC000000);
            tmpRect.set(dp(10),dp(76),dp(10)+w+dp(24),dp(76)+lines.length*dp(19)+dp(14));
            c.drawRoundRect(tmpRect,dp(10),dp(10),shadowPaint);
            textPaint.setColor(0xFF7ED957);
            for(int i=0;i<lines.length;i++)
                c.drawText(lines[i],dp(22),dp(76)+dp(22)+i*dp(19),textPaint);
        }
        protected void onSizeChanged(int w,int h,int ow,int oh){
            super.onSizeChanged(w,h,ow,oh);
            if(w<=0||h<=0) return;
            // same guard as onDraw: fitting before the page loads would
            // consume restoreState against a stale page size, then the
            // load would refit and lose the restored zoom
            if(!fitted){ if(!loading&&pageFile!=null) fit(); return; }
            if(ow>0&&oh>0&&(ow!=w||oh!=h)){
                // resize/rotate/dialog chrome: keep zoom ratio + centre point
                float cx=(ow/2f-offX)/scale, cy=(oh/2f-offY)/scale;
                float ratio=scale/Math.max(0.01f,fitScale);
                float availW=w-dp(64), availH=h-dp(64)-dp(128);
                fitScale=Math.min(availW/pageW,availH/pageH);
                scale=fitScale*ratio;
                offX=w/2f-cx*scale; offY=h/2f-cy*scale;
                updateZoom();
            }
        }
        float[] toPage(float x,float y){ return new float[]{(x-offX)/scale,(y-offY)/scale}; }
        public boolean onHoverEvent(MotionEvent e){
            int t=e.getToolType(0);
            if(t==MotionEvent.TOOL_TYPE_STYLUS||t==MotionEvent.TOOL_TYPE_ERASER){
                stylusNear=e.getAction()!=MotionEvent.ACTION_HOVER_EXIT; stylusTime=System.currentTimeMillis();
            }
            updateDebug(e,0);
            if(toolMode==1){ float[] pp=toPage(e.getX(),e.getY()); eraserX=pp[0]; eraserY=pp[1]; invalidate(); }
            return true;
        }
        void updateDebug(MotionEvent e,int idx){
            try{
                dbgTool=e.getToolType(idx); dbgPressure=e.getPressure(idx);
                dbgTilt=e.getAxisValue(MotionEvent.AXIS_TILT,idx);
                dbgButton=e.getButtonState();
                dbgRawX=e.getRawX(); dbgRawY=e.getRawY();
            }catch(Exception x){}
        }
        void addPoint(float sx,float sy,float pr){ addPoint(sx,sy,pr,System.currentTimeMillis(),true); }
        void addPoint(float sx,float sy,float pr,long eventTime){ addPoint(sx,sy,pr,eventTime,true); }
        void addPoint(float sx,float sy,float pr,long eventTime,boolean flush){
            if(curSnapped) return; // shape already snapped; lift to commit
            if(Float.isNaN(sx)||Float.isNaN(sy)) return;
            if(Float.isNaN(pr)||Float.isInfinite(pr)) pr=0.5f;
            pr=Math.max(0f,Math.min(1.2f,pr));
            float x=(sx-offX)/scale,y=(sy-offY)/scale; // inline, no alloc
            if(cur.pts.isEmpty()){ curFeel=prefs.getInt("penFeel",0);
                curSmooth=prefs.getInt("smooth",0); hlDrawn=0; }
            int sm=curFeel==0?0:curSmooth; // Saber式: no input smoothing
            // power-save must NOT throttle input sampling/smoothing
            if(sm>0&&hasSmooth){
                float a=1f-sm*0.035f; // v2.9: light touch only, outline streamline does the smoothing (double smoothing felt sticky)
                x=smoothX+a*(x-smoothX); y=smoothY+a*(y-smoothY);
            }
            smoothX=x; smoothY=y; hasSmooth=true;
            if(!cur.pts.isEmpty()){
                float[] last=cur.pts.get(cur.pts.size()-1);
                float dx=x-last[0], dy=y-last[1];
                // cap at 1.0 page px: zoomed out must not permanently
                // throw away detail (was up to 8.5px at min zoom)
                float minD=Math.min(1.0f,Math.max(0.35f,1.7f/Math.max(0.2f,scale)));
                if(dx*dx+dy*dy<minD*minD) return;
            }
            cur.pts.add(new float[]{x,y,pr}); cur.touch(x,y);
            if(cur.times==null) cur.times=new ArrayList<Long>();
            cur.times.add(eventTime);
            // shape-hold: significant movement resets the stillness timer
            if(toolMode==0&&cur.tool!=PEN_HL&&cur.tool!=PEN_TAPE){
                if(cur.pts.size()==1||Math.hypot(x-holdAnchorX,y-holdAnchorY)>7f){
                    holdAnchorX=x; holdAnchorY=y;
                    holdSince=System.currentTimeMillis();
                    ui.removeCallbacks(shapeHoldCheck);
                    if(prefs.getBoolean("shapeSnapHold",true))
                        ui.postDelayed(shapeHoldCheck,520);
                }
            }
            dbgSamples[dbgSampleIdx++%dbgSamples.length]=System.currentTimeMillis();
            if(!flush) return; // historical batch: render once at end
            if(cur.tool==PEN_HL) refreshHlOverlay();
            int from=Math.max(0,cur.pts.size()-8);
            tmpRect.set(x,y,x,y);
            for(int i=from;i<cur.pts.size();i++){ float[] q=cur.pts.get(i); tmpRect.union(q[0],q[1]); }
            tmpRect.inset(-(cur.base*4+18),-(cur.base*4+18));
            invalidateScreen(tmpRect);
        }
        void refreshHlOverlay(){
            if(hlOverlay==null||hlOverlay.getWidth()!=pageW||hlOverlay.getHeight()!=pageH){
                if(hlOverlay!=null) hlOverlay.recycle();
                hlOverlay=Bitmap.createBitmap(pageW,pageH,Bitmap.Config.ARGB_8888);
                hlOverlayCanvas=new Canvas(hlOverlay); hlOverlayDirty=null;
            }
            // Incremental: uniform-width highlighter = union of round-cap
            // capsules, identical shape to outline but only new segments
            // are drawn per event (was whole-stroke redraw per sample).
            Paint hp=new Paint(Paint.ANTI_ALIAS_FLAG);
            hp.setStyle(Paint.Style.STROKE); hp.setStrokeCap(Paint.Cap.ROUND);
            hp.setStrokeJoin(Paint.Join.ROUND);
            hp.setStrokeWidth(cur.base*3.2f);
            hp.setColor((displayMode?displayColor(cur.color):cur.color)|0xFF000000);
            int from=Math.max(0,hlDrawn-1);
            if(hlDrawn==0&&!cur.pts.isEmpty()){
                float[] q0=cur.pts.get(0);
                hp.setStyle(Paint.Style.FILL);
                hlOverlayCanvas.drawCircle(q0[0],q0[1],cur.base*1.6f,hp);
                hp.setStyle(Paint.Style.STROKE);
            }
            for(int i2=from+1;i2<cur.pts.size();i2++){
                float[] a2=cur.pts.get(i2-1), b2=cur.pts.get(i2);
                hlOverlayCanvas.drawLine(a2[0],a2[1],b2[0],b2[1],hp);
            }
            hlDrawn=cur.pts.size();
            cur.ensureBBox();
            hlOverlayDirty=new RectF(cur.minX,cur.minY,cur.maxX,cur.maxY);
            hlOverlayDirty.inset(-(cur.base*4+18),-(cur.base*4+18));
        }
        void clearHlOverlay(){
            if(hlOverlay!=null&&hlOverlayDirty!=null){
                hlOverlayCanvas.drawRect(hlOverlayDirty,clearPaint); hlOverlayDirty=null;
            }
            hlDrawn=0;
        }
        /** Stroke end: render outline once into the page cache bitmap. */
        void commitCur(){
            if(cur==null||cur.tool==9) return;
            if(cache==null||hlCache==null){
                // caches still rendering in background; queue a redraw
                // (runs after touch-up clears cur, so stroke is included)
                ui.post(new Runnable(){public void run(){ fullRedraw(); }});
                if(cur.tool==PEN_HL) clearHlOverlay();
                cur.ensureBBox();
                RectF r0=new RectF(cur.minX,cur.minY,cur.maxX,cur.maxY);
                r0.inset(-(cur.base*4+18),-(cur.base*4+18));
                invalidateScreen(r0);
                return;
            }
            Stroke committing=cur; cur=null; // committed rendering (radius comp)
            drawStroke(committing.tool==PEN_HL?hlCanvas:cacheCanvas,committing);
            cur=committing;
            if(cur.tool==PEN_HL) clearHlOverlay();
            cur.ensureBBox();
            RectF r=new RectF(cur.minX,cur.minY,cur.maxX,cur.maxY);
            r.inset(-(cur.base*4+18),-(cur.base*4+18));
            invalidateScreen(r);
        }
        /** Ramer-Douglas-Peucker simplification on stroke end: fewer stored
         *  points = faster save/load/full-redraw on dense pages. */
        void simplify(Stroke st){
            int n=st.pts.size(); if(n<8) return;
            boolean[] keep=new boolean[n]; keep[0]=keep[n-1]=true;
            simplifyRec(st.pts,0,n-1,0.75f,keep,0);
            ArrayList<float[]> out=new ArrayList<float[]>();
            for(int i=0;i<n;i++) if(keep[i]) out.add(st.pts.get(i));
            if(out.size()>=2&&out.size()<n){ st.pts.clear(); st.pts.addAll(out); st.cachedPath=null; st.cachedPts=-1; }
        }
        void simplifyRec(List<float[]> pts,int a,int b,float eps,boolean[] keep,int depth){
            if(b<=a+1||depth>48) return; // depth cap: no stack overflow on huge strokes
            float[] A=pts.get(a), B=pts.get(b);
            float dx=B[0]-A[0], dy=B[1]-A[1];
            float len=(float)Math.sqrt(dx*dx+dy*dy);
            float maxD=-1; int maxI=-1;
            for(int i=a+1;i<b;i++){
                float[] q=pts.get(i);
                float d=len<0.001f?(float)Math.hypot(q[0]-A[0],q[1]-A[1])
                    :Math.abs(dy*q[0]-dx*q[1]+B[0]*A[1]-B[1]*A[0])/len;
                if(d>maxD){ maxD=d; maxI=i; }
            }
            if(maxD>eps&&maxI>0){ keep[maxI]=true;
                simplifyRec(pts,a,maxI,eps,keep,depth+1); simplifyRec(pts,maxI,b,eps,keep,depth+1); }
        }
        /** Partial erase: split strokes at the eraser radius instead of
         *  deleting whole strokes. One snapshot per erase session. */
        void eraseAt(float sx,float sy){
            float[] p=toPage(sx,sy);
            eraserX=p[0]; eraserY=p[1];
            float radius=prefs.getInt("eraserSize",26);
            float r2=radius*radius;
            List<Stroke> affected=new ArrayList<Stroke>();
            for(Stroke st:strokes){
                st.ensureBBox();
                if(p[0]<st.minX-radius||p[0]>st.maxX+radius
                    ||p[1]<st.minY-radius||p[1]>st.maxY+radius) continue;
                for(float[] q:st.pts){ float dx=q[0]-p[0],dy=q[1]-p[1];
                    if(dx*dx+dy*dy<r2){ affected.add(st); break; } }
            }
            if(affected.isEmpty()){ invalidate(); return; }
            if(!eraseSnapTaken){ pushSnapshot(); eraseSnapTaken=true; }
            RectF region=null;
            for(Stroke st:affected){
                RectF r=new RectF(st.minX,st.minY,st.maxX,st.maxY);
                if(region==null) region=r; else region.union(r);
                int idx=strokes.indexOf(st);
                strokes.remove(idx);
                // split into runs of points outside the eraser circle
                List<float[]> run=new ArrayList<float[]>();
                List<Stroke> pieces=new ArrayList<Stroke>();
                for(float[] q:st.pts){
                    float dx=q[0]-p[0],dy=q[1]-p[1];
                    if(dx*dx+dy*dy<r2){
                        if(run.size()>=2) pieces.add(pieceOf(st,run));
                        run=new ArrayList<float[]>();
                    }else run.add(q);
                }
                if(run.size()>=2) pieces.add(pieceOf(st,run));
                strokes.addAll(idx,pieces);
            }
            if(region!=null) redrawRegion(region);
            save();
        }
        Stroke pieceOf(Stroke src,List<float[]> pts){
            Stroke n=copyStrokeMeta(src);
            n.pts.addAll(pts); n.ensureBBox(); return n;
        }
        Object[] snapshot(){
            // v4.0 shallow: point arrays shared (immutable once added).
            // Deep-copying every point on the UI thread before erase/
            // delete/recolor could block for seconds on a dense page.
            // Move/scale mutate points in place, so they use inverse
            // undo actions instead of snapshots (see below).
            List<Stroke> ss=snapshotStrokes(strokes,false);
            List<PageImage> ii=new ArrayList<PageImage>();
            for(PageImage im:images) ii.add(im.copy());
            return new Object[]{"snap",ss,ii};
        }
        void restoreSnap(Object[] a){
            strokes=(List<Stroke>)a[1];
            // undo of image delete: .trash restore + decode happen in
            // decodeMissingImages() on IO_EXEC, never on the UI thread
            for(PageImage im:(List<PageImage>)a[2]){ im.bmp=null; im.darkDone=false; }
            for(PageImage im:images) if(im.bmp!=null) im.bmp.recycle();
            images=(List<PageImage>)a[2];
            selected.clear(); selImages.clear(); selBounds=null;
            saveImages(); fullRedraw(); save(); updateSelBar();
        }
        void pushSnapshot(){ undoStack.add(snapshot());
            long pts=0; for(Stroke st:strokes) pts+=st.pts.size();
            int cap=pts>120000?5:(pts>40000?10:30);
            while(undoStack.size()>cap) undoStack.remove(0);
            redoStack.clear(); }
        void undo(){
            if(undoStack.isEmpty()) return;
            Object[] a=undoStack.remove(undoStack.size()-1);
            if(a[0].equals("snap")){ redoStack.add(snapshot()); restoreSnap(a); return; }
            if(a[0].equals("move")||a[0].equals("scale")){
                applyInverse(a,true); redoStack.add(a);
                computeBounds(); saveImages(); fullRedraw(); save(); return; }
            RectF region=null;
            if(a[0].equals("add")){ Stroke st=(Stroke)a[1]; st.ensureBBox();
                region=new RectF(st.minX,st.minY,st.maxX,st.maxY); strokes.remove(st); }
            else { for(Stroke st:(List<Stroke>)a[1]){ st.ensureBBox();
                    RectF r=new RectF(st.minX,st.minY,st.maxX,st.maxY);
                    if(region==null)region=r; else region.union(r); }
                strokes.addAll((List<Stroke>)a[1]); }
            redoStack.add(a); if(region!=null) redrawRegion(region); else fullRedraw(); save();
        }
        void redo(){
            if(redoStack.isEmpty()) return;
            Object[] a=redoStack.remove(redoStack.size()-1);
            if(a[0].equals("snap")){ undoStack.add(snapshot()); restoreSnap(a); return; }
            if(a[0].equals("move")||a[0].equals("scale")){
                applyInverse(a,false); undoStack.add(a);
                computeBounds(); saveImages(); fullRedraw(); save(); return; }
            RectF region=null;
            if(a[0].equals("add")){ Stroke st=(Stroke)a[1]; st.ensureBBox();
                region=new RectF(st.minX,st.minY,st.maxX,st.maxY); strokes.add(st); }
            else { for(Stroke st:(List<Stroke>)a[1]){ st.ensureBBox();
                    RectF r=new RectF(st.minX,st.minY,st.maxX,st.maxY);
                    if(region==null)region=r; else region.union(r); }
                strokes.removeAll((List<Stroke>)a[1]); }
            undoStack.add(a); if(region!=null) redrawRegion(region); else fullRedraw(); save();
        }
        /** Inverse undo for move/scale without deep snapshots.
         *  move: {move, strokes, images, dx, dy}
         *  scale:{scale, strokes, images, cx, cy, f, imgRects(float[][])} */
        void applyInverse(Object[] a,boolean undoing){
            List<Stroke> ss=(List<Stroke>)a[1];
            List<PageImage> ii=(List<PageImage>)a[2];
            if(a[0].equals("move")){
                float dx=(Float)a[3]*(undoing?-1:1), dy=(Float)a[4]*(undoing?-1:1);
                for(Stroke st:ss){ for(float[] q:st.pts){ q[0]+=dx; q[1]+=dy; } st.dirtyBBox(); }
                for(PageImage im:ii){ im.x+=dx; im.y+=dy; }
            }else{
                float cx=(Float)a[3], cy=(Float)a[4], f=(Float)a[5];
                float k=undoing?1f/f:f;
                for(Stroke st:ss){ for(float[] q:st.pts){
                    q[0]=cx+(q[0]-cx)*k; q[1]=cy+(q[1]-cy)*k; } st.dirtyBBox(); }
                float[][] rects=(float[][])a[6];
                for(int i=0;i<ii.size()&&i<rects.length;i++){
                    PageImage im=ii.get(i);
                    if(undoing){ im.x=rects[i][0]; im.y=rects[i][1];
                        im.w=rects[i][2]; im.h=rects[i][3]; }
                    else{ im.x=cx+(rects[i][0]-cx)*f; im.y=cy+(rects[i][1]-cy)*f;
                        im.w=rects[i][2]*f; im.h=rects[i][3]*f; }
                }
            }
            selected.clear(); selected.addAll(ss);
            selImages.clear(); selImages.addAll(ii);
        }
        boolean hasSelection(){ return !selected.isEmpty()||!selImages.isEmpty(); }
        boolean hasClipboard(){ return (clipboard!=null&&!clipboard.isEmpty())||(clipboardImages!=null&&!clipboardImages.isEmpty()); }
        void clearSelection(){ selected.clear(); selImages.clear(); selBounds=null; dragDX=dragDY=0; invalidate(); updateSelBar(); }
        void computeBounds(){
            selBounds=null;
            for(Stroke st:selected) for(float[] q:st.pts){
                if(selBounds==null) selBounds=new RectF(q[0],q[1],q[0],q[1]);
                else selBounds.union(q[0],q[1]);
            }
            for(PageImage im:selImages){
                if(selBounds==null) selBounds=new RectF(im.x,im.y,im.x+im.w,im.y+im.h);
                else selBounds.union(im.x,im.y,im.x+im.w,im.y+im.h);
            }
        }
        boolean inPoly(float x,float y,List<float[]> poly){
            boolean inside=false;
            for(int i=0,j=poly.size()-1;i<poly.size();j=i++){
                float xi=poly.get(i)[0],yi=poly.get(i)[1],xj=poly.get(j)[0],yj=poly.get(j)[1];
                if(((yi>y)!=(yj>y))&&(x<(xj-xi)*(y-yi)/(yj-yi)+xi)) inside=!inside;
            }
            return inside;
        }
        void finishLasso(){
            selected.clear(); selImages.clear();
            if(lassoPts!=null&&lassoPts.size()>2){
                for(Stroke st:strokes){
                    if(st.pts.isEmpty()) continue;
                    float cx=0,cy=0; for(float[] q:st.pts){cx+=q[0];cy+=q[1];}
                    cx/=st.pts.size(); cy/=st.pts.size();
                    if(inPoly(cx,cy,lassoPts)) selected.add(st);
                }
                for(PageImage im:images) if(inPoly(im.x+im.w/2,im.y+im.h/2,lassoPts)) selImages.add(im);
            }
            lassoPts=null; computeBounds(); invalidate(); updateSelBar();
            if(hasSelection()) toast("揀咗 "+selected.size()+" 筆"+(selImages.size()>0?"＋"+selImages.size()+" 圖":"")+"，拖框入面可以搬");
        }
        void recolorSelected(){
            if(selected.isEmpty()) return;
            pushSnapshot();
            for(Stroke st:selected) if(st.tool!=PEN_HL&&st.tool!=PEN_TAPE) st.color=color;
            fullRedraw(); save();
        }
        void deleteSelected(){
            if(!hasSelection()) return;
            pushSnapshot();
            strokes.removeAll(selected);
            for(PageImage im:selImages){ images.remove(im);
                // defer file deletion until undo snapshot expires (page load
                // purges .trash), so undo can restore the image; rename on IO
                final File f=new File(pageFile.getParent(),im.file);
                final File trash=new File(pageFile.getParent(),
                    im.file+".trash"+System.currentTimeMillis());
                IO_EXEC.execute(new Runnable(){public void run(){ f.renameTo(trash); }});
                if(im.bmp!=null){ im.bmp.recycle(); im.bmp=null; } }
            clearSelection(); saveImages(); fullRedraw(); save();
        }
        void copySelected(){
            if(selected.isEmpty()&&selImages.isEmpty()) return;
            clipboard=snapshotStrokes(selected,false); // shallow, paste offsets copies
            clipboardImages=new ArrayList<PageImage>();
            for(PageImage im:selImages) clipboardImages.add(im.copy());
            updateSelBar();
        }
        void pasteClipboard(){
            if(!hasClipboard()) return;
            pushSnapshot();
            selected.clear(); selImages.clear();
            if(clipboard!=null) for(Stroke st:clipboard){ Stroke n=copyStrokeMeta(st);
                for(float[] q:st.pts) n.pts.add(new float[]{q[0]+48,q[1]+48,q[2]});
                strokes.add(n); selected.add(n); }
            final List<PageImage> pasteImgs=clipboardImages==null?null
                :new ArrayList<PageImage>(clipboardImages);
            computeBounds(); fullRedraw(); save(); updateSelBar();
            if(pasteImgs!=null&&!pasteImgs.isEmpty()){
                final File pf=pageFile;
                IO_EXEC.execute(new Runnable(){public void run(){
                    final List<PageImage> added=new ArrayList<PageImage>();
                    for(PageImage im:pasteImgs){
                        // copy the image file so pages stay independent
                        String nn=baseOf(pf)+"_img"+System.currentTimeMillis()
                            +"_"+added.size()+".jpg";
                        try{ InputStream in=new FileInputStream(new File(pf.getParent(),im.file));
                            FileOutputStream o=new FileOutputStream(new File(pf.getParent(),nn));
                            byte[] buf=new byte[65536]; int r;
                            while((r=in.read(buf))>0) o.write(buf,0,r);
                            in.close(); o.close();
                            added.add(new PageImage(nn,im.x+48,im.y+48,im.w,im.h));
                        }catch(Exception e){}
                    }
                    ui.post(new Runnable(){public void run(){
                        if(!pf.equals(pageFile)||disposed) return;
                        images.addAll(added); selImages.addAll(added);
                        computeBounds(); saveImages(); fullRedraw(); updateSelBar();
                    }});
                }});
            } else saveImages();
        }
        void scaleSelected(float f){
            if(!hasSelection()||selBounds==null) return;
            float cx=selBounds.centerX(), cy=selBounds.centerY();
            float[][] rects=new float[selImages.size()][4];
            for(int i=0;i<selImages.size();i++){ PageImage im=selImages.get(i);
                rects[i]=new float[]{im.x,im.y,im.w,im.h}; }
            undoStack.add(new Object[]{"scale",new ArrayList<Stroke>(selected),
                new ArrayList<PageImage>(selImages),cx,cy,f,rects});
            redoStack.clear();
            for(Stroke st:selected){ for(float[] q:st.pts){ q[0]=cx+(q[0]-cx)*f; q[1]=cy+(q[1]-cy)*f; } st.dirtyBBox(); }
            for(PageImage im:selImages){
                im.x=cx+(im.x-cx)*f; im.y=cy+(im.y-cy)*f; im.w*=f; im.h*=f;
            }
            computeBounds(); saveImages(); fullRedraw(); save();
        }
        List<PageImage> readImages(File pf){
            List<PageImage> r=new ArrayList<PageImage>();
            try{ BufferedReader br=new BufferedReader(new InputStreamReader(new FileInputStream(new File(pf.getParent(),baseOf(pf)+".images")),"UTF-8"));
                String l; while((l=br.readLine())!=null){ String[] p=l.split(",");
                    if(p.length==5) r.add(new PageImage(p[0],Float.parseFloat(p[1]),Float.parseFloat(p[2]),Float.parseFloat(p[3]),Float.parseFloat(p[4]))); }
                br.close(); }catch(Exception e){}
            return r;
        }
        void loadImages(File pf){
            for(PageImage im:images) if(im.bmp!=null) im.bmp.recycle();
            images=readImages(pf);
        }
        void saveImages(){
            if(pageFile==null) return;
            StringBuilder sb=new StringBuilder();
            for(PageImage im:images) sb.append(im.file).append(",").append(im.x).append(",").append(im.y)
                .append(",").append(im.w).append(",").append(im.h).append("\n");
            final File out=new File(pageFile.getParent(),baseOf(pageFile)+".images");
            final String text=sb.toString();
            // same queue as page saves: a load barrier waits for this too
            SAVE_EXEC.execute(new Runnable(){public void run(){ writeText(out,text); }});
        }
        void insertImage(final Bitmap bm) throws Exception{
            // flatten+JPEG encode on IO_EXEC (was UI); display uses bm
            // directly so no decode is needed to show it
            pushSnapshot();
            final String name=baseOf(pageFile)+"_img"+System.currentTimeMillis()+".jpg";
            final File out=new File(pageFile.getParent(),name);
            float w=Math.min(pageW*0.55f,bm.getWidth()), h=w*bm.getHeight()/bm.getWidth();
            if(h>pageH*0.7f){ h=pageH*0.7f; w=h*bm.getWidth()/bm.getHeight(); }
            PageImage im=new PageImage(name,(pageW-w)/2,(pageH-h)/2,w,h);
            im.bmp=bm;
            images.add(im); saveImages(); strokeGen++;
            selected.clear(); selImages.clear(); selImages.add(im); computeBounds();
            fullRedraw(); updateSelBar();
            IO_EXEC.execute(new Runnable(){public void run(){
                try{
                    Bitmap flat=Bitmap.createBitmap(bm.getWidth(),bm.getHeight(),
                        Bitmap.Config.ARGB_8888);
                    Canvas c=new Canvas(flat); c.drawColor(Color.WHITE);
                    c.drawBitmap(bm,0,0,null);
                    FileOutputStream fos=new FileOutputStream(out);
                    flat.compress(Bitmap.CompressFormat.JPEG,92,fos); // keep photo quality; only Notion sync compresses
                    fos.close(); flat.recycle();
                }catch(Exception e){}
            }});
        }
        void insertText(String t,float px,float py) throws Exception{
            pushSnapshot();
            Paint tp=new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setTextSize(54); tp.setColor(color==0xFFFFFFFF?0xFF111111:color);
            tp.setTypeface(Typeface.DEFAULT_BOLD);
            String[] lines=t.split("\n");
            float tw=0; for(String ln:lines) tw=Math.max(tw,tp.measureText(ln));
            int bw=Math.max(40,(int)tw+24), bh=lines.length*68+20;
            Bitmap bm=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(bm);
            for(int i=0;i<lines.length;i++) c.drawText(lines[i],12,56+i*68,tp);
            String name=baseOf(pageFile)+"_img"+System.currentTimeMillis()+".png";
            final File out=new File(pageFile.getParent(),name);
            final Bitmap fbm=bm;
            IO_EXEC.execute(new Runnable(){public void run(){
                try{ FileOutputStream fos=new FileOutputStream(out);
                    fbm.compress(Bitmap.CompressFormat.PNG,100,fos); fos.close();
                }catch(Exception e){}
            }});
            float w=Math.min(bw,pageW-px-10), h=bh*w/bw;
            PageImage im=new PageImage(name,px,py,w,h);
            im.bmp=bm; images.add(im); saveImages(); strokeGen++;
            selected.clear(); selImages.clear(); selImages.add(im); computeBounds();
            fullRedraw(); updateSelBar();
            final File kwf=new File(pageFile.getParent(),baseOf(pageFile)+".kw.txt");
            final String ft=t.replace("\n"," ");
            IO_EXEC.execute(new Runnable(){public void run(){
                String old=readText(kwf,"");
                writeText(kwf,(old.length()>0?old+" ":"")+ft); }});
            toast("文字已放落，套索可以搬位／放大");
        }

        // ---------- v5.0 masking tape / shape-hold / scratch erase ----------
        float distToStroke(Stroke st,float x,float y){
            float best=1e9f;
            if(st.pts.size()==1){ float[] q=st.pts.get(0);
                return (float)Math.hypot(x-q[0],y-q[1]); }
            for(int i=1;i<st.pts.size();i++){
                float[] a=st.pts.get(i-1), b=st.pts.get(i);
                float dx=b[0]-a[0], dy=b[1]-a[1];
                float len2=dx*dx+dy*dy;
                float t=len2<0.001f?0:Math.max(0,Math.min(1,
                    ((x-a[0])*dx+(y-a[1])*dy)/len2));
                float d=(float)Math.hypot(x-(a[0]+dx*t),y-(a[1]+dy*t));
                if(d<best) best=d;
            }
            return best;
        }
        Stroke tapeAt(float px,float py){
            Stroke hit=null;
            for(Stroke st:strokes){ if(st.layer!=LAYER_TAPE) continue;
                st.ensureBBox();
                float m=st.base/2+14;
                if(px<st.minX-m||px>st.maxX+m||py<st.minY-m||py>st.maxY+m) continue;
                if(distToStroke(st,px,py)<=m) hit=st; // topmost tape wins
            }
            return hit;
        }
        void toggleTape(Stroke st){
            pushSnapshot(); // undoable
            st.revealed=!st.revealed; st.cachedPath=null; st.cachedPts=-1;
            fullRedraw(); save();
            try{ performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); }catch(Exception e){}
        }
        /** Shape-likeness gate for hold-to-snap: a straight line, a closed
         *  round loop, or a closed rectangular loop. Ordinary handwriting
         *  held at the end must NOT snap. */
        boolean looksLikeShape(Stroke st){
            int n=st.pts.size(); if(n<10) return false;
            float minX=1e9f,minY=1e9f,maxX=-1e9f,maxY=-1e9f,len=0;
            for(int i=0;i<n;i++){ float[] q=st.pts.get(i);
                minX=Math.min(minX,q[0]);minY=Math.min(minY,q[1]);
                maxX=Math.max(maxX,q[0]);maxY=Math.max(maxY,q[1]);
                if(i>0){ float[] a=st.pts.get(i-1);
                    len+=(float)Math.hypot(q[0]-a[0],q[1]-a[1]); } }
            float w=maxX-minX,h=maxY-minY;
            float[] f=st.pts.get(0), l=st.pts.get(n-1);
            float chord=(float)Math.hypot(l[0]-f[0],l[1]-f[1]);
            boolean closed=chord<0.32f*Math.max(w,h)&&w>64&&h>64;
            if(!closed){
                if(chord<130||len<chord*1.02f) return false;
                // max deviation from chord must be small (straight)
                float dx=l[0]-f[0],dy=l[1]-f[1];
                float maxD=0;
                for(float[] q:st.pts){
                    float d=Math.abs(dy*q[0]-dx*q[1]+l[0]*f[1]-l[1]*f[0])/chord;
                    if(d>maxD) maxD=d; }
                return maxD<Math.max(10f,chord*0.055f)&&len<chord*1.18f;
            }
            float cx=(minX+maxX)/2,cy=(minY+maxY)/2;
            double mean=0;
            for(float[] q:st.pts) mean+=Math.hypot((q[0]-cx)/(w/2+1),(q[1]-cy)/(h/2+1));
            mean/=n; double var=0;
            for(float[] q:st.pts){ double d=Math.hypot((q[0]-cx)/(w/2+1),(q[1]-cy)/(h/2+1))-mean; var+=d*d; }
            var/=n;
            if(var<0.09) return true; // round loop
            // rectangular loop: most points near the bbox perimeter
            int near=0; float tol=Math.max(16f,0.14f*Math.min(w,h));
            for(float[] q:st.pts){
                float dEdge=Math.min(Math.min(q[0]-minX,maxX-q[0]),
                                     Math.min(q[1]-minY,maxY-q[1]));
                if(dEdge<tol) near++; }
            return near>n*0.72f;
        }
        void tryShapeHoldSnap(){
            if(cur==null||curSnapped||toolMode!=0) return;
            if(!prefs.getBoolean("shapeSnapHold",true)) return;
            if(cur.tool==PEN_HL||cur.tool==PEN_TAPE||cur.tool==9) return;
            if(System.currentTimeMillis()-holdSince<480) return;
            if(!looksLikeShape(cur)) return;
            snapShape(cur); curSnapped=true; cur.times=null;
            cur.ensureBBox();
            RectF r=new RectF(cur.minX,cur.minY,cur.maxX,cur.maxY);
            r.inset(-40,-40); invalidateScreen(r);
            try{ performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); }catch(Exception e){}
        }
        /** Scratch erase anti-misjudge: pen only, setting on, >=3 direction
         *  reversals with long legs, small bbox, high speed, short time,
         *  and the zigzag must overlap an existing stroke. Returns true
         *  if it erased (gesture consumed). */
        boolean tryScratchErase(){
            if(cur==null||scratchDone||toolMode!=0) return false;
            if(!prefs.getBoolean("scratchErase",true)) return false;
            if(cur.tool==PEN_HL||cur.tool==PEN_TAPE||cur.tool==9) return false;
            int n=cur.pts.size(); if(n<14||cur.times==null||cur.times.size()<n) return false;
            long tEnd=cur.times.get(n-1);
            int from=n-1;
            while(from>0&&tEnd-cur.times.get(from-1)<=1100) from--;
            if(n-from<14) return false;
            long dur=Math.max(1,tEnd-cur.times.get(from));
            float minX=1e9f,minY=1e9f,maxX=-1e9f,maxY=-1e9f,path=0;
            for(int i=from;i<n;i++){ float[] q=cur.pts.get(i);
                minX=Math.min(minX,q[0]);minY=Math.min(minY,q[1]);
                maxX=Math.max(maxX,q[0]);maxY=Math.max(maxY,q[1]);
                if(i>from){ float[] a=cur.pts.get(i-1);
                    path+=(float)Math.hypot(q[0]-a[0],q[1]-a[1]); } }
            float w=maxX-minX,h=maxY-minY;
            if(Math.max(w,h)>310||Math.min(w,h)>175) return false; // small bbox
            if(Math.max(w,h)<70) return false;
            float speed=path*1000f/dur; // page px per second
            if(speed<850f) return false; // must be fast (handwriting ~<600)
            boolean horiz=w>=h;
            int reversals=0,lastSign=0;
            float acc=0;
            for(int i=from+1;i<n;i++){
                float[] a=cur.pts.get(i-1), b=cur.pts.get(i);
                acc+=horiz?(b[0]-a[0]):(b[1]-a[1]);
                if(Math.abs(acc)>=30f){ // a real leg, not jitter
                    int sign=acc>0?1:-1;
                    if(lastSign!=0&&sign!=lastSign) reversals++;
                    lastSign=sign; acc=0;
                }
            }
            if(reversals<3) return false;
            // must overlap existing ink (not itself, not tape)
            List<Stroke> targets=new ArrayList<Stroke>();
            for(Stroke st:strokes){
                if(st==cur||st.layer==LAYER_TAPE) continue;
                st.ensureBBox();
                if(st.maxX<minX-24||st.minX>maxX+24
                    ||st.maxY<minY-24||st.minY>maxY+24) continue;
                boolean hit=false;
                for(float[] q:st.pts){
                    if(q[0]<minX-24||q[0]>maxX+24||q[1]<minY-24||q[1]>maxY+24) continue;
                    // distance to scratch polyline (sampled)
                    for(int i=from;i<n;i+=2){ float[] c=cur.pts.get(i);
                        float dx=q[0]-c[0],dy=q[1]-c[1];
                        if(dx*dx+dy*dy<34f*34f){ hit=true; break; } }
                    if(hit) break;
                }
                if(hit) targets.add(st);
            }
            if(targets.isEmpty()) return false;
            RectF region=new RectF(minX,minY,maxX,maxY);
            for(Stroke st:targets){ st.ensureBBox();
                region.union(st.minX,st.minY); region.union(st.maxX,st.maxY); }
            strokes.remove(cur); cur=null; activePointer=-1;
            pushSnapshot(); // undo restores the erased stroke(s)
            strokes.removeAll(targets);
            scratchDone=true;
            ui.removeCallbacks(shapeHoldCheck);
            redrawRegion(region); save();
            try{ performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); }catch(Exception e){}
            toast("塗改擦除咗 "+targets.size()+" 筆（撳復原可以還原）");
            return true;
        }
        void snapShape(Stroke st){
            if(st.pts.size()<3) return;
            float minX=1e9f,minY=1e9f,maxX=-1e9f,maxY=-1e9f;
            for(float[] q:st.pts){ minX=Math.min(minX,q[0]);minY=Math.min(minY,q[1]);maxX=Math.max(maxX,q[0]);maxY=Math.max(maxY,q[1]); }
            float w=maxX-minX,h=maxY-minY,cx=(minX+maxX)/2,cy=(minY+maxY)/2;
            float[] first=st.pts.get(0), last=st.pts.get(st.pts.size()-1);
            float pr=0; for(float[] q:st.pts) pr+=q[2]; pr/=st.pts.size();
            List<float[]> np=new ArrayList<float[]>();
            boolean closed=Math.hypot(last[0]-first[0],last[1]-first[1])<0.35*Math.max(w,h);
            if(!closed||w>3*h||h>3*w){
                // straight line (arrow if end hook: last segment turns back)
                for(int i=0;i<=20;i++) np.add(new float[]{first[0]+(last[0]-first[0])*i/20f,first[1]+(last[1]-first[1])*i/20f,pr});
            }else{
                // circle vs rect: radius variance
                double mean=0; for(float[] q:st.pts) mean+=Math.hypot((q[0]-cx)/(w/2+1),(q[1]-cy)/(h/2+1));
                mean/=st.pts.size(); double var=0;
                for(float[] q:st.pts){ double d=Math.hypot((q[0]-cx)/(w/2+1),(q[1]-cy)/(h/2+1))-mean; var+=d*d; }
                var/=st.pts.size();
                if(var<0.08){
                    for(int i=0;i<=40;i++){ double a=i*Math.PI/20;
                        np.add(new float[]{cx+(float)Math.cos(a)*w/2,cy+(float)Math.sin(a)*h/2,pr}); }
                }else{
                    float[][] corners={{minX,minY},{maxX,minY},{maxX,maxY},{minX,maxY},{minX,minY}};
                    for(int e2=0;e2<4;e2++) for(int i=0;i<10;i++)
                        np.add(new float[]{corners[e2][0]+(corners[e2+1][0]-corners[e2][0])*i/10f,
                                           corners[e2][1]+(corners[e2+1][1]-corners[e2][1])*i/10f,pr});
                    np.add(new float[]{minX,minY,pr});
                }
            }
            st.pts.clear(); st.pts.addAll(np); st.dirtyBBox();
        }
        public boolean onTouchEvent(MotionEvent e){
            // page still loading (or open-scan pending): ink drawn now
            // would be replaced by the load result, so ignore touches
            if(loading||pageFile==null) return true;
            int action=e.getActionMasked(); int idx=e.getActionIndex();
            int toolType=e.getToolType(idx);
            boolean isStylus=toolType==MotionEvent.TOOL_TYPE_STYLUS||toolType==MotionEvent.TOOL_TYPE_ERASER;
            if(isStylus){ stylusNear=true; stylusTime=System.currentTimeMillis(); }
            updateDebug(e,idx);
            boolean palmOn=prefs.getBoolean("palm",true);
            boolean fingerDraw=prefs.getBoolean("finger",false);
            // MotionEvent.getX() is already view-local; raw coords are only
            // shown in the debug overlay to verify Create Pad mapping.
            if(action==MotionEvent.ACTION_CANCEL){
                // discard in-progress work, never commit/save it
                if(cur!=null&&cur.tool!=9){
                    strokes.remove(cur);
                    if(cur.tool==PEN_HL) clearHlOverlay();
                    cur.ensureBBox();
                    redrawRegion(new RectF(cur.minX,cur.minY,cur.maxX,cur.maxY));
                }
                if(erasing&&eraseSnapTaken&&!undoStack.isEmpty()){
                    Object[] a=undoStack.remove(undoStack.size()-1);
                    if(a[0].equals("snap")) restoreSnap(a);
                }
                cur=null; activePointer=-1; panning=false; panStylus=false; lastDist=0; pinching=false; pinchId0=pinchId1=-1;
                tapeTapCand=null; curSnapped=false; scratchDone=false;
                ui.removeCallbacks(shapeHoldCheck);
                lassoPts=null; movingSel=false; dragDX=dragDY=0;
                erasing=false; eraseSnapTaken=false; eraserX=-1;
                invalidate(); return true;
            }
            if(e.getPointerCount()>=2&&cur==null&&!isStylus){
                if(pageLocked){ pinching=false; pinchId0=pinchId1=-1; lastDist=0; return true; }
                if(palmOn&&stylusNear&&System.currentTimeMillis()-stylusTime<800) return true;
                if(action==MotionEvent.ACTION_POINTER_UP){
                    // one finger lifts: rebase single-finger pan onto the
                    // REMAINING finger at its current position, so the next
                    // MOVE delta starts from there instead of jumping to a
                    // stale lastX/lastY from before the pinch.
                    int rem=idx==0?1:0;
                    pinching=false; pinchId0=pinchId1=-1; lastDist=0;
                    panning=true; panStylus=false; activePointer=e.getPointerId(rem);
                    lastX=e.getX(rem); lastY=e.getY(rem);
                    return true;
                }
                int i0=e.findPointerIndex(pinchId0), i1=e.findPointerIndex(pinchId1);
                if(!pinching||i0<0||i1<0||action==MotionEvent.ACTION_POINTER_DOWN){
                    // (re)base: track the two pointer IDs actually down and
                    // their midpoint/distance; no transform this event.
                    pinchId0=e.getPointerId(0); pinchId1=e.getPointerId(1);
                    lastMidX=(e.getX(0)+e.getX(1))/2; lastMidY=(e.getY(0)+e.getY(1))/2;
                    float dx0=e.getX(0)-e.getX(1), dy0=e.getY(0)-e.getY(1);
                    lastDist=(float)Math.sqrt(dx0*dx0+dy0*dy0);
                    pinching=true; panning=false;
                    return true;
                }
                if(action==MotionEvent.ACTION_MOVE){
                    float dx=e.getX(i0)-e.getX(i1), dy=e.getY(i0)-e.getY(i1);
                    float dist=(float)Math.sqrt(dx*dx+dy*dy);
                    float midX=(e.getX(i0)+e.getX(i1))/2, midY=(e.getY(i0)+e.getY(i1))/2;
                    if(dist>0&&lastDist>0){
                        float ns=Math.max(0.2f,Math.min(6f,scale*dist/lastDist));
                        // page point under the PREVIOUS midpoint lands under
                        // the NEW midpoint: scale about the focal midpoint
                        // plus pan by the midpoint delta, in one transform.
                        offX=midX-(lastMidX-offX)*ns/scale;
                        offY=midY-(lastMidY-offY)*ns/scale;
                        scale=ns; invalidate(); updateZoom();
                    }
                    lastDist=dist; lastMidX=midX; lastMidY=midY;
                }
                return true;
            }
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_MOVE)
                try{ requestUnbufferedDispatch(e); }catch(Exception x){}
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
                if(sheetPanel!=null&&sheetPanel.getVisibility()==View.VISIBLE)
                    sheetPanel.setVisibility(View.GONE);
                // palm rejection: stylus active/hovering -> ignore finger;
                // a large contact (palm) never pans or draws
                boolean largeTouch=!isStylus&&e.getTouchMajor(idx)>dp(30);
                // v5.0: a small finger tap ON a tape toggles it even while
                // the stylus hovers nearby (studying); a palm (large
                // contact) still never does.
                if(!isStylus&&!largeTouch&&!panMode&&!pageLocked&&cur==null
                    &&(toolMode==5||(toolMode==0&&!fingerDraw))){
                    float[] ppTp0=toPage(e.getX(idx),e.getY(idx));
                    if(ppTp0[0]>=0&&ppTp0[1]>=0&&ppTp0[0]<=pageW&&ppTp0[1]<=pageH){
                        Stroke hit0=tapeAt(ppTp0[0],ppTp0[1]);
                        if(hit0!=null){ tapeTapCand=hit0; tapeTapFinger=true;
                            tapeDownX=e.getX(idx); tapeDownY=e.getY(idx);
                            tapeDownTime=System.currentTimeMillis();
                            activePointer=e.getPointerId(idx); return true; }
                    }
                }
                if(!isStylus&&palmOn&&(cur!=null||largeTouch
                    ||(stylusNear&&System.currentTimeMillis()-stylusTime<800))) return true;
                if(panMode){ if(pageLocked) return true;
                    panning=true; panStylus=isStylus; activePointer=e.getPointerId(idx); lastX=e.getX(idx); lastY=e.getY(idx); return true; }
                if(toolMode==4){ float[] ppT=toPage(e.getX(idx),e.getY(idx));
                    if(ppT[0]>=0&&ppT[1]>=0&&ppT[0]<=pageW&&ppT[1]<=pageH)
                        textDialog(ppT[0],ppT[1]);
                    return true; }
                // v5.0 tape tap: tape tool (pen/finger) or plain finger tap
                // on a tape toggles reveal; dragging instead draws/pans.
                if(!pageLocked&&(toolMode==5||(!isStylus&&!fingerDraw))){
                    float[] ppTp=toPage(e.getX(idx),e.getY(idx));
                    if(ppTp[0]>=0&&ppTp[1]>=0&&ppTp[0]<=pageW&&ppTp[1]<=pageH){
                        Stroke hit=tapeAt(ppTp[0],ppTp[1]);
                        if(hit!=null){ tapeTapCand=hit; tapeTapFinger=!isStylus;
                            tapeDownX=e.getX(idx); tapeDownY=e.getY(idx);
                            tapeDownTime=System.currentTimeMillis();
                            activePointer=e.getPointerId(idx); return true; }
                    }
                }
                if(!isStylus&&!fingerDraw){ if(pageLocked) return true;
                    panning=true; panStylus=false; activePointer=e.getPointerId(idx); lastX=e.getX(idx); lastY=e.getY(idx); return true; }
                // v2.9: pen down OUTSIDE the paper moves the paper, never draws
                { float[] pp0=toPage(e.getX(idx),e.getY(idx));
                  if(pp0[0]<0||pp0[1]<0||pp0[0]>pageW||pp0[1]>pageH){
                      if(pageLocked) return true;
                      panning=true; panStylus=isStylus; activePointer=e.getPointerId(idx);
                      lastX=e.getX(idx); lastY=e.getY(idx); return true; } }
                if(cur!=null) return true;
                activePointer=e.getPointerId(idx); hasSmooth=false;
                if(toolMode==2){
                    float[] pp=toPage(e.getX(idx),e.getY(idx));
                    if(hasSelection()&&selBounds!=null&&selBounds.contains(pp[0],pp[1])){
                        movingSel=true; moveStartX=pp[0]; moveStartY=pp[1]; dragDX=dragDY=0;
                    }else{ clearSelection(); lassoPts=new ArrayList<float[]>(); lassoPts.add(pp); }
                    return true;
                }
                if(toolMode==1||toolType==MotionEvent.TOOL_TYPE_ERASER){
                    erasing=true; eraseSnapTaken=false;
                    eraseAt(e.getX(idx),e.getY(idx)); cur=new Stroke(9,0,0);
                }
                else{ curSnapped=false; scratchDone=false;
                    if(toolMode==5){ cur=new Stroke(PEN_TAPE,0xFFF0B93E,46f);
                        cur.layer=LAYER_TAPE; }
                    else cur=new Stroke(penType,color,baseSize);
                    strokes.add(cur);
                    addPoint(e.getX(idx),e.getY(idx),e.getPressure(idx),e.getEventTime()); }
                return true;
            }
            if(action==MotionEvent.ACTION_MOVE){
                if(tapeTapCand!=null){
                    int ti=activePointer>=0?e.findPointerIndex(activePointer):0;
                    if(ti<0) ti=0;
                    float mdx=e.getX(ti)-tapeDownX, mdy=e.getY(ti)-tapeDownY;
                    if(mdx*mdx+mdy*mdy>dp(14)*dp(14)){
                        boolean wasFinger=tapeTapFinger; tapeTapCand=null;
                        if(wasFinger){ if(pageLocked) return true;
                            panning=true; panStylus=false;
                            lastX=e.getX(ti); lastY=e.getY(ti); }
                        else{ curSnapped=false; scratchDone=false;
                            cur=new Stroke(PEN_TAPE,0xFFF0B93E,46f);
                            cur.layer=LAYER_TAPE; strokes.add(cur);
                            hasSmooth=false;
                            addPoint(tapeDownX,tapeDownY,0.6f,e.getEventTime());
                            addPoint(e.getX(ti),e.getY(ti),e.getPressure(ti),e.getEventTime()); }
                    }
                    return true;
                }
                if(panning&&cur==null){
                    if(!panStylus&&palmOn&&stylusNear&&System.currentTimeMillis()-stylusTime<800){
                        panning=false; return true; }
                    int pi=activePointer>=0?e.findPointerIndex(activePointer):0;
                    if(pi<0) pi=0;
                    offX+=e.getX(pi)-lastX; offY+=e.getY(pi)-lastY;
                    lastX=e.getX(pi); lastY=e.getY(pi); invalidate(); saveViewport(); return true; }
                if(toolMode==2&&(lassoPts!=null||movingSel)){
                    int i2=e.findPointerIndex(activePointer); if(i2<0) i2=0;
                    float[] pp=toPage(e.getX(i2),e.getY(i2));
                    if(movingSel){ dragDX=pp[0]-moveStartX; dragDY=pp[1]-moveStartY; }
                    else lassoPts.add(pp);
                    invalidate(); return true;
                }
                if(cur==null) return true;
                int i=e.findPointerIndex(activePointer); if(i<0) return true;
                if(cur.tool==9){ eraseAt(e.getX(i),e.getY(i)); return true; }
                int hist=e.getHistorySize();
                for(int h=0;h<hist;h++)
                    addPoint(e.getHistoricalX(i,h),e.getHistoricalY(i,h),
                        e.getHistoricalPressure(i,h),e.getHistoricalEventTime(h),false);
                addPoint(e.getX(i),e.getY(i),e.getPressure(i),e.getEventTime());
                // scratch erase: stylus only, never finger/eraser-end
                if(cur!=null&&e.getToolType(i)==MotionEvent.TOOL_TYPE_STYLUS
                    &&cur.pts.size()%3==0) tryScratchErase();
                return true;
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP){
                if(tapeTapCand!=null){
                    Stroke hit=tapeTapCand; tapeTapCand=null;
                    float udx=e.getX(idx)-tapeDownX, udy=e.getY(idx)-tapeDownY;
                    if(System.currentTimeMillis()-tapeDownTime<600
                        &&udx*udx+udy*udy<=dp(14)*dp(14)) toggleTape(hit);
                    activePointer=-1; panning=false; return true;
                }
                if(toolMode==2&&(lassoPts!=null||movingSel)){
                    if(movingSel){
                        if(Math.abs(dragDX)>2||Math.abs(dragDY)>2){
                            undoStack.add(new Object[]{"move",
                                new ArrayList<Stroke>(selected),
                                new ArrayList<PageImage>(selImages),dragDX,dragDY});
                            redoStack.clear();
                            for(Stroke st:selected){ for(float[] q:st.pts){ q[0]+=dragDX; q[1]+=dragDY; } st.dirtyBBox(); }
                            for(PageImage im:selImages){ im.x+=dragDX; im.y+=dragDY; }
                            computeBounds(); saveImages(); fullRedraw(); save();
                        }
                        movingSel=false; dragDX=dragDY=0; invalidate();
                    }else finishLasso();
                    activePointer=-1; panning=false; panStylus=false; lastDist=0; return true;
                }
                if(e.getPointerId(idx)==activePointer&&cur!=null){
                    if(cur.tool!=9&&toolMode!=3)
                        addPoint(e.getX(idx),e.getY(idx),e.getPressure(idx),e.getEventTime());
                    if(cur.tool!=9){
                        if(toolMode==3) snapShape(cur);
                        // v2.9: NO simplify on lift. RDP removed points, then
                        // streamline over sparse points cut corners and the
                        // committed stroke visibly shrank vs the preview.
                        // Preview and commit now use identical points.
                        commitCur();
                        undoStack.add(new Object[]{"add",cur}); redoStack.clear();
                    }
                    boolean wasErase=cur.tool==9;
                    cur=null; activePointer=-1; curSnapped=false; scratchDone=false;
                    ui.removeCallbacks(shapeHoldCheck);
                    save();
                    // v4.4: eraser lift returns to previous pen (setting, default on)
                    if(wasErase&&toolMode==1&&prefs.getBoolean("eraserReturnPen",true)){
                        int back=prevPenType>=0?prevPenType:prefs.getInt("penType",PEN_BALL);
                        applyTool(back); buildToolRow(); buildColorRow();
                    }
                }
                erasing=false; eraseSnapTaken=false;
                panning=false; panStylus=false; lastDist=0; pinching=false; pinchId0=pinchId1=-1;
                invalidate(); // settle: bitmap cache -> crisp vector ink
                return true;
            }
            return true;
        }
    }
}
