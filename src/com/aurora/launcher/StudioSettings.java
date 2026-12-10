package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import java.util.LinkedHashMap;
import java.util.Map;

/** Focused native settings panels, with local previews and a single confirm action. */
final class StudioSettings {
    enum Section {
        WORKSPACE("Grade, ícones e cartões"), DOCK("Dock flutuante"), GLASS("Motor Liquid Glass"),
        LIBRARY("Biblioteca e busca"), GESTURES("Gestos"), MOTION("Física e desempenho"),
        SPATIAL("Wallpapers espaciais"), LOCK("Tela de bloqueio e atalhos");
        final String title;
        Section(String title){this.title=title;}
    }
    interface Actions{
        void onApply();
        void onWallpaper();
        void onForeground(boolean lock);
        void onRemoveForeground(boolean lock);
        void onWeather();
        void onDiagnostics();
        void onIconPacks();
    }
    private final Activity activity;
    private final SharedPreferences prefs;
    private final Actions actions;
    private final Map<String,Integer> numbers=new LinkedHashMap<>();
    private final Map<String,Boolean> switches=new LinkedHashMap<>();
    private final LinearLayout panel;
    private final Section section;
    private final Sample sample;
    private ImageView glassPreviewWallpaper;
    private View glassPreviewSurface;
    private AlertDialog dialog;

