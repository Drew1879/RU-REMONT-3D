package com.ruremont.planner;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Path;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.concurrent.atomic.AtomicReference;
import android.opengl.Matrix;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import android.graphics.Typeface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.google.ar.core.*;
import org.json.*;
import java.util.ArrayList;
import java.nio.*;
import javax.microedition.khronos.opengles.GL10;
import javax.microedition.khronos.egl.EGLConfig;

public class ScanActivity extends Activity implements GLSurfaceView.Renderer {
    private GLSurfaceView view;
    private volatile Session session;
    private boolean installRequested=false,active=false;
    private volatile boolean running=false;
    private static final int PRE_SCAN=5;
    private volatile int width=1,height=1,stage=PRE_SCAN;
    private Anchor preScanAnchor;
    private PreScanCollector preCollector=new PreScanCollector();
    private volatile PreScanMap.Snapshot preSnapshot=new PreScanMap().snapshot(0,false,false);
    private volatile boolean prePaused=false,preReady=false;
    private final AtomicBoolean preReset=new AtomicBoolean();
    private long preFrame=-1,preFrameTime=-1,preSample=-1,preStable=-1,preLog=-1;
    private volatile String preStatus="Наведи камеру на пол и стены.";
    private static final int EXPORT_CLOUD=105;
    private String pendingCloud;
    // Only the GL thread reads or changes the live ARCore anchor.
    // Saved points are anchor-local, never persistent raw world coordinates.
    private Anchor floorAnchor;
    // All corners are immutable local coordinates under a single floor anchor.
    private final RoomBinding roomBinding=new RoomBinding();
    private final RoomBinding wallBinding=new RoomBinding();
    private final AtomicReference<Point> cornerRequest=new AtomicReference<>();
    private volatile boolean cornerPending=false,anchorConflict=false;
    private double fitAngle=0;
    private final TrackingRecovery recovery=new TrackingRecovery();
    private volatile boolean recoveringFloor=false;
    private long photoRetry=-1;
    private long lastFallbackEvent=-1;
    private final IdentityHashMap<Point,VisualPatch> photoCorners=new IdentityHashMap<>();
    private long visualTime=-1,visualApplied=-1;
    private CornerFit.Result visualPrevious;
    private volatile String visualStatus="Фотоориентиры: 0";
    private volatile int openingWall=-1,latestWall=-1,chosenWall=-1;
    private Spinner wallChoice;
    private volatile float floorY=Float.NaN; // NaN = no anchor, 0 = anchor-local floor.
    private final AtomicBoolean lockRequested=new AtomicBoolean(), resetRequested=new AtomicBoolean();
    private final StableHit stableHit=new StableHit();
    private volatile boolean trackingHealthy=false, targetPresent=false;
    private volatile String trackingStatus="Подожди: поиск поверхности…";
    private long trackingSince=-1, previousFrame=-1, previousArFrame=-1;
    private volatile double roomHeight=2.7;
    private volatile Point latest;
    private volatile long hitTime;
    private volatile int hitStage=-1;
    private volatile Point[] contour = new Point[0];
    private volatile Point openingStart;
    private volatile Opening[] savedOpenings=new Opening[0];
    private MeasureOverlay measurementOverlay;
    private final SameFrameOverlay compositor=new SameFrameOverlay();
    private final ArDiagnostics diagnostics=new ArDiagnostics();
    private static final int EXPORT_DIAGNOSTICS=104;
    private String pendingDiagnostics;
    private double lastFitError=Double.NaN,renderMs=0;
    private TextView metrics;
    private final ArrayList<Point> corners=new ArrayList<>();
    private final ArrayList<Opening> openings=new ArrayList<>();
    private Point first=null;
    private TextView title,hint,aim;
    private Button mark,next,undo,scanFloor,manualHeight,rebindButton,exportCloud;
    private volatile int rebindPhase=0,returnStage=0,rebindFirstIndex=0,rebindSecondIndex=1,lastVerifiedCount=-1;
    private volatile int rebindLocalWall=-1,localWall=-1;
    // Local wall correction is optional and fixed relative to the same floor root.
    private volatile boolean rebindPending=false;
    private volatile String rebindStatus="";
    private final AtomicReference<Point> rebindRequest=new AtomicReference<>();
    private Anchor controlAnchor;
    private volatile boolean depthSupported=false,depthPaused=false;
    private boolean floorOnly=false;
    private final AtomicBoolean clearDepth=new AtomicBoolean();
    private RawFloorScan floorDepth;
    private volatile String depthData="[]",depthStatus="";
    private volatile int depthCount=0;
    private Spinner kind;
    private int program,texture,position,uv,sampler;
    private FloatBuffer vertices,texCoords;
    private long lastUI=0;
    private static final int PERMISSION=100;
    private static final class Point {
        final float x,y,z;final int wall;
        Point(Pose pose){this(pose.tx(),pose.ty(),pose.tz());}
        Point(float x,float y,float z){this(x,y,z,-1);}
        Point(float x,float y,float z,int wall){this.x=x;this.y=y;this.z=z;this.wall=wall;}
        JSONObject json() throws JSONException{return new JSONObject().put("x",x).put("y",y).put("z",z);}
    }
    private static final class Opening {
        final String type;final Point first,second;
        Opening(String t,Point a,Point b){type=t;first=a;second=b;}
        JSONObject json() throws JSONException{return new JSONObject().put("type",type).put("wall",first.wall).put("first",first.json()).put("second",second.json());}
    }
    private int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
    private Button button(String text,Runnable action){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->action.run());return b;}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        roomHeight=getIntent().getDoubleExtra("height",2.7);floorOnly=getIntent().getBooleanExtra("floorOnly",false);
        FrameLayout root=new FrameLayout(this);
        measurementOverlay=new MeasureOverlay();view=new GLSurfaceView(this);view.setEGLContextClientVersion(2);view.setPreserveEGLContextOnPause(true);view.setRenderer(this);
        root.addView(view,new FrameLayout.LayoutParams(-1,-1));
        
        LinearLayout top=new LinearLayout(this);top.setOrientation(1);top.setPadding(dp(16),dp(12),dp(16),dp(12));top.setBackgroundColor(0xe6222825);
        title=new TextView(this);title.setTextColor(Color.WHITE);title.setTextSize(20);title.setTypeface(null,Typeface.BOLD);
        LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button logButton=button("Лог",()->exportDiagnostics());logButton.setContentDescription("Сохранить диагностику AR");head.addView(logButton);top.addView(head);
        hint=new TextView(this);hint.setTextColor(Color.WHITE);hint.setTextSize(15);top.addView(hint);
        metrics=new TextView(this);metrics.setTextColor(0xffe6c690);metrics.setTextSize(17);top.addView(metrics);
        FrameLayout.LayoutParams tp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);root.addView(top,tp);
        aim=new TextView(this);aim.setText("⊕");aim.setTextSize(44);aim.setGravity(Gravity.CENTER);aim.setTextColor(Color.WHITE);
        root.addView(aim,new FrameLayout.LayoutParams(dp(64),dp(64),Gravity.CENTER));
        aim.setContentDescription("Прицел камеры");aim.setOnClickListener(v->capture());
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(10),dp(8),dp(10),dp(8));panel.setBackgroundColor(0xe6222825);
        kind=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Окно","Дверь","Открытый проём"});kind.setAdapter(adapter);kind.setBackgroundColor(Color.WHITE);panel.addView(kind);
        wallChoice=new Spinner(this);wallChoice.setBackgroundColor(Color.WHITE);panel.addView(wallChoice);
        wallChoice.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> a,View v,int i,long id){int newWall=i-1;if(chosenWall!=newWall){chosenWall=newWall;latest=null;localWall=-1;view.queueEvent(()->{clearWallAnchors();stableHit.reset();});}}
            public void onNothingSelected(android.widget.AdapterView<?> a){}
        });
        mark=button("Отметить угол",()->capture());panel.addView(mark);
        manualHeight=button("Ввести высоту, мм",()->manualHeight());panel.addView(manualHeight);
        LinearLayout row=new LinearLayout(this);undo=button("Отменить",()->undoPoint());next=button("Далее",()->advance());row.addView(undo,new LinearLayout.LayoutParams(0,-2,1));row.addView(next,new LinearLayout.LayoutParams(0,-2,1));panel.addView(row);
        scanFloor=button("Сканировать уровень пола",()->startFloorDepth());panel.addView(scanFloor);
        rebindButton=button("Перепривязать контур (2 угла)",()->beginRebind());panel.addView(rebindButton);
        exportCloud=button("Сохранить облако точек PLY",()->exportPreScan());panel.addView(exportCloud);
        panel.addView(button("Закрыть без сохранения",()->finish()));
        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);root.addView(panel,bp);
        setContentView(root);root.setOnApplyWindowInsetsListener((v,insets)->{if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars());top.setPadding(dp(16),dp(12)+bars.top,dp(16),dp(12));panel.setPadding(dp(10),dp(8),dp(10),dp(8)+bars.bottom);}return insets;});
        refresh(null);
    }
    @Override protected void onResume(){
        super.onResume();startSession();
    }
    private void startSession(){
        if(active)return;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CAMERA},PERMISSION);return;}
        try{
            if(session==null){
                if(ArCoreApk.getInstance().requestInstall(this,!installRequested)==ArCoreApk.InstallStatus.INSTALL_REQUESTED){installRequested=true;return;}
                Session s=new Session(this);Config c=new Config(s);c.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);
                depthSupported=s.isDepthModeSupported(Config.DepthMode.AUTOMATIC);if(depthSupported)c.setDepthMode(Config.DepthMode.AUTOMATIC);diagnostics.event(android.os.SystemClock.elapsedRealtime(),"depth_supported_"+depthSupported);
                s.configure(c);session=s;
            }
            if(floorOnly&&!depthSupported){fail("На телефоне ARCore Depth недоступен. Используй ручные замеры лазером.");return;}
            session.resume();active=true;running=true;view.onResume();
        }catch(Exception e){fail("Не удалось запустить ARCore. Проверь Google Play Services for AR и совместимость телефона. "+e.getClass().getSimpleName());}
    }
    @Override protected void onPause(){running=false;cornerRequest.set(null);cornerPending=false;rebindRequest.set(null);rebindPending=false;if(stage==3)depthPaused=true;if(stage==PRE_SCAN){preReady=false;prePaused=true;}diagnostics.event(android.os.SystemClock.elapsedRealtime(),"activity_pause");invalidateTracking();lockRequested.set(false);if(measurementOverlay!=null)measurementOverlay.clear();if(active){view.onPause();if(session!=null)session.pause();active=false;}super.onPause();}
    @Override protected void onDestroy(){if(session!=null){if(preScanAnchor!=null){preScanAnchor.detach();preScanAnchor=null;}clearWallAnchors();if(controlAnchor!=null){controlAnchor.detach();controlAnchor=null;}if(floorAnchor!=null){floorAnchor.detach();floorAnchor=null;}session.close();session=null;}compositor.releaseBitmap();super.onDestroy();}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] result){super.onRequestPermissionsResult(code,p,result);if(code==PERMISSION){if(result.length==0||result[0]!=PackageManager.PERMISSION_GRANTED)fail("Для обмера нужно разрешение камеры.");else startSession();}}
    private void exportDiagnostics(){
        pendingDiagnostics=diagnostics.export();
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_TITLE,"RU_REMONT_AR_v0.19_diagnostics.json");
        try{startActivityForResult(i,EXPORT_DIAGNOSTICS);}catch(Exception e){pendingDiagnostics=null;Toast.makeText(this,"Не удалось открыть сохранение",Toast.LENGTH_LONG).show();}
    }
    private void exportPreScan(){
        PreScanMap.Snapshot shot=preSnapshot;
        if(shot.count()==0)return;
        prePaused=true;preReady=false;refresh(null);
        pendingCloud=shot.ply();
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/octet-stream");i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_TITLE,"RU_REMONT_AR_v0.19_cloud.ply");
        try{startActivityForResult(i,EXPORT_CLOUD);}catch(Exception e){pendingCloud=null;Toast.makeText(this,"Не удалось открыть сохранение",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==EXPORT_CLOUD){
            String cloud=pendingCloud;pendingCloud=null;
            if(result!=RESULT_OK||data==null||data.getData()==null||cloud==null)return;
            try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){
                if(out==null)throw new IllegalStateException();out.write(cloud.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                Toast.makeText(this,"Облако точек сохранено",Toast.LENGTH_LONG).show();
            }catch(Exception e){Toast.makeText(this,"Не удалось сохранить облако",Toast.LENGTH_LONG).show();}
            return;
        }
        if(request!=EXPORT_DIAGNOSTICS)return;
        String log=pendingDiagnostics;pendingDiagnostics=null;
        if(result!=RESULT_OK||data==null||data.getData()==null||log==null)return;
        try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){
            if(out==null)throw new IllegalStateException();out.write(log.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Toast.makeText(this,"Диагностика сохранена",Toast.LENGTH_LONG).show();
        }catch(Exception e){Toast.makeText(this,"Не удалось сохранить диагностику",Toast.LENGTH_LONG).show();}
    }
    private void fail(String msg){running=false;new AlertDialog.Builder(this).setTitle("Обмер недоступен").setMessage(msg).setPositiveButton("Вернуться",(d,w)->finish()).setOnCancelListener(d->finish()).show();}
    private void refresh(String message){
        contour=corners.toArray(new Point[0]);openingStart=first;savedOpenings=openings.toArray(new Opening[0]);
        manualHeight.setVisibility(stage==1?View.VISIBLE:View.GONE);wallChoice.setVisibility(stage==2?View.VISIBLE:View.GONE);wallChoice.setEnabled(first==null);
        rebindButton.setVisibility(stage<3&&corners.size()>=2&&first==null?View.VISIBLE:View.GONE);
        rebindButton.setEnabled(!cornerPending);
        rebindButton.setText(stage==2&&chosenWall>=0?"Привязать выбранную стену":"Перепривязать контур (2 угла)");
        exportCloud.setVisibility(stage==PRE_SCAN?View.VISIBLE:View.GONE);
        aim.setVisibility(stage==PRE_SCAN?View.GONE:View.VISIBLE);
        if(stage==PRE_SCAN){
            PreScanMap.Snapshot shot=preSnapshot;
            title.setText("1 · 3D-сканирование");
            String sectors="";for(int i=0;i<8;i++)sectors+=(shot.sectors&(1<<i))!=0?"● ":"○ ";
            hint.setText(prePaused?"Сканирование на паузе.":preStatus+(preReady?" Можно переходить к углам.":""));
            metrics.setText("Направления: "+sectors+" "+shot.directions()+"/8\n"+
                "Точки: "+shot.count()+" · стены: "+shot.walls+" · "+(shot.depthFrames>0?"Depth":"AR-точки")+"\n"+
                "Низ: "+(shot.down?"✓":"—")+" · верх: "+(shot.up?"✓":"—")+" · опора пола: "+(shot.lowerPlane?"найдена":"поиск"));
            mark.setText(prePaused?"Продолжить сканирование":"Пауза");mark.setEnabled(true);
            undo.setText("Очистить");undo.setEnabled(!preReset.get());
            next.setText(preReady?"К углам":"К обмеру");next.setEnabled(true);
            exportCloud.setEnabled(shot.count()>0);
            kind.setVisibility(View.GONE);scanFloor.setVisibility(View.GONE);
            return;
        }
        if(stage==4){
            title.setText((rebindLocalWall>=0?"Стена № "+(rebindLocalWall+1):"Повторная привязка")+" · "+(rebindPhase+1)+"/2");
            hint.setText(recoveringFloor?"Наведи на видимый участок пола. Затем повторно отметь два угла.":rebindStatus.isEmpty()?"Наведи на прежний физический угол № "+(rebindPhase==0?rebindFirstIndex+1:rebindSecondIndex+1)+". Удерживай прицел.":rebindStatus);
            boolean ready=trackingHealthy&&latest!=null&&hitStage==4&&android.os.SystemClock.elapsedRealtime()-hitTime<350&&!rebindPending;
            mark.setText(recoveringFloor?"Восстановить пол":"Зафиксировать угол № "+(rebindPhase==0?rebindFirstIndex+1:rebindSecondIndex+1));mark.setEnabled(ready);
            aim.setTextColor(ready?0xffe6c690:Color.WHITE);
            undo.setText("Начать заново");undo.setEnabled(!rebindPending);
            next.setText("Отмена");next.setEnabled(!rebindPending);
            kind.setVisibility(View.GONE);scanFloor.setVisibility(View.GONE);
            metrics.setText(ready?"Прицел готов · стабильно":trackingStatus);
            return;
        }
        boolean locked=!Float.isNaN(floorY);
        scanFloor.setVisibility(stage==2&&depthSupported&&first==null?View.VISIBLE:View.GONE);
        if(stage==3){
            title.setText("Сканирование пола · AR");
            kind.setVisibility(View.GONE);
            mark.setText(depthPaused?"Продолжить сканирование":"Пауза");
            mark.setEnabled(true);undo.setText("Очистить карту");undo.setEnabled(depthCount>0);
            next.setText("Сохранить карту");next.setEnabled(depthCount>0);
            aim.setTextColor(Color.WHITE);
            metrics.setText("Ячеек: "+depthCount+" · 50 × 50 см");
            hint.setText(depthPaused?"Пауза. Можно продолжить или сохранить.":!trackingHealthy?trackingStatus:depthStatus);
            return;
        }
        if(stage==0){title.setText(locked?"Контур пола · "+corners.size()+" углов":"Опорная плоскость пола");mark.setText(locked?"Отметить угол":"Зафиксировать пол");next.setText("Замкнуть контур");next.setEnabled(corners.size()>=3&&!cornerPending&&(!anchorConflict||!floorOnly));undo.setText(locked&&corners.isEmpty()?"Сбросить пол":"Отменить");undo.setEnabled(locked&&!cornerPending);kind.setVisibility(View.GONE);}
        else if(stage==1){title.setText("Высота потолка");mark.setText("Запомнить высоту");next.setText("Оставить "+mm(roomHeight));undo.setEnabled(true);kind.setVisibility(View.GONE);}
        else{title.setText("Проёмы · "+openings.size());mark.setText(first==null?"Отметить нижний угол":"Отметить верхний угол");next.setText("Сохранить");next.setEnabled(first==null);undo.setEnabled(true);kind.setVisibility(View.VISIBLE);kind.setEnabled(first==null);}
        if(stage!=0)undo.setText(stage==1||(stage==2&&first==null&&openings.isEmpty())?"Назад":"Отменить");
        if(stage==1)next.setEnabled(true);if(message!=null)hint.setText(message);
        Point hit=latest;
        boolean fresh=trackingHealthy&&hit!=null&&hitStage==stage&&android.os.SystemClock.elapsedRealtime()-hitTime<350&&!lockRequested.get()&&!cornerPending&&!anchorConflict;
        mark.setEnabled(fresh);aim.setTextColor(fresh?0xffe6c690:Color.WHITE);
        if(stage==0&&locked&&!corners.isEmpty()&&fresh){
            Point last=corners.get(corners.size()-1);
            metrics.setText("Стена: ≈ "+mm(distance(last,hit))+" · углов "+corners.size()+"\n"+visualStatus+" · общая опора");
        }else if(stage==1&&fresh){metrics.setText("Высота: ≈ "+mm(hit.y-floorY));}
        else if(stage==2&&first!=null&&fresh){metrics.setText("Проём: ≈ "+mm(distance(first,hit))+" × "+mm(Math.abs(hit.y-first.y)));}
        else if(stage==2)metrics.setText(fresh?"Стена № "+(latestWall+1)+(localWall==latestWall?" · локальная привязка":" · прицел готов"):trackingStatus);
        else metrics.setText((fresh?"Прицел готов · стабильно":trackingStatus)+"\n"+visualStatus);
    }
    private void capture(){
        if(stage==PRE_SCAN){prePaused=!prePaused;preReady=false;refresh(null);return;}
        if(stage==4){
            Point p=latest;
            if(!rebindPending&&trackingHealthy&&p!=null&&hitStage==4&&android.os.SystemClock.elapsedRealtime()-hitTime<350){
                rebindPending=true;rebindRequest.set(p);latest=null;rebindStatus="Фиксирую контрольную точку…";refresh(null);
            }return;
        }
        if(cornerPending||anchorConflict&&stage!=3)return;
        if(stage==3){depthPaused=!depthPaused;refresh(null);return;}
        Point p=latest;if(!trackingHealthy||p==null||hitStage!=stage||android.os.SystemClock.elapsedRealtime()-hitTime>=350)return;
        if(stage==0){
            if(Float.isNaN(floorY)){
                // Anchor must be created from a fresh hit in the next AR frame.
                if(lockRequested.compareAndSet(false,true)){latest=null;refresh("Фиксирую пространственный якорь пола…");}
                return;
            }
            p=new Point(p.x,floorY,p.z);
            for(Point a:corners)if(Math.hypot(a.x-p.x,a.z-p.z)<.10){refresh("Этот угол уже отмечен. Перейди к следующему.");return;}
            if(corners.size()>=200){refresh("Максимум 200 углов.");return;}
            cornerPending=true;cornerRequest.set(p);latest=null;
            refresh("Закрепляю отдельный якорь угла…");
        }else if(stage==1){double h=p.y-floorY;if(h<1||h>12){refresh("Наведи на верхний угол или потолок.");return;}roomHeight=Math.round(h*1000.0)/1000.0;openStage();}
        else if(first==null){if(p.wall<0)return;if(openings.size()>=300){refresh("Максимум 300 проёмов.");return;}first=p;openingWall=p.wall;diagnostics.event(android.os.SystemClock.elapsedRealtime(),"opening_first_wall_"+(openingWall+1));latest=null;refresh("Стена № "+(openingWall+1)+" закреплена. Наведи на противоположный верхний угол проёма.");}
        else {if(p.wall!=openingWall)return;if(Math.hypot(p.x-first.x,p.z-first.z)<.15||Math.abs(p.y-first.y)<.15){refresh("Проём слишком маленький. Попробуй другую точку.");return;}
            if(openingRect(corners.toArray(new Point[0]),first,p,roomHeight)==null){refresh("Обе точки должны быть на одной стене. Отметь противоположный угол повторно.");return;}
            openings.add(new Opening(new String[]{"window","door","opening"}[kind.getSelectedItemPosition()],first,p));first=null;openingWall=-1;diagnostics.event(android.os.SystemClock.elapsedRealtime(),"opening_saved");latest=null;refresh("Проём записан. Можно добавить следующий.");
        }
    }
    private float averageFloor(){if(corners.isEmpty())return Float.NaN;float sum=0;for(Point a:corners)sum+=a.y;return sum/corners.size();}
    private void openStage(){
        stage=2;latest=null;openingWall=-1;chosenWall=-1;localWall=-1;view.queueEvent(()->clearWallAnchors());
        ArrayList<String> items=new ArrayList<>();items.add("Стена: автоматически");
        for(int i=0;i<corners.size();i++)items.add("Стена № "+(i+1)+" · "+mm(distance(corners.get(i),corners.get((i+1)%corners.size()))));
        wallChoice.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,items));wallChoice.setSelection(0);
        refresh("Выбери стену и при необходимости нажми «Привязать выбранную стену». Затем отметь углы проёма.");
    }
    private void undoPoint(){
        if(stage==PRE_SCAN){
            new AlertDialog.Builder(this).setTitle("Очистить облако точек?").setMessage("Начать предварительный сбор заново, сохранив текущую AR-сессию.")
                .setPositiveButton("Очистить",(d,w)->{preReset.set(true);preReady=false;preSnapshot=new PreScanMap().snapshot(0,false,false);refresh(null);})
                .setNegativeButton("Отмена",null).show();return;
        }
        if(stage==4){resetRebind();refresh(null);return;}
        if(stage==3){new AlertDialog.Builder(this).setTitle("Очистить карту?").setPositiveButton("Очистить",(d,w)->{depthPaused=true;clearDepth.set(true);depthData="[]";depthCount=0;refresh(null);}).setNegativeButton("Отмена",null).show();return;}
        if(stage==0){if(cornerPending)return;
            if(!corners.isEmpty()){Point removed=corners.remove(corners.size()-1);lastVerifiedCount=-1;view.queueEvent(()->{photoCorners.remove(removed);visualStatus="Фотоориентиры: "+photoCorners.size();diagnostics.event(android.os.SystemClock.elapsedRealtime(),"corner_undo");});refresh("Последний угол удалён.");}else{floorY=Float.NaN;latest=null;trackingHealthy=false;lockRequested.set(false);resetRequested.set(true);refresh("Наведи на пол и зафиксируй плоскость снова.");}}
        else if(stage==1){stage=0;latest=null;refresh("Исправление контура.");}
        else if(first!=null){first=null;openingWall=-1;latest=null;refresh("Точка отменена.");}else if(!openings.isEmpty()){openings.remove(openings.size()-1);refresh("Последний проём удалён.");}else{stage=1;latest=null;refresh("Уточни высоту комнаты.");}
    }
    private void beginCornerStage(boolean verified){
        if(stage!=PRE_SCAN)return;
        preReset.set(false);preReady=false;latest=null;trackingHealthy=false;stage=0;
        view.queueEvent(()->{if(preScanAnchor!=null){preScanAnchor.detach();preScanAnchor=null;}stableHit.reset();trackingSince=-1;previousArFrame=-1;previousFrame=-1;measurementOverlay.clear();});
        diagnostics.event(android.os.SystemClock.elapsedRealtime(),verified?"prescan_complete":"prescan_skipped_or_partial");
        refresh("Карта комнаты остаётся в AR-сессии. Наведи прицел на свободный участок пола и зафиксируй его.");
    }
    private void advance(){
        if(stage==PRE_SCAN){
            if(preReady&&!prePaused){beginCornerStage(true);return;}
            new AlertDialog.Builder(this).setTitle("Предварительный скан не завершён")
                .setMessage("Можно продолжить обычный обмер, но карта пока недостаточна или отслеживание нестабильно. Сканирование не гарантирует точность.")
                .setPositiveButton("К обмеру",(d,w)->beginCornerStage(false)).setNegativeButton("Продолжить скан",null).show();return;
        }
        if(stage==4){cancelRebind();return;}
        if(stage==0&&anchorConflict&&!floorOnly&&corners.size()>=3&&!cornerPending&&validContour()){
            new AlertDialog.Builder(this).setTitle("Общая привязка потеряна")
                .setMessage("Сохранённые углы образуют контур, но его положение и размеры требуют проверки. Можно перепривязать контур или перейти к высоте и измерять проёмы с отдельной привязкой стен.")
                .setPositiveButton("Перепривязать",(d,w)->beginRebind())
                .setNegativeButton("К высоте",(d,w)->{stage=1;latest=null;diagnostics.event(android.os.SystemClock.elapsedRealtime(),"contour_unverified");refresh("Контур не проверен. Введи высоту вручную, затем привязывай каждую стену отдельно.");})
                .setNeutralButton("Назад",null).show();return;
        }
        if(stage==0&&corners.size()>=3&&!cornerPending&&!anchorConflict&&validContour()&&lastVerifiedCount!=corners.size()){
            new AlertDialog.Builder(this).setTitle("Проверить замыкание контура?")
                .setMessage("Вернись к двум отмеченным углам. Это позволит исправить общий сдвиг контура, не меняя размеры.")
                .setPositiveButton("Проверить",(d,w)->beginRebind())
                .setNegativeButton("Пропустить",(d,w)->{lastVerifiedCount=corners.size();advance();})
                .setNeutralButton("Назад",null).show();return;
        }
        if(stage==0){if(corners.size()<3||cornerPending||anchorConflict)return;if(!validContour()){refresh("Контур пересекается или слишком мал. Исправь углы.");return;}if(floorOnly){startFloorDepth();return;}stage=1;latest=null;refresh("Наведи прицел на верх стены либо введи высоту с дальномера.");}
        else if(stage==1){openStage();}
        else if(stage==3&&depthCount==0){return;}
        else if(first==null){
            try{
                JSONArray pts=new JSONArray(),ops=new JSONArray();for(Point p:corners)pts.put(p.json());for(Opening o:openings)ops.put(o.json());
                JSONObject data=new JSONObject().put("points",pts).put("height",roomHeight).put("openings",ops);
                if(stage==3){JSONArray cells=new JSONArray(depthData);if(cells.length()==0)return;data.put("floorDepth",cells);}
                setResult(RESULT_OK,new Intent().putExtra("scan",data.toString()));finish();
            }catch(JSONException e){fail("Не удалось сохранить обмер.");}
        }
    }
    private void beginRebind(){
        if(corners.size()<2||cornerPending||stage>=3)return;
        rebindLocalWall=-1;rebindFirstIndex=0;
        if(stage==2&&chosenWall>=0){
            rebindLocalWall=chosenWall;rebindFirstIndex=chosenWall;rebindSecondIndex=(chosenWall+1)%corners.size();
        }else{
            int best=1;for(int i=2;i<corners.size();i++)if(distance(corners.get(0),corners.get(i))>distance(corners.get(0),corners.get(best)))best=i;
            rebindSecondIndex=best;
        }
        returnStage=stage;stage=4;recoveringFloor=false;resetRebind();refresh(null);
    }
    private void resetRebind(){
        if(rebindPending)return;
        rebindPhase=0;rebindRequest.set(null);latest=null;rebindStatus="";
        view.queueEvent(()->{if(controlAnchor!=null){controlAnchor.detach();controlAnchor=null;}stableHit.reset();});
    }
    private void cancelRebind(){
        if(rebindPending)return;resetRebind();recoveringFloor=false;stage=returnStage;rebindLocalWall=-1;latest=null;refresh("Повторная привязка отменена.");
    }
    private void rebindResult(String message,boolean success){
        runOnUiThread(()->{
            rebindPending=false;latest=null;
            if(stage!=4)return;
            if(success){if(rebindLocalWall<0)lastVerifiedCount=corners.size();stage=returnStage;rebindLocalWall=-1;refresh(message);}
            else{rebindStatus=message;refresh(null);}
        });
    }
    private void commitRebind(Session s,Point requested,Point found,boolean ready,Pose base){
        if(requested==null)return;
        if(stage!=4||!running||!ready||found==null||base==null||distance(requested,found)>.055){rebindResult("Прицел сместился. Наведи на тот же угол повторно.",false);return;}
        Anchor fresh=null;
        try{
            float[] w=base.transformPoint(new float[]{requested.x,0,requested.z});
            if(rebindPhase==0){
                fresh=s.createAnchor(Pose.makeTranslation(w[0],w[1],w[2]));
                if(controlAnchor!=null)controlAnchor.detach();controlAnchor=fresh;fresh=null;
                rebindPhase=1;
                rebindResult("Первый угол закреплён. Теперь наведи на прежний угол № "+(rebindSecondIndex+1)+".",false);
                stableHit.reset();return;
            }
            if(controlAnchor==null||controlAnchor.getTrackingState()!=TrackingState.TRACKING){
                if(controlAnchor!=null){controlAnchor.detach();controlAnchor=null;}
                rebindPhase=0;rebindResult("Первый контрольный якорь потерян. Повтори первый угол.",false);return;
            }
            Point[] model=contour;Point a=model[rebindFirstIndex],b=model[rebindSecondIndex];
            Pose inv=base.inverse();float[] q1=inv.transformPoint(controlAnchor.getPose().getTranslation());
            // Use this frame's actual capture; the freshly created anchor may still be PAUSED.
            double[][] m={{a.x,0,a.z},{b.x,0,b.z}},q={{q1[0],q1[1],q1[2]},{requested.x,0,requested.z}};
            double delta=CornerFit.baselineError(m,q);
            CornerFit.Result fit=CornerFit.fit(m,q,fitAngle);
            if(!CornerFit.validBaseline(m,q,fit)){
                lastFitError=fit.error*1000;diagnostics.event(android.os.SystemClock.elapsedRealtime(),"control_baseline_rejected_"+Math.round(delta*1000)+"mm");
                rebindResult("Расстояние между контрольными углами отличается на "+mm(delta)+". Проверь, что выбраны правильные углы, или измерь стены дальномером.",false);return;
            }
            lastFitError=fit.error*1000;
            RoomBinding target=rebindLocalWall>=0?wallBinding:roomBinding;
            if(!target.bind(m,q)){rebindResult("Контрольная база не подтверждена. Повтори углы.",false);return;}
            controlAnchor.detach();controlAnchor=null;
            if(rebindLocalWall>=0){
                localWall=rebindLocalWall;anchorConflict=false;stableHit.reset();trackingSince=-1;
                diagnostics.event(android.os.SystemClock.elapsedRealtime(),"local_wall_rebind_"+(localWall+1));
                rebindResult("Стена закреплена относительно общей опоры. Измеряй проём.",true);return;
            }
            fitAngle=fit.angle;recovery.reset();anchorConflict=false;stableHit.reset();trackingSince=-1;
            diagnostics.event(android.os.SystemClock.elapsedRealtime(),"rigid_root_rebind");rebindResult("Весь контур перепривязан. Размеры сохранены. Проверь остальные углы.",true);
        }catch(Exception e){rebindResult("Не удалось закрепить контрольный угол. Повтори.",false);}
        finally{if(fresh!=null)fresh.detach();}
    }
    private void startFloorDepth(){
        if(!depthSupported){refresh("ARCore Depth не поддерживается.");return;}
        if(!validContour())return;
        depthData="[]";depthCount=0;depthPaused=false;clearDepth.set(true);
        depthStatus="Наведи камеру вниз, медленно обойди пустой пол. Не снимай мебель. Отметки приблизительные.";
        stage=3;latest=null;refresh(null);
    }
    private void updateFloorDepth(Frame frame,Pose inverse,long now) throws JSONException{
        if(clearDepth.getAndSet(false)||floorDepth==null){
            Point[] c=contour;double[][] points=new double[c.length][2];
            for(int i=0;i<c.length;i++){points[i][0]=c[i].x;points[i][1]=c[i].z;}
            floorDepth=new RawFloorScan(points);depthCount=0;depthData="[]";
        }
        if(!depthPaused&&trackingHealthy){
            if(floorDepth.collect(frame,inverse,now,diagnostics)){
                JSONArray a=floorDepth.json();depthData=a.toString();depthCount=a.length();
            }
            depthStatus="Медленно веди камеру вниз на расстоянии 0,3–3 м. Ячейки появятся после нескольких устойчивых кадров.";
        }
        measurementOverlay.projectFrame(frame.getCamera(),contour,null,null,3,inverse.inverse(),null);
        updateTrackingUi(now,null);
    }
    private static double distance(Point a,Point b){return Math.hypot(a.x-b.x,a.z-b.z);}
    private static String mm(double v){return Math.round(v*1000)+" мм";}
    private String summary(){
        double a=0,per=0;for(int i=0;i<corners.size();i++){Point p=corners.get(i),q=corners.get((i+1)%corners.size());a+=p.x*q.z-q.x*p.z;per+=distance(p,q);}
        return String.format(Locale.forLanguageTag("ru-RU"),"Пол ≈ %.2f м² · стены без вычета ≈ %.2f м²",Math.abs(a)/2,per*roomHeight);
    }
    private void manualHeight(){
        if(stage!=1)return;
        EditText input=new EditText(this);input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);input.setText(String.valueOf(Math.round(roomHeight*1000)));input.setSelectAllOnFocus(true);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Высота по дальномеру, мм").setMessage("От 1000 до 12000 мм").setView(input).setNegativeButton("Отмена",null).setPositiveButton("Применить",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            try{int h=Integer.parseInt(input.getText().toString().trim());if(h<1000||h>12000)throw new NumberFormatException();roomHeight=h/1000.0;dialog.dismiss();openStage();}
            catch(NumberFormatException e){input.setError("Введите целое число от 1000 до 12000");}
        }));dialog.show();
    }
    /** Snap a two-point opening to the nearest single measured wall. */
    private static Point[] openingRect(Point[] poly,Point first,Point second,double height){
        if(first==null||second==null||first.wall>=0&&second.wall>=0&&first.wall!=second.wall)return null;
        double low=Math.max(0,Math.min(first.y,second.y)),high=Math.min(height,Math.max(first.y,second.y));
        if(high-low<.15)return null;
        double best=Double.POSITIVE_INFINITY;Point[] result=null;
        for(int i=0;i<poly.length;i++){
            if(first.wall>=0&&i!=first.wall)continue;
            Point a=poly[i],b=poly[(i+1)%poly.length];double l=distance(a,b);if(l<.1)continue;
            double ux=(b.x-a.x)/l,uz=(b.z-a.z)/l;
            double t1=(first.x-a.x)*ux+(first.z-a.z)*uz,t2=(second.x-a.x)*ux+(second.z-a.z)*uz;
            double d1=Math.abs((first.x-a.x)*uz-(first.z-a.z)*ux),d2=Math.abs((second.x-a.x)*uz-(second.z-a.z)*ux);
            if(Math.max(d1,d2)>.30||Math.min(t1,t2)<-.15||Math.max(t1,t2)>l+.15)continue;
            double lo=Math.max(0,Math.min(t1,t2)),hi=Math.min(l,Math.max(t1,t2));if(hi-lo<.15||d1+d2>=best)continue;
            best=d1+d2;
            result=new Point[]{new Point((float)(a.x+lo*ux),(float)low,(float)(a.z+lo*uz)),new Point((float)(a.x+hi*ux),(float)low,(float)(a.z+hi*uz)),new Point((float)(a.x+hi*ux),(float)high,(float)(a.z+hi*uz)),new Point((float)(a.x+lo*ux),(float)high,(float)(a.z+lo*uz))};
        }return result;
    }
    private static double cross(Point a,Point b,Point c){return (b.x-a.x)*(c.z-a.z)-(b.z-a.z)*(c.x-a.x);}
    private boolean validContour(){
        int n=corners.size();double area=0;
        for(int i=0;i<n;i++){
            Point a=corners.get(i),b=corners.get((i+1)%n);area+=a.x*b.z-b.x*a.z;
            if(distance(a,b)<.10)return false;
            for(int j=i+2;j<n;j++){
                if(i==0&&j==n-1)continue;
                Point c=corners.get(j),d=corners.get((j+1)%n);
                if(Math.max(Math.min(a.x,b.x),Math.min(c.x,d.x))<=Math.min(Math.max(a.x,b.x),Math.max(c.x,d.x))+1e-6&&
                   Math.max(Math.min(a.z,b.z),Math.min(c.z,d.z))<=Math.min(Math.max(a.z,b.z),Math.max(c.z,d.z))+1e-6&&
                   cross(a,b,c)*cross(a,b,d)<=0&&cross(c,d,a)*cross(c,d,b)<=0)return false;
            }
        }return Math.abs(area)>.04;
    }
    private final class MeasureOverlay {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] projection=new float[16],cameraView=new float[16],vp=new float[16],modelMatrix=new float[16],mvp=new float[16];
        private volatile int drawnStage=-1;
        private final class Segment {
            final PointF a,b;final String label;final boolean preview;
            Segment(PointF a,PointF b,String label,boolean preview){this.a=a;this.b=b;this.label=label;this.preview=preview;}
        }
        private final class Surface {
            final PointF[] points;final int fill,stroke;
            Surface(PointF[] points,int fill,int stroke){this.points=points;this.fill=fill;this.stroke=stroke;}
        }
        private final class Projection {
            final ArrayList<Surface> surfaces=new ArrayList<>();final ArrayList<Segment> lines=new ArrayList<>();final ArrayList<PointF> corners=new ArrayList<>();final ArrayList<Integer> cornerNumbers=new ArrayList<>();
        }
        
        private float[] clipPoint(Point p){
            float[] r=new float[4];Matrix.multiplyMV(r,0,mvp,0,new float[]{p.x,p.y,p.z,1},0);return r;
        }
        private PointF screen(float[] r){return new PointF((r[0]/r[3]+1)*width/2f,(1-r[1]/r[3])*height/2f);}
        private void addLine(Projection d,Point a,Point b,String label,boolean preview){
            float[][] clipped=ArClip.segment(clipPoint(a),clipPoint(b));
            if(clipped!=null)d.lines.add(new Segment(screen(clipped[0]),screen(clipped[1]),label,preview));
        }
        private void addSurface(Projection d,Point[] points,int fill,int stroke){
            ArrayList<float[]> clip=new ArrayList<>();for(Point p:points)clip.add(clipPoint(p));
            List<float[]> visible=ArClip.polygon(clip);if(visible.size()<3)return;
            PointF[] projected=new PointF[visible.size()];for(int i=0;i<projected.length;i++)projected[i]=screen(visible.get(i));
            d.surfaces.add(new Surface(projected,fill,stroke));
        }
        void projectFrame(com.google.ar.core.Camera camera,Point[] model,Point hit,Point opening,int st,Pose anchorPose,Point[] candidate){
            if(camera.getTrackingState()!=TrackingState.TRACKING){clear();return;}
            camera.getProjectionMatrix(projection,0,.05f,50f);camera.getViewMatrix(cameraView,0);
            Matrix.multiplyMM(vp,0,projection,0,cameraView,0);
            if(anchorPose!=null){anchorPose.toMatrix(modelMatrix,0);Matrix.multiplyMM(mvp,0,vp,0,modelMatrix,0);}else System.arraycopy(vp,0,mvp,0,16);
            Projection d=new Projection();
            if(candidate!=null&&candidate.length>=3)addSurface(d,candidate,0x457ec5a1,0xff85cbaa);
            int visibleWall=st==2&&localWall==chosenWall?localWall:-1;
            if(st>0&&model.length>=3){
                if(visibleWall<0)addSurface(d,model,0x446bbf9d,0xffa4dcc3);
                if(st!=3){
                    double h=st==1&&hit!=null&&hit.y>=1&&hit.y<=12?hit.y:roomHeight;
                    for(int i=0;i<model.length;i++){
                        if(visibleWall>=0&&i!=visibleWall)continue;
                        Point a=model[i],b=model[(i+1)%model.length],at=new Point(a.x,(float)h,a.z),bt=new Point(b.x,(float)h,b.z);
                        addSurface(d,new Point[]{a,b,bt,at},0x18e3c18d,0x99e3c18d);
                        addLine(d,at,bt,null,false);addLine(d,a,at,null,false);
                    }
                }
            }
            for(int i=0;i+1<model.length;i++)if(visibleWall<0||i==visibleWall)addLine(d,model[i],model[i+1],mm(distance(model[i],model[i+1])),false);
            if(st>0&&model.length>2&&(visibleWall<0||visibleWall==model.length-1)){int i=model.length-1;addLine(d,model[i],model[0],mm(distance(model[i],model[0])),false);}
            if(st==0&&anchorPose!=null&&hit!=null&&model.length>0){
                int i=model.length-1;addLine(d,model[i],hit,mm(distance(model[i],hit)),true);
            }
            if(st==2){
                for(Opening o:savedOpenings){if(visibleWall>=0&&o.first.wall!=visibleWall)continue;Point[] r=openingRect(model,o.first,o.second,roomHeight);if(r!=null)addSurface(d,r,0x5053a9d8,0xff9edbff);}
                if(hit!=null&&opening!=null){Point[] r=openingRect(model,opening,hit,roomHeight);if(r!=null)addSurface(d,r,0x5053a9d8,0xff9edbff);else addLine(d,opening,hit,null,true);}
            }
            for(int i=0;i<model.length;i++){if(visibleWall>=0&&i!=visibleWall&&i!=(visibleWall+1)%model.length)continue;float[] clip=clipPoint(model[i]);if(ArClip.inside(clip)){d.corners.add(screen(clip));d.cornerNumbers.add(i+1);}}
            Canvas canvas=compositor.begin(width,height);
            try{draw(canvas,d);}catch(RuntimeException e){compositor.abort();throw e;}
            compositor.finish();drawnStage=st;
        }
        void showCloud(com.google.ar.core.Camera camera,Pose base,PreScanMap.Snapshot cloud){
            if(cloud.count()==0||camera.getTrackingState()!=TrackingState.TRACKING){clear();return;}
            camera.getProjectionMatrix(projection,0,.05f,50f);camera.getViewMatrix(cameraView,0);
            Matrix.multiplyMM(vp,0,projection,0,cameraView,0);base.toMatrix(modelMatrix,0);Matrix.multiplyMM(mvp,0,vp,0,modelMatrix,0);
            Canvas canvas=compositor.begin(width,height);
            try{
                paint.setStyle(Paint.Style.FILL);paint.setColor(0xa880e8cf);
                float[] in={0,0,0,1},out=new float[4];
                int stride=Math.max(1,(cloud.count()+1199)/1200);
                for(int i=0;i<cloud.count();i+=stride){
                    int j=i*3;in[0]=cloud.xyz[j];in[1]=cloud.xyz[j+1];in[2]=cloud.xyz[j+2];
                    Matrix.multiplyMV(out,0,mvp,0,in,0);
                    if(ArClip.inside(out)){float x=(out[0]/out[3]+1)*width/2f,y=(1-out[1]/out[3])*height/2f;canvas.drawCircle(x,y,dp(2),paint);}
                }
            }catch(RuntimeException e){compositor.abort();throw e;}
            compositor.finish();drawnStage=PRE_SCAN;
        }
        void showSavedPlan(Point[] model){
            if(model.length==0){clear();return;}
            Canvas canvas=compositor.begin(width,height);
            try{
                float w=Math.min(width-dp(24),dp(250)),h=dp(142);
                float left=dp(12),top=Math.max(dp(80),height*.33f-h/2);
                paint.setStyle(Paint.Style.FILL);paint.setColor(0xe6222825);
                canvas.drawRoundRect(left,top,left+w,top+h,dp(9),dp(9),paint);
                paint.setColor(0xffefd7a7);paint.setTextSize(dp(12));paint.setTextAlign(Paint.Align.LEFT);
                canvas.drawText("Сохранённый контур · "+model.length+" угл.",left+dp(9),top+dp(18),paint);
                float minX=model[0].x,maxX=minX,minZ=model[0].z,maxZ=minZ;
                for(Point p:model){minX=Math.min(minX,p.x);maxX=Math.max(maxX,p.x);minZ=Math.min(minZ,p.z);maxZ=Math.max(maxZ,p.z);}
                float scale=Math.min((w-dp(40))/Math.max(.15f,maxX-minX),(h-dp(62))/Math.max(.15f,maxZ-minZ));
                float centerX=left+w/2,centerY=top+dp(65),mx=(minX+maxX)/2,mz=(minZ+maxZ)/2;
                float[] xs=new float[model.length],ys=new float[model.length];
                for(int i=0;i<model.length;i++){xs[i]=centerX+(model[i].x-mx)*scale;ys[i]=centerY+(model[i].z-mz)*scale;}
                paint.setStrokeWidth(dp(2));paint.setColor(0xffd5a65f);
                for(int i=1;i<model.length;i++)canvas.drawLine(xs[i-1],ys[i-1],xs[i],ys[i],paint);
                if(stage!=0&&model.length>=3)canvas.drawLine(xs[model.length-1],ys[model.length-1],xs[0],ys[0],paint);
                for(int i=0;i<model.length;i++){paint.setColor(0xffd5a65f);canvas.drawCircle(xs[i],ys[i],dp(7),paint);paint.setColor(0xff242823);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(9));canvas.drawText(""+(i+1),xs[i],ys[i]+dp(3),paint);}
                paint.setTextAlign(Paint.Align.LEFT);paint.setColor(Color.WHITE);paint.setTextSize(dp(11));
                canvas.drawText("Не AR · положение не подтверждено",left+dp(9),top+h-dp(10),paint);
            }catch(RuntimeException e){compositor.abort();throw e;}
            compositor.finish();drawnStage=stage;
        }
        void clear(){compositor.invalidate();drawnStage=-1;}
        void drawLast(){if(drawnStage==stage)compositor.draw();}
        private void line(Canvas canvas,Segment s){
            PointF a=s.a,b=s.b;
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(dp(5));paint.setColor(0xaa202320);canvas.drawLine(a.x,a.y,b.x,b.y,paint);
            paint.setStrokeWidth(dp(2.5f));paint.setColor(s.preview?0xfff0e2b2:0xffd5a65f);canvas.drawLine(a.x,a.y,b.x,b.y,paint);
            if(s.label!=null){float x=(a.x+b.x)/2,y=(a.y+b.y)/2-dp(8);if(x>dp(45)&&x<width-dp(45)&&y>dp(20)&&y<height-dp(20)){
                paint.setStyle(Paint.Style.FILL);paint.setTextSize(dp(14));paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextAlign(Paint.Align.CENTER);float w=paint.measureText(s.label)/2+dp(8);
                paint.setColor(0xe6222825);canvas.drawRoundRect(x-w,y-dp(19),x+w,y+dp(5),dp(6),dp(6),paint);paint.setColor(Color.WHITE);canvas.drawText(s.label,x,y,paint);
            }}
        }
        private void draw(Canvas canvas,Projection d){
            for(Surface s:d.surfaces){
                Path p=new Path();p.setFillType(Path.FillType.EVEN_ODD);
                p.moveTo(s.points[0].x,s.points[0].y);for(int i=1;i<s.points.length;i++)p.lineTo(s.points[i].x,s.points[i].y);p.close();
                paint.setStyle(Paint.Style.FILL);paint.setColor(s.fill);canvas.drawPath(p,paint);
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));paint.setColor(s.stroke);canvas.drawPath(p,paint);
            }
            for(Segment s:d.lines)line(canvas,s);
            for(int i=0;i<d.corners.size();i++){PointF point=d.corners.get(i);paint.setStyle(Paint.Style.FILL);paint.setColor(0xff242823);canvas.drawCircle(point.x,point.y,dp(10),paint);paint.setColor(0xffd5a65f);paint.setTextSize(dp(11));paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextAlign(Paint.Align.CENTER);canvas.drawText(String.valueOf(d.cornerNumbers.get(i)),point.x,point.y+dp(4),paint);}
        }
    }
    private static Point[] floorPreview(HitResult hit){
        if(hit==null)return null;Plane plane=(Plane)hit.getTrackable();FloatBuffer polygon=plane.getPolygon();
        polygon.rewind();Point[] points=new Point[polygon.remaining()/2];Pose pose=plane.getCenterPose();
        for(int i=0;i<points.length;i++){float[] p=pose.transformPoint(new float[]{polygon.get(),0,polygon.get()});points[i]=new Point(p[0],p[1],p[2]);}
        return points;
    }
    private void invalidateTracking(){
        Point check=rebindRequest.getAndSet(null);if(check!=null)rebindPending=false;
        Point rejected=cornerRequest.getAndSet(null);
        if(rejected!=null)cornerPending=false;
        trackingHealthy=false;targetPresent=false;latest=null;hitStage=-1;
        trackingStatus="Отслеживание прервано. Плавно наведи на знакомую стену.";
    }
    private void clearWallAnchors(){wallBinding.invalidate();}
    private Pose applyBinding(Pose base,CornerFit.Result fit){
        if(fit==null)return null;
        return base.compose(new Pose(new float[]{(float)fit.x,(float)fit.y,(float)fit.z},
            new float[]{0,(float)-Math.sin(fit.angle/2),0,(float)Math.cos(fit.angle/2)}));
    }
    private Pose correctedWallPose(Pose floorPose){
        Pose pose=applyBinding(floorPose,wallBinding.get());
        anchorConflict=pose==null;
        if(anchorConflict)trackingStatus="Локальная привязка стены не подтверждена. Повтори два угла.";
        return pose;
    }
    private Pose correctedPose(Pose floorPose){
        Pose pose=applyBinding(floorPose,roomBinding.get());
        anchorConflict=pose==null;
        if(anchorConflict)trackingStatus="Новая опора пола. Перепривяжи два сохранённых угла.";
        return pose;
    }
    private void commitCorner(Session session,Frame frame,Point requested,Point found,boolean ready,Pose modelPose,long now){
        if(requested==null)return;
        if(!ready||found==null||modelPose==null||stage!=0||distance(requested,found)>.055||!running){
            cornerPending=false;updateTrackingUi(now,"Прицел сместился. Наведи на угол повторно.");return;
        }
        try{
            Point point=new Point(requested.x,0,requested.z);
            float[] world=modelPose.transformPoint(new float[]{point.x,point.y,point.z});
            CameraLuma photo=CameraLuma.read(frame,diagnostics,now);
            if(photo!=null)capturePhoto(point,world,photo,now);
            visualStatus="Фотоориентиры: "+photoCorners.size();
            runOnUiThread(()->{
                if(running&&stage==0&&cornerPending){
                    corners.add(point);lastVerifiedCount=-1;cornerPending=false;latest=null;diagnostics.event(now,"rigid_corner_saved");
                    refresh("Угол сохранён в общей системе координат. Наведи на следующий.");
                }else{cornerPending=false;view.queueEvent(()->photoCorners.remove(point));}
            });
        }catch(Exception e){cornerPending=false;updateTrackingUi(now,"Не удалось сохранить угол. Попробуй снова.");}
    }
    private void capturePhoto(Point point,float[] world,CameraLuma photo,long now){
        float[] px=photo.project(world);
        if(px==null){diagnostics.event(now,"photo_corner_not_in_frustum");return;}
        int x=Math.round(px[0]),y=Math.round(px[1]);
        if(x<15||x>=photo.w-15||y<15||y>=photo.h-15){diagnostics.event(now,"photo_corner_outside_image");return;}
        VisualPatch patch=VisualPatch.capture(photo.data,photo.w,photo.h,x,y,px[2]);
        if(patch!=null){photoCorners.put(point,patch);diagnostics.event(now,"photo_patch_saved_"+photoCorners.size());}
        else diagnostics.event(now,"photo_patch_low_texture");
    }
    private void retryPhotos(Frame frame,Pose pose,long now){
        if(now-photoRetry<1000||stage>=3||photoCorners.size()>=contour.length||anchorConflict||!trackingHealthy)return;
        photoRetry=now;CameraLuma image=CameraLuma.read(frame,diagnostics,now);
        if(image==null){diagnostics.event(now,"photo_retry_unavailable");return;}
        for(Point p:contour){
            if(photoCorners.containsKey(p))continue;
            capturePhoto(p,pose.transformPoint(new float[]{p.x,0,p.z}),image,now);
        }
        visualStatus="Фотоориентиры: "+photoCorners.size();
    }
    private void savedFallback(long now){
        if(contour.length>0){
            measurementOverlay.showSavedPlan(contour);
            if(now-lastFallbackEvent>1500){lastFallbackEvent=now;diagnostics.event(now,"saved_plan_preview");}
        }else measurementOverlay.clear();
    }
    private boolean tryVisualCorrection(Session s,Frame frame,Pose base,Pose guess,long now){
        if(stage>=3||cornerPending||openingStart!=null||photoCorners.size()<2||now-visualTime<800||now-visualApplied<3500)return false;
        visualTime=now;CameraLuma image=CameraLuma.read(frame,diagnostics,now);if(image==null)return false;
        ArrayList<Point> points=new ArrayList<>();ArrayList<double[]> m=new ArrayList<>(),q=new ArrayList<>();
        int checked=0;
        for(Point p:contour){
            VisualPatch patch=photoCorners.get(p);if(patch==null)continue;
            float[] px=image.project(guess.transformPoint(new float[]{p.x,0,p.z}));
            if(px==null||px[0]<20||px[0]>image.w-20||px[1]<20||px[1]>image.h-20)continue;
            if(checked++>=6)break;
            VisualPatch.Match hit=patch.find(image.data,image.w,image.h,Math.round(px[0]),Math.round(px[1]),px[2],Math.min(72,image.w/9));
            if(hit==null)continue;float[] loc=image.floor(hit.x,hit.y,base);if(loc==null)continue;
            points.add(p);m.add(new double[]{p.x,0,p.z});q.add(new double[]{loc[0],0,loc[2]});
        }
        visualStatus="Фотоориентиры: "+photoCorners.size()+" · совпало "+points.size();
        double span=0;for(int i=0;i<points.size();i++)for(int j=0;j<i;j++)span=Math.max(span,distance(points.get(i),points.get(j)));
        if(points.size()<2||span<.75){visualPrevious=null;return false;}
        double[][] mm=m.toArray(new double[0][]),qq=q.toArray(new double[0][]);
        CornerFit.Result fit=CornerFit.fit(mm,qq,fitAngle);
        if(!fit.accepted()||fit.error>.04){visualPrevious=null;return false;}
        Pose inv=base.inverse();double max=0;
        for(int i=0;i<points.size();i++){Point p=points.get(i);float[] predicted=inv.transformPoint(guess.transformPoint(new float[]{p.x,0,p.z}));
            double delta=Math.hypot(predicted[0]-qq[i][0],predicted[2]-qq[i][2]);max=Math.max(max,delta);}
        if(max>.35){visualPrevious=null;visualStatus+=" · большой сдвиг: перепривяжи вручную";return false;}
        if(max<.025&&!anchorConflict){visualPrevious=null;visualStatus+=" · совпадают";return false;}
        CornerFit.Result prior=visualPrevious;visualPrevious=fit;
        if(prior==null||Math.hypot(prior.x-fit.x,prior.z-fit.z)>.035||Math.abs(Math.atan2(Math.sin(prior.angle-fit.angle),Math.cos(prior.angle-fit.angle)))>.035)return false;
        // A visual match is advisory in this alpha: do not silently change room pose.
        visualApplied=now;visualPrevious=null;
        visualStatus="Фотоориентиры: возможный сдвиг "+Math.round(max*1000)+" мм · проверь два угла";
        diagnostics.event(now,"visual_shift_advisory_"+Math.round(max*1000)+"mm");return false;
    }
    private void updateTrackingUi(long now,String message){
        if(now-lastUI>130||message!=null){lastUI=now;runOnUiThread(()->refresh(message));}
    }
    private static Point localPoint(Pose inverse,Pose world){
        float[] p=inverse==null?world.getTranslation():inverse.transformPoint(world.getTranslation());
        return new Point(p[0],p[1],p[2]);
    }
    private static FloatBuffer buffer(float[] f){FloatBuffer b=ByteBuffer.allocateDirect(f.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(f).position(0);return b;}
    private static int shader(int type,String source){int id=GLES20.glCreateShader(type);GLES20.glShaderSource(id,source);GLES20.glCompileShader(id);int[] ok=new int[1];GLES20.glGetShaderiv(id,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(GLES20.glGetShaderInfoLog(id));return id;}
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        vertices=buffer(new float[]{-1,-1,1,-1,-1,1,1,1});texCoords=buffer(new float[8]);
        int[] t=new int[1];GLES20.glGenTextures(1,t,0);texture=t[0];GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,texture);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
        program=GLES20.glCreateProgram();GLES20.glAttachShader(program,shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 aPos;attribute vec2 aUV;varying vec2 vUV;void main(){gl_Position=vec4(aPos,0.,1.);vUV=aUV;}"));
        GLES20.glAttachShader(program,shader(GLES20.GL_FRAGMENT_SHADER,"#extension GL_OES_EGL_image_external : require\nprecision mediump float;uniform samplerExternalOES tex;varying vec2 vUV;void main(){gl_FragColor=texture2D(tex,vUV);}"));GLES20.glLinkProgram(program);
        position=GLES20.glGetAttribLocation(program,"aPos");uv=GLES20.glGetAttribLocation(program,"aUV");sampler=GLES20.glGetUniformLocation(program,"tex");compositor.init();
    }
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){width=w;height=h;compositor.invalidate();GLES20.glViewport(0,0,w,h);}
    private void updatePreScan(Session s,Frame frame,long now){
        if(preReset.getAndSet(false)){
            if(preScanAnchor!=null){preScanAnchor.detach();preScanAnchor=null;}
            preCollector=new PreScanCollector();preSnapshot=preCollector.map.snapshot(0,false,false);
            preStable=-1;preFrame=-1;preSample=-1;preReady=false;
            diagnostics.event(now,"prescan_reset");
        }
        if(frame.getCamera().getTrackingState()!=TrackingState.TRACKING||frame.getTimestamp()==0){
            preStable=-1;preReady=false;preStatus="Отслеживание прервано. Плавно наведи на знакомую стену.";
            measurementOverlay.clear();updateTrackingUi(now,null);return;
        }
        if(prePaused){
            preStable=-1;preReady=false;measurementOverlay.clear();updateTrackingUi(now,null);return;
        }
        if(frame.getTimestamp()==preFrame){
            if(now-preFrameTime>500){preStable=-1;preReady=false;preStatus="Ожидаю новый кадр камеры.";measurementOverlay.clear();updateTrackingUi(now,null);}
            else measurementOverlay.drawLast();
            return;
        }
        preFrame=frame.getTimestamp();if(preFrameTime>=0&&now-preFrameTime>500)preStable=-1;preFrameTime=now;
        if(preScanAnchor==null){
            Pose camera=frame.getCamera().getPose();
            preScanAnchor=s.createAnchor(Pose.makeTranslation(camera.tx(),camera.ty(),camera.tz()));
            diagnostics.event(now,"prescan_anchor_created");
        }
        if(preScanAnchor.getTrackingState()!=TrackingState.TRACKING){
            preReady=false;preStable=-1;
            preStatus=preScanAnchor.getTrackingState()==TrackingState.STOPPED?"Опора облака потеряна. Нажми «Очистить» или перейди к обмеру.":"Восстанавливаю пространственную карту.";
            measurementOverlay.clear();updateTrackingUi(now,null);return;
        }
        if(preStable<0)preStable=now;
        Pose base=preScanAnchor.getPose();
        if(preSample<0||now-preSample>=300){
            preSample=now;preSnapshot=preCollector.collect(s,frame,base,depthSupported,diagnostics,now);
            if(now-preLog>=2000){preLog=now;diagnostics.event(now,"prescan_points_"+preSnapshot.count()+"_dirs_"+preSnapshot.directions()+"_walls_"+preSnapshot.walls+"_depthframes_"+preSnapshot.depthFrames);}
        }
        PreScanMap.Snapshot shot=preSnapshot;
        preReady=stage==PRE_SCAN&&!prePaused&&shot.sufficient()&&now-preStable>=1500;
        preStatus=!shot.lowerPlane?"Плавно просканируй пол.":!shot.down?"Наклони камеру к полу.":!shot.up?"Подними камеру к потолку.":shot.directions()<5||shot.walls<2?"Медленно обходи комнату и направляй камеру на разные стены.":preReady?"Карта для предварительной привязки готова.":"Продолжай плавно перемещать камеру.";
        measurementOverlay.showCloud(frame.getCamera(),base,shot);updateTrackingUi(now,null);
    }
    @Override public void onDrawFrame(GL10 gl){
        GLES20.glClearColor(0,0,0,1);GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        Session s=session;if(!running||s==null||texture==0)return;
        long renderStart=android.os.SystemClock.elapsedRealtimeNanos();
        try{
            s.setCameraTextureName(texture);s.setDisplayGeometry(getWindowManager().getDefaultDisplay().getRotation(),width,height);
            Frame frame=s.update();long now=android.os.SystemClock.elapsedRealtime();
            int anchorCount=0,tracked=0;
            if(floorAnchor!=null){anchorCount++;if(floorAnchor.getTrackingState()==TrackingState.TRACKING)tracked++;}
            if(preScanAnchor!=null){anchorCount++;if(preScanAnchor.getTrackingState()==TrackingState.TRACKING)tracked++;}
            if(controlAnchor!=null){anchorCount++;if(controlAnchor.getTrackingState()==TrackingState.TRACKING)tracked++;}
            diagnostics.sample(now,previousArFrame>0?Math.max(0,(frame.getTimestamp()-previousArFrame)/1000000):0,stage,
                frame.getCamera().getTrackingState().name(),frame.getCamera().getTrackingFailureReason().name(),
                floorAnchor==null?"NONE":floorAnchor.getTrackingState().name(),contour.length,anchorCount,tracked,lastFitError,visualStatus,width,height,renderMs);
            if(resetRequested.getAndSet(false)){
                if(floorAnchor!=null){floorAnchor.detach();floorAnchor=null;}
                stableHit.reset();trackingSince=-1;latest=null;fitAngle=0;roomBinding.reset();wallBinding.invalidate();lastFitError=Double.NaN;recovery.reset();anchorConflict=false;photoCorners.clear();visualPrevious=null;visualStatus="Фотоориентиры: 0";
            }
            if(frame.getTimestamp()==0){if(stage==PRE_SCAN){preReady=false;preStable=-1;preStatus="Ожидаю камеру.";updateTrackingUi(now,null);}invalidateTracking();stableHit.reset();trackingSince=-1;measurementOverlay.clear();return;}
            vertices.position(0);texCoords.position(0);frame.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,vertices,Coordinates2d.TEXTURE_NORMALIZED,texCoords);
            GLES20.glUseProgram(program);GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,texture);GLES20.glUniform1i(sampler,0);
            vertices.position(0);texCoords.position(0);GLES20.glEnableVertexAttribArray(position);GLES20.glVertexAttribPointer(position,2,GLES20.GL_FLOAT,false,0,vertices);GLES20.glEnableVertexAttribArray(uv);GLES20.glVertexAttribPointer(uv,2,GLES20.GL_FLOAT,false,0,texCoords);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);GLES20.glDisableVertexAttribArray(position);GLES20.glDisableVertexAttribArray(uv);
            if(stage==PRE_SCAN){updatePreScan(s,frame,now);return;}
            // ARCore world coordinates can change with each update. Use the same
            // live anchor pose for both hit-testing and projection on this frame.
            boolean floorLost=floorAnchor!=null&&floorAnchor.getTrackingState()!=TrackingState.TRACKING;
            if(frame.getCamera().getTrackingState()!=TrackingState.TRACKING || (floorLost&&stage!=4)){
                stableHit.reset();trackingSince=-1;invalidateTracking();anchorConflict=contour.length>0;recovery.lost();savedFallback(now);
                if(lockRequested.getAndSet(false))updateTrackingUi(now,"Не удалось закрепить пол. Попробуй снова.");
                else {
                    if(frame.getCamera().getTrackingState()!=TrackingState.TRACKING)trackingStatus="AR: "+frame.getCamera().getTrackingFailureReason().name()+" · вернись к знакомой стене.";
                    if(floorAnchor!=null&&floorAnchor.getTrackingState()==TrackingState.STOPPED)
                        trackingStatus="Якорь пола потерян. Нажми «Перепривязать контур».";
                    else if(floorLost)trackingStatus="Якорь пола временно недоступен. Контур сохранён.";
                    updateTrackingUi(now,null);
                }
                return;
            }
            if(frame.getTimestamp()==previousArFrame){
                if(previousFrame>=0&&now-previousFrame>350){stableHit.reset();trackingSince=-1;invalidateTracking();recovery.lost();savedFallback(now);updateTrackingUi(now,null);}
                else measurementOverlay.drawLast();
                return;
            }
            previousArFrame=frame.getTimestamp();
            if(previousFrame>=0&&now-previousFrame>400){stableHit.reset();trackingSince=-1;recovery.lost();}
            previousFrame=now;
            if(trackingSince<0)trackingSince=now;
            trackingHealthy=now-trackingSince>=400;
            final int step=stage;
            if(step==4&&floorLost){
                if(!recoveringFloor){recoveringFloor=true;stableHit.reset();trackingSince=now;}
                HitResult hit=null;Point candidate=null;
                for(HitResult h:frame.hitTest(width/2f,height/2f)){
                    Trackable t=h.getTrackable();
                    if(t instanceof Plane&&t.getTrackingState()==TrackingState.TRACKING&&((Plane)t).getType()==Plane.Type.HORIZONTAL_UPWARD_FACING&&((Plane)t).isPoseInPolygon(h.getHitPose())){
                        hit=h;candidate=localPoint(null,h.getHitPose());break;
                    }
                }
                boolean ready=candidate!=null&&trackingHealthy&&stableHit.update(4000,candidate.x,candidate.y,candidate.z,now);
                if(candidate==null)stableHit.reset();
                Point requested=rebindRequest.getAndSet(null);
                if(requested!=null){
                    rebindPending=false;
                    if(ready&&distance(candidate,requested)<.055){
                        Anchor replacement=hit.createAnchor();
                        floorAnchor.detach();floorAnchor=replacement;
                        roomBinding.invalidate();lastFitError=Double.NaN;visualPrevious=null;
                        clearWallAnchors();if(controlAnchor!=null){controlAnchor.detach();controlAnchor=null;}
                        rebindPhase=0;rebindLocalWall=-1;rebindFirstIndex=0;
                        Point[] model=contour;rebindSecondIndex=1;
                        for(int i=2;i<model.length;i++)if(distance(model[0],model[i])>distance(model[0],model[rebindSecondIndex]))rebindSecondIndex=i;
                        localWall=-1;fitAngle=0;recovery.reset();recoveringFloor=false;
                        stableHit.reset();trackingSince=-1;latest=null;trackingHealthy=false;
                        diagnostics.event(now,"floor_reanchored");rebindResult("Пол восстановлен. Повтори два прежних угла контура.",false);
                        savedFallback(now);return;
                    }
                }
                hitTime=now;hitStage=4;latest=ready?candidate:null;
                trackingStatus="Восстановление пола · контур сохранён";measurementOverlay.showSavedPlan(contour);updateTrackingUi(now,null);return;
            }
            if(recoveringFloor){recoveringFloor=false;stableHit.reset();trackingSince=now;rebindRequest.set(null);rebindPending=false;}
            Pose base=floorAnchor==null?null:floorAnchor.getPose();
            boolean wallLocal=step==2&&localWall>=0&&localWall==chosenWall;
            Pose anchorPose=base==null?null:step==4?base:wallLocal?correctedWallPose(base):correctedPose(base);
            if(base!=null&&anchorPose!=null&&step<3&&!wallLocal&&tryVisualCorrection(s,frame,base,anchorPose==null?base:anchorPose,now)){
                invalidateTracking();savedFallback(now);updateTrackingUi(now,"Контур уточнён по фотоориентирам.");return;
            }
            if(floorAnchor!=null&&anchorPose==null){
                String reason=trackingStatus;invalidateTracking();trackingStatus=reason;stableHit.reset();trackingSince=-1;
                savedFallback(now);updateTrackingUi(now,null);return;
            }
            if(anchorPose!=null&&step<3&&!wallLocal)retryPhotos(frame,anchorPose,now);
            final Pose inverse=anchorPose==null?null:anchorPose.inverse();
            if(step==3){
                if(inverse!=null)updateFloorDepth(frame,inverse,now);
                return;
            }
            Point found=null;
            HitResult floorHit=null;
            int wall=-1;
            if((step==0||step==4)&&anchorPose!=null){
                // Center ray in anchor-local coordinates, intersect y=0.
                Pose cameraPose=inverse.compose(frame.getCamera().getDisplayOrientedPose());
                float[] dir=cameraPose.rotateVector(new float[]{0,0,-1});
                if(dir[1]<-.04f){
                    float t=-cameraPose.ty()/dir[1];
                    if(t>.12f&&t<12f){
                        Point p=new Point(cameraPose.tx()+t*dir[0],0,cameraPose.tz()+t*dir[2]);
                        if(Math.hypot(p.x,p.z)<=8)found=p;
                    }
                }
            }else if(step==2&&anchorPose!=null){
                Pose cp=inverse.compose(frame.getCamera().getDisplayOrientedPose());
                float[] dir=cp.rotateVector(new float[]{0,0,-1});
                Point[] poly=contour;double[][] coords=new double[poly.length][2];
                for(int i=0;i<poly.length;i++){coords[i][0]=poly[i].x;coords[i][1]=poly[i].z;}
                WallRay.Hit h=WallRay.hit(coords,new double[]{cp.tx(),cp.ty(),cp.tz()},new double[]{dir[0],dir[1],dir[2]},roomHeight,openingStart==null?chosenWall:openingWall);
                if(h!=null){found=new Point((float)h.x,(float)h.y,(float)h.z,h.wall);wall=h.wall;}
            }else if(step==0||anchorPose!=null){
                for(HitResult hit:frame.hitTest(width/2f,height/2f)){
                    Trackable trackable=hit.getTrackable();Pose pose=hit.getHitPose();
                    boolean plane=trackable instanceof Plane&&trackable.getTrackingState()==TrackingState.TRACKING&&((Plane)trackable).isPoseInPolygon(pose);
                    boolean depth=trackable instanceof DepthPoint&&trackable.getTrackingState()==TrackingState.TRACKING;
                    Point p=localPoint(inverse,pose);
                    if(step==0){
                        if(!plane||((Plane)trackable).getType()!=Plane.Type.HORIZONTAL_UPWARD_FACING)continue;
                        floorHit=hit;
                    }else if(step==1){if(!(plane||depth)||p.y<1||p.y>12)continue;}
                    else if(!(plane||depth)||p.y<-.2||p.y>roomHeight+.2||Math.hypot(p.x,p.z)>8)continue;
                    found=p;break;
                }
            }
            // Require a stationary aim and settled tracking before enabling mark.
            targetPresent=found!=null;
            boolean ready=found!=null&&trackingHealthy&&stableHit.update(step==2?1000+wall:step,found.x,found.y,found.z,now);
            if(found==null||!trackingHealthy)stableHit.reset();
            trackingStatus=!trackingHealthy?"Восстанавливаю отслеживание…":
                    found==null?((step==0||step==4)&&anchorPose!=null?"Наведи на пол в пределах 8 м от якоря.":"Поиск поверхности…"):
                    "Удерживай прицел неподвижно…";
            if(lockRequested.getAndSet(false)){
                if(step==0&&floorAnchor==null&&ready&&floorHit!=null&&!resetRequested.get()){
                    floorAnchor=floorHit.createAnchor();roomBinding.reset();lastFitError=Double.NaN;diagnostics.event(now,"single_room_root_created");
                    floorY=0;latest=null;stableHit.reset();trackingSince=-1;trackingHealthy=false;
                    updateTrackingUi(now,"Пол закреплён пространственным якорем. Наведи на первый угол.");
                    measurementOverlay.clear();return;
                }
                updateTrackingUi(now,"Прицел сместился. Наведи на пол и снова зафиксируй.");
            }
            if(step==4){
                commitRebind(s,rebindRequest.getAndSet(null),found,ready,anchorPose);
                hitTime=now;hitStage=step;latest=ready?found:null;
                measurementOverlay.showSavedPlan(contour);updateTrackingUi(now,null);return;
            }
            commitCorner(s,frame,cornerRequest.getAndSet(null),found,ready,anchorPose,now);
            latestWall=wall;
            hitTime=now;hitStage=step;latest=ready?found:null;
            if(anchorPose!=null||step==0)
                measurementOverlay.projectFrame(frame.getCamera(),contour,found,openingStart,step,anchorPose,anchorPose==null?floorPreview(floorHit):null);
            else measurementOverlay.clear();
            updateTrackingUi(now,null);
        }catch(Exception e){
            diagnostics.event(android.os.SystemClock.elapsedRealtime(),"frame_exception_"+e.getClass().getSimpleName());
            if(stage==PRE_SCAN){preReady=false;preStable=-1;preStatus="Карта временно недоступна. Продолжи плавное сканирование.";}
            invalidateTracking();stableHit.reset();trackingSince=-1;lockRequested.set(false);measurementOverlay.clear();
            updateTrackingUi(android.os.SystemClock.elapsedRealtime(),null);
        }finally{renderMs=(android.os.SystemClock.elapsedRealtimeNanos()-renderStart)/1000000.0;}
    }
}