    static void show(Activity activity,Section section,Actions actions){
        new StudioSettings(activity,section,actions).show();
    }
    private StudioSettings(Activity activity,Section section,Actions actions){
        this.activity=activity;this.section=section;this.actions=actions;
        prefs=activity.getSharedPreferences("aurora",0);
        panel=new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16),dp(8),dp(16),dp(14));
        sample=new Sample();
    }
    private void show(){
        switch(section){
            case WORKSPACE:
                add(sample,132,0);
                slider("Colunas","gridColumns",4,3,5,"");
                slider("Fileiras por página","gridRows",activity.getResources().getConfiguration().screenHeightDp<665?2:3,2,5,"");
                slider("Margem lateral","workspaceMargin",12,4,24," dp");
                slider("Espaçamento","workspaceGap",6,2,14," dp");
                slider("Escala dos ícones","homeIconScale",93,60,100,"%");
                slider("Curvatura contínua","iconCurvature",27,18,38,"%");
                toggle("Nomes dos aplicativos","showLabels",true);
                toggle("Widget de bateria na Home","batteryWidget",false);
                toggle("Moldura para ícones sem versão no pack","packFrameUnmapped",false);
                toggle("Guias da grade durante edição","gridGuides",false);
                button("Pacotes de ícones · Clássico 16 e Cristal 27",actions::onIconPacks);
                break;
            case DOCK:
                add(sample,126,0);
                toggle("Dock de vidro","dockGlass",true);
                toggle("Cor do papel de parede","dockDynamic",false);
                toggle("Nomes no Dock","dockLabels",false);
                slider("Curvatura do Dock","dockCurvature",46,26,50,"%");
                slider("Margens do Dock","dockMargin",6,0,22," dp");
                slider("Elevação","dockElevation",3,0,24," dp");
                slider("Padding horizontal","dockPaddingX",8,2,20," dp");
                slider("Padding vertical","dockPaddingY",12,4,22," dp");
                slider("Tamanho dos ícones","dockIconSize",64,38,76," dp");
                break;
            case GLASS:
                toggle("Óptica Lumen · lente e dispersão","lumenOptics",true);
                toggle("Motor Photon avançado","photonOptics",true);
                slider("Reflexão óptica nas extremidades","photonFresnel",45,0,100,"%");
                slider("Transição progressiva do desfoque","photonProgressive",70,0,100,"%");
                add(glassPreview(),146,0);
                choice("Material","glassMode",0,new String[]{"Fluido","Fumê clássico","Sólido","Âmbar HUD"});
                toggle("Reduzir transparência","reduceTransparency",false);
                choice("Painéis e menus","panelStyle",0,new String[]{"Cristal","Grafite","Azul"});
                slider("Qualidade","liquidQuality",4,0,4,"");
                slider("Desfoque","liquidBlur",4,0,16," dp");
                slider("Altura da lente","liquidHeight",16,2,30," dp");
                slider("Refração","liquidRefraction",30,0,40,"");
                slider("Vivacidade","glassVibrancy",145,70,190,"%");
                slider("Dispersão cromática","glassChroma",8,0,20,"%");
                slider("Brilho das bordas","glassReflection",65,0,100,"%");
                slider("Direção da luz","glassLightAngle",135,0,360,"°");
                toggle("Luminosidade adaptativa","glassAdaptive",true);
                toggle("Fundo AMOLED em biblioteca, busca e ajustes","amoledPanels",false);
                detail("O vidro usa o wallpaper local. A qualidade mínima reduz o trabalho da GPU.");
                break;
            case LIBRARY:
                toggle("Atalhos nativos ao segurar app","nativeAppShortcuts",true);
                toggle("Atalhos rápidos na página Hoje","todayQuickActions",true);
                toggle("Bateria na página Hoje","todayBattery",true);
                toggle("Barra inferior só com Pesquisar (Biblioteca: deslize para cima)","homeBarMinimal",true);
                toggle("Busca rápida no topo","searchTop",false);
                toggle("Abrir teclado na biblioteca","drawerKeyboard",false);
                toggle("Lista alfabética por padrão","drawerAlphabetical",false);
                toggle("Cápsula de avisos no topo da Home","noticesTop",false);
                slider("Colunas da lista","drawerColumns",4,3,6,"");
                slider("Tamanho dos ícones da biblioteca","libraryIconScale",100,65,140,"%");
                choice("Buscador da web","webSearchEngine",0,new String[]{"Google","DuckDuckGo","Brave"});
                detail("A pesquisa local encontra apps e configurações. A pesquisa na web abre o navegador ao tocar no resultado.");
                break;
            case GESTURES:
                choice("Deslizar para cima","gestureUp",0,new String[]{"Biblioteca","Busca","Jarvis","Central de controle","Notificações","Nenhuma ação"});
                choice("Deslizar para baixo (centro)","gestureDown",1,new String[]{"Biblioteca","Busca","Jarvis","Central de controle","Notificações","Nenhuma ação"});
                toggle("Duplo toque no espaço vazio bloqueia o AURA","gestureDouble",false);
                toggle("Pinçar para editar","gesturePinch",true);
                break;
            case MOTION:
                choice("Perfil de movimento","motionProfile",1,new String[]{"Suave","Equilibrado","Rápido"});
                detail("Suave: mola mais longa. Equilibrado: resposta natural. Rápido: menos demora e balanço.");
                TextView demo=text("Toque para testar a mola",15,AuraPalette.INK);
                demo.setGravity(Gravity.CENTER);demo.setBackground(Glass.button(activity,22,0xff36516e,70));
                demo.setOnClickListener(v->{
                    v.animate().cancel();
                    if(draftFlag("reduceMotion",false)||!android.animation.ValueAnimator.areAnimatorsEnabled()){v.setScaleX(1);v.setScaleY(1);return;}
                    int profile=draft("motionProfile",1);
                    v.setScaleX(.87f);v.setScaleY(.87f);
                    v.animate().scaleX(1).scaleY(1).setDuration(Math.round(420*FlowMath.duration(profile)))
                        .setInterpolator(profile==0?new Spring(5.7f,8.4f):profile==2?new Spring(9f,4f):new Spring(7f,8f)).start();
                });
                add(demo,54,5);
                slider("Rigidez da mola","springStiffness",100,65,145,"%");
                slider("Amortecimento","springDamping",100,80,125,"%");
                slider("Velocidade das pastas","folderMotionSpeed",100,70,140,"%");
                toggle("Resposta tátil em gestos e grade","gridHaptics",true);
                toggle("Efeito elástico dos gestos","elasticScroll",true);
                toggle("Reduzir movimento","reduceMotion",false);
                button("Diagnóstico local da interface",actions::onDiagnostics);
                break;
            case SPATIAL:
                slider("Escurecer papel de parede","wallpaperDim",0,0,60,"%");
                toggle("Parallax ao inclinar o celular","spatialEnabled",false);
                slider("Intensidade do movimento","spatialDepth",45,5,100,"%");
                slider("Separação do primeiro plano","spatialForegroundDepth",70,0,100,"%");
                slider("Ampliação das camadas","spatialZoom",10,4,18,"%");
                toggle("Chuva visual na tela inicial","rainEnabled",false);
                slider("Quantidade de partículas","rainDensity",25,5,45,"");
                detail("Use um wallpaper de fundo e, opcionalmente, uma imagem PNG transparente como primeiro plano. A profundidade é definida por camadas escolhidas por você.");
                button("Escolher papel de parede",actions::onWallpaper);
                button("Primeiro plano · tela inicial",()->actions.onForeground(false));
                button("Primeiro plano · bloqueio",()->actions.onForeground(true));
                button("Remover primeiro plano da Home",()->actions.onRemoveForeground(false));
                button("Remover primeiro plano do bloqueio",()->actions.onRemoveForeground(true));
                button("Clima por cidade",actions::onWeather);
                break;
            case LOCK:
                toggle("Widgets próximos dos atalhos","lockWidgetsBottom",true);
                toggle("Profundidade do relógio com recorte PNG","lockDepthClock",true);
                slider("Altura do relógio","lockClockScale",100,70,115,"%");
                toggle("Data abreviada","lockShortDate",true);
                choice("Acabamento do relógio","lockClockMaterial",0,new String[]{"Cristal","Sólido","Contorno"});
                String[] shortcuts={"Personalizar","Câmera","Alarmes","Central de controle","Jarvis","Lanterna"};
                choice("Atalho esquerdo","lockLeftShortcut",5,shortcuts);
                choice("Atalho direito","lockRightShortcut",1,shortcuts);
                detail("O bloqueio e as permissões do Android permanecem ativos. Os atalhos seguem a proteção configurada do AURA.");
                break;
        }
        ScrollView scroll=new ScrollView(activity);
        scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);scroll.addView(panel);
        dialog=new AlertDialog.Builder(activity).setTitle(section.title).setView(scroll)
                .setNegativeButton("Cancelar",null).setPositiveButton("Aplicar",(d,w)->apply()).create();
        EditMotion.styleDialog(activity,dialog);
        dialog.show();
    }
    private void apply(){
        SharedPreferences.Editor edit=prefs.edit();
        for(Map.Entry<String,Integer> item:numbers.entrySet())edit.putInt(item.getKey(),item.getValue());
        for(Map.Entry<String,Boolean> item:switches.entrySet())edit.putBoolean(item.getKey(),item.getValue());
        edit.apply();actions.onApply();
    }
    private void slider(String label,String key,int fallback,int min,int max,String suffix){
        int current=StyleValues.value(prefs,key,fallback,min,max);
        numbers.put(key,current);
        LinearLayout row=new LinearLayout(activity);row.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text(label,14,AuraPalette.INK);
        row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView value=text(current+suffix,14,AuraPalette.ACCENT);row.addView(value);
        add(row,-2,11);
        SeekBar bar=new SeekBar(activity);bar.setMax(max-min);bar.setProgress(current-min);
        bar.setContentDescription(label);bar.setProgressTintList(ColorStateList.valueOf(AuraPalette.ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(0xffd8f3ff));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar seek,int progress,boolean user){
                numbers.put(key,min+progress);value.setText((min+progress)+suffix);refreshPreview();
            }
            public void onStartTrackingTouch(SeekBar seek){}
            public void onStopTrackingTouch(SeekBar seek){}
        });
        add(bar,42,0);
    }
    private void toggle(String label,String key,boolean fallback){
        Switch view=new Switch(activity);
        view.setBackground(PanelMaterial.action(activity,16));view.setPadding(dp(12),0,dp(10),0);PanelMaterial.switchStyle(view);
        view.setText(label);view.setTextColor(AuraPalette.INK);view.setTextSize(14);view.setShowText(false);
        boolean checked=prefs.getBoolean(key,fallback);
        switches.put(key,checked);view.setChecked(checked);
        view.setOnCheckedChangeListener((button,value)->{switches.put(key,value);refreshPreview();});
        add(view,-2,7);view.setMinHeight(dp(48));
    }
    private void choice(String label,String key,int fallback,String[] values){
        int saved=StyleValues.value(prefs,key,fallback,0,values.length-1);numbers.put(key,saved);
        add(text(label,14,AuraPalette.INK),-2,10);
        if(values.length<=4){
            GlassSegments segments=new GlassSegments(activity,values,saved,index->{
                numbers.put(key,index);refreshPreview();
            });
            segments.setContentDescription(label);
            add(segments,48,5);return;
        }
        Spinner spinner=new Spinner(activity);
        spinner.setContentDescription(label);
        spinner.setAdapter(new ArrayAdapter<>(activity,android.R.layout.simple_spinner_dropdown_item,values));
        spinner.setSelection(saved);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> parent,View view,int position,long id){numbers.put(key,position);refreshPreview();}
            public void onNothingSelected(AdapterView<?> parent){}
        });
        add(spinner,49,1);
    }
    private View glassPreview(){
        FrameLayout frame=new FrameLayout(activity);
        frame.setClipToOutline(true);
        frame.setBackground(AuraPalette.solid(activity,0xff18263a,24));
        glassPreviewWallpaper=new ImageView(activity);
        glassPreviewWallpaper.setImageResource(R.drawable.dawn);
        glassPreviewWallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(glassPreviewWallpaper,new FrameLayout.LayoutParams(-1,-1));
        FrameLayout surface=new FrameLayout(activity);
        glassPreviewSurface=surface;
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,dp(94),Gravity.CENTER);
        lp.leftMargin=dp(18);lp.rightMargin=dp(18);
        frame.addView(surface,lp);
        LinearLayout words=new LinearLayout(activity);words.setGravity(Gravity.CENTER);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView title=text("AURA",23,AuraPalette.INK);AuraTypography.title(title,23);
        words.addView(title);words.addView(text("Prévia do material",12,AuraPalette.INK));
        surface.addView(words,new FrameLayout.LayoutParams(-1,-1));
        refreshPreview();return frame;
    }
    private void refreshPreview(){
        sample.invalidate();
        if(glassPreviewSurface!=null)LiquidSurface.preview(glassPreviewSurface,glassPreviewWallpaper,31,0xff36536e,52,numbers,switches);
    }
    private void detail(String copy){TextView label=text(copy,13,AuraPalette.MUTED);label.setLineSpacing(dp(2),1f);add(label,-2,12);}
    private void button(String title,Runnable action){
        TextView button=text(title,14,AuraPalette.INK);button.setGravity(Gravity.CENTER);
        button.setBackground(PanelMaterial.action(activity,22));
        button.setMinHeight(dp(48));button.setFocusable(true);
        button.setOnClickListener(v->{apply();dialog.dismiss();action.run();});
        add(button,-2,8);
    }
    private TextView text(String copy,int size,int color){
        TextView view=new TextView(activity);view.setText(copy);view.setTextColor(color);AuraTypography.apply(view,size,false);return view;
    }
    private void add(View view,int height,int gap){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));lp.topMargin=dp(gap);panel.addView(view,lp);
    }
    private int dp(float value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}

    private int draft(String key,int fallback){return numbers.containsKey(key)?numbers.get(key):prefs.getInt(key,fallback);}
    private boolean draftFlag(String key,boolean fallback){return switches.containsKey(key)?switches.get(key):prefs.getBoolean(key,fallback);}
    private final class Sample extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF area=new RectF();
        private final Path path=new Path();
        Sample(){super(activity);setContentDescription("Prévia ilustrativa das opções de aparência");}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            float width=getWidth(),height=getHeight();
            p.setShader(new LinearGradient(0,0,width,height,new int[]{0xff0d263d,0xff225a67,0xff182038},null,Shader.TileMode.CLAMP));
            canvas.drawRoundRect(0,0,width,height,dp(16),dp(16),p);p.setShader(null);
            if(section==Section.WORKSPACE){
                int cols=Math.max(3,Math.min(5,draft("gridColumns",4)));
                int gap=dp(draft("workspaceGap",6));float margin=dp(draft("workspaceMargin",12));
                float cell=(width-margin*2)/cols,edge=Math.min((height-dp(14))/2,Math.max(4,cell-gap)*draft("homeIconScale",93)/100f);
                for(int row=0;row<2;row++)for(int col=0;col<cols;col++){
                    float x=margin+col*cell+(cell-edge)/2,y=(height/2-edge)/2+row*height/2;
                    area.set(x,y,x+edge,y+edge);
                    ContinuousShape.build(path,area,edge*draft("iconCurvature",27)/100f);
                    p.setColor(new int[]{0xff82b5d3,0xff52a69c,0xff5a76a2}[(row+col)%3]);canvas.drawPath(path,p);
                }
            }else if(section==Section.DOCK){
                int margin=dp(8+draft("dockMargin",6)), elevation=dp(5+draft("dockElevation",3));
                float left=margin,right=width-margin,bottom=height-elevation;
                float horizontal=dp(draft("dockPaddingX",8));
                float edge=Math.max(dp(12),Math.min(dp(draft("dockIconSize",64)*.72f),(right-left-horizontal*2)/4));
                float top=bottom-Math.min(height-dp(8),edge+dp(draft("dockPaddingY",12)));
                if(draftFlag("dockGlass",true)){
                    p.setColor(draftFlag("dockDynamic",false)?0x992d7f84:0x93131e30);
                    canvas.drawRoundRect(left,top,right,bottom,(bottom-top)*draft("dockCurvature",46)/100f,(bottom-top)*draft("dockCurvature",46)/100f,p);
                    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));p.setColor(0x83afe5f6);
                    canvas.drawRoundRect(left,top,right,bottom,(bottom-top)*draft("dockCurvature",46)/100f,(bottom-top)*draft("dockCurvature",46)/100f,p);p.setStyle(Paint.Style.FILL);
                }
                for(int i=0;i<4;i++){
                    float available=(right-left-horizontal*2)/4;
                    float x=left+horizontal+i*available+(available-edge)/2,y=(top+bottom-edge)/2;
                    area.set(x,y,x+edge,y+edge);ContinuousShape.build(path,area,edge*.27f);
                    p.setColor(new int[]{0xffe6edfa,0xff4ca88d,0xff647fa8,0xffefb77e}[i]);canvas.drawPath(path,p);
                    if(draftFlag("dockLabels",false)){
                        p.setColor(0xffdce7f3);canvas.drawRoundRect(x+edge*.18f,y+edge+dp(2),x+edge*.82f,y+edge+dp(5),dp(2),dp(2),p);
                    }
                }

            }
        }
    }
}
