package com.aurora.launcher;

import android.Manifest;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.speech.tts.UtteranceProgressListener;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.text.InputType;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Locale;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class JarvisPanel {
    static final int MICROPHONE = 91;
    private static final Locale PORTUGUESE = new Locale("pt", "BR");
    private final MainActivity host;
    private final JarvisApi api;
    private final JarvisFishVoice fish;
    private final ExecutorService audioWorker=Executors.newSingleThreadExecutor();
    private android.media.MediaPlayer fishPlayer;
    private java.io.File fishFile;
    private int fishTicket;
    private static final String FISH_PREVIEW="Sistemas prontos. Estou à disposição. Qual será o nosso próximo projeto?";
    private final JarvisLocalStore memory;
    private final JarvisResearch research = new JarvisResearch();
    private final SharedPreferences learningPrefs;
    private final TextView researchButton;
    private final LinearLayout researchLinks;
    private JarvisLocalBrain.Result lastStudy;
    private String lastTopic = "";
    private long lastLookupAt;
    private List<JarvisLocalBrain.Lesson> lessons;
    private volatile JarvisLocalBrain brain;
    private boolean memoryReadable = true;
    private JarvisStudyProfile profile=new JarvisStudyProfile();
    private boolean profileReadable=true;
    private String lastQuestion = "";
    private final TextView brainBadge, memoryInfo, sourceLabel;
    private final LinearLayout localActions;
    private final Dialog dialog;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService localWorker = Executors.newSingleThreadExecutor();
    private final ArrayList<JSONObject> history = new ArrayList<>();
    private final JarvisRobot robot;
    private final TextView status, answer;
    private final EditText input;
    private final TextView mic, send;
    private SpeechRecognizer recognition;
    private TextToSpeech voice;
    private AlertDialog keyDialog;
    private boolean voiceReady, listening, busy, closed;
    private int generation;

    JarvisPanel(MainActivity host, Runnable dismissed) {
        this.host = host;
        api = new JarvisApi(host);
        fish=new JarvisFishVoice(host);
        memory = new JarvisLocalStore(host);
        learningPrefs=host.getSharedPreferences("jarvis_learning",0);
        try {
            lessons = memory.load();
        } catch (Exception unreadable) {
            memoryReadable = false;
            lessons = new ArrayList<>();
        }
        try { profile=JarvisStudyProfile.decode(memory.loadProfile()); }
        catch(Exception unavailable){profileReadable=false;}
        brain = new JarvisLocalBrain(lessons);
        dialog = new Dialog(host);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = new LinearLayout(host);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(18), dp(10), dp(18), dp(20));
        panel.setBackground(PanelMaterial.surface(host,32));
        android.view.View grabber = new android.view.View(host);
        grabber.setBackground(AuraPalette.solid(host, 0x59ffffff, 3));
        LinearLayout.LayoutParams grab = new LinearLayout.LayoutParams(dp(38), dp(5));
        grab.bottomMargin = dp(10);
        panel.addView(grabber, grab);
        LinearLayout header = new LinearLayout(host);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("Jarvis", 30);
        AuraTypography.title(title, 30);
        panel.addView(title,new LinearLayout.LayoutParams(-1,-2));
        header.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        header.addView(chip("Voz", this::voiceDialog), chipParams());
        header.addView(chip("Cérebro", this::configure), chipParams());
        header.addView(chip("Fechar", this::close), chipParams());
        panel.addView(header, new LinearLayout.LayoutParams(-1, -2));
        brainBadge = text("", 12);
        brainBadge.setGravity(Gravity.CENTER);
        brainBadge.setPadding(dp(14), dp(6), dp(14), dp(6));
        brainBadge.setTextColor(0xffbfe0ff);
        brainBadge.setLetterSpacing(.06f);
        brainBadge.setBackground(PanelMaterial.field(host,16));
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(-2, -2);
        badgeParams.topMargin = dp(8);
        panel.addView(brainBadge, badgeParams);
        robot = new JarvisRobot(host, android.animation.ValueAnimator.areAnimatorsEnabled()
                && !host.getSharedPreferences("aurora", 0).getBoolean("reduceMotion", false));
        panel.addView(robot, new LinearLayout.LayoutParams(-1, dp(host.getResources().getConfiguration().screenHeightDp<720?112:144)));
        status = text("", 15);
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(status, new LinearLayout.LayoutParams(-1, -2));
        memoryInfo = text("", 12);
        memoryInfo.setGravity(Gravity.CENTER);
        memoryInfo.setTextColor(0xffbcdfeb);
        memoryInfo.setPadding(0, dp(4), 0, dp(6));
        panel.addView(memoryInfo, new LinearLayout.LayoutParams(-1, -2));
        answer = text("", 16);
        answer.setTextIsSelectable(true);
        answer.setPadding(dp(16), dp(12), dp(16), dp(12));
        answer.setLineSpacing(0, 1.12f);
        answer.setBackground(PanelMaterial.field(host,20));
        answer.setVisibility(android.view.View.GONE);
        answer.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) {
                answer.setVisibility(e.length() == 0 ? android.view.View.GONE : android.view.View.VISIBLE);
            }
        });
        LinearLayout.LayoutParams bubble = new LinearLayout.LayoutParams(-1, -2);
        bubble.topMargin = dp(6);
        panel.addView(answer, bubble);
        sourceLabel = text("", 11);
        sourceLabel.setGravity(Gravity.CENTER);
        sourceLabel.setTextColor(0xffa8d9e3);
        sourceLabel.setVisibility(android.view.View.GONE);
        panel.addView(sourceLabel, new LinearLayout.LayoutParams(-1, -2));
        researchLinks=new LinearLayout(host);
        researchLinks.setOrientation(LinearLayout.VERTICAL);
        researchLinks.setVisibility(android.view.View.GONE);
        panel.addView(researchLinks,new LinearLayout.LayoutParams(-1,-2));
        input = new EditText(host);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(0xffbbd3dd);
        input.setHint("Digite sua pergunta");
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4000)});
        input.setSingleLine(true);
        input.setPadding(dp(18), dp(12), dp(18), dp(12));
        input.setBackground(PanelMaterial.field(host,22));
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEND) return false;
            submit();
            return true;
        });
        LinearLayout.LayoutParams field = new LinearLayout.LayoutParams(-1, -2);
        field.topMargin = dp(10);
        panel.addView(input, field);
        LinearLayout actions = new LinearLayout(host);
        mic = button("Falar", this::microphone);
        send = button("Enviar", this::submit);
        send.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x40ffffff), AuraPalette.solid(host, 0xff0a84ff, 23), null));
        actions.addView(mic, gap(48));
        actions.addView(send, gap(48));
        panel.addView(actions, new LinearLayout.LayoutParams(-1, -2));
        localActions = new LinearLayout(host);
        localActions.setPadding(0, dp(6), 0, 0);
        TextView teach = button("Ensinar", () -> teach(null));
        TextView memories = button("Memória", this::showMemories);
        localActions.addView(teach, gap(48));
        localActions.addView(memories, gap(48));
        panel.addView(localActions, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout tools = new LinearLayout(host);
        researchButton=button("Pesquisar",this::researchDialog);
        TextView commands=button("Comandos",this::showCommandGuide);
        tools.addView(researchButton,gap(44));
        tools.addView(button("Aprender",this::learningDialog),gap(44));
        tools.addView(commands,gap(44));
        panel.addView(tools,new LinearLayout.LayoutParams(-1,-2));
        refreshMode();

        ScrollView scroll = new ScrollView(host);
        scroll.addView(panel);
        dialog.setContentView(scroll);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.setOnDismissListener(d -> {
            closed = true;
            api.close();
            if (keyDialog != null) keyDialog.dismiss();
            stop();
            if (voice != null) voice.shutdown();
            worker.shutdownNow();
            localWorker.shutdownNow();
            audioWorker.shutdownNow();
            history.clear();
            dismissed.run();
        });
        dialog.show();
        window.setLayout(Math.min(dp(480), host.getResources().getDisplayMetrics().widthPixels - dp(20)), -2);
        window.setDimAmount(.65f);
        voice = new TextToSpeech(host, result -> host.runOnUiThread(() -> {
            if (closed || voice == null || result != TextToSpeech.SUCCESS) return;
            selectVoice();

            voice.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { updateSpeech(id, true); }
                @Override public void onDone(String id) { updateSpeech(id, false); }
                @Override public void onError(String id) { updateSpeech(id, false); }
            });
        }));
    }

    void submitVoice(String value){if(!closed&&!busy){input.setText(value);submit();}}

    void close() { dialog.dismiss(); }

    private void updateSpeech(String id, boolean speaking) {
        host.runOnUiThread(() -> {
            if (!closed && id.equals(String.valueOf(generation))) {
                robot.state(speaking ? 3 : 0);
                status.setText(speaking ? "Falando…" : "Pronto para a próxima pergunta");
            }
        });
    }

    void stop() {
        generation++;
        stopFish();
        if (recognition != null) {
            recognition.destroy();
            recognition = null;
        }
        if (voice != null) voice.stop();
        listening = false;
        busy = false;
        if (!closed) {
            robot.state(0);
            mic.setText("Falar");
            send.setEnabled(true);
        }
    }

    private JarvisResearch.Report previousReport;
    private final JarvisDialogue dialogue = new JarvisDialogue();
    private final ArrayList<String> recentTurns = new ArrayList<>();

    private void rememberTurn(String question, String response) {
        if (question.isEmpty()) return;
        recentTurns.add("Você: " + question + "\nJarvis: " + response);
        if (recentTurns.size() > 4) recentTurns.remove(0);
    }

    private void offerOpenConversation(String question) {
        final String prompt = (recentTurns.isEmpty() ? "" : android.text.TextUtils.join("\n\n", recentTurns)
                + "\n\n") + "Você: " + question;
        showResponse(generation,question,
                "Ainda não tenho uma resposta confiável para essa pergunta no modo sem chave. Se ela depende de uma informação, posso consultar uma fonte que você escolher. Se quiser desenvolver uma ideia ou analisar o problema em detalhes, pode continuar a conversa com um modelo.",
                "Jarvis · conversa livre",true);
        TextView read=button("Responder usando um trecho meu",()->{
            EditText passage=new EditText(host);
            passage.setHint("Cole o trecho que pode conter a resposta");
            passage.setMinLines(3);
            passage.setMaxLines(8);
            passage.setSaveEnabled(false);
            passage.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12000)});
            AlertDialog box=new AlertDialog.Builder(host).setTitle("Consultar texto no aparelho").setView(passage)
                    .setNegativeButton("Cancelar",null).setPositiveButton("Ler",(x,i)->{
                        String excerpt=JarvisPassage.find(question,passage.getText().toString());
                        showResponse(generation,question,excerpt.isEmpty()?
                                "Não encontrei uma frase suficientemente relacionada à pergunta nesse trecho.":
                                "Esta passagem pode ajudar a responder:\n\n“"+excerpt+"”","Trecho fornecido por você",true);
                    }).create();
            track(box);box.show();
        });
        researchLinks.addView(read,new LinearLayout.LayoutParams(-1,dp(48)));
        TextView search=button("Escolher uma fonte",()->{input.setText(question);researchDialog();});
        researchLinks.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
        TextView open=button("Revisar e continuar no ChatGPT",()->{
            EditText preview=new EditText(host);
            preview.setText(prompt);
            preview.setMaxLines(8);
            preview.setSaveEnabled(false);
            AlertDialog confirm=new AlertDialog.Builder(host).setTitle("Texto para copiar")
                    .setMessage("Revise o texto. Ao continuar, ele será copiado para você colar e enviar no ChatGPT.")
                    .setView(preview).setNegativeButton("Cancelar",null).setPositiveButton("Copiar e abrir",(dlg,id)->{
                        android.content.ClipboardManager clipboard=host.getSystemService(android.content.ClipboardManager.class);
                        if(clipboard==null){status.setText("Área de transferência indisponível.");return;}
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Conversa",preview.getText().toString()));
                        try { host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://chatgpt.com/"))); }
                        catch(android.content.ActivityNotFoundException|SecurityException e){status.setText("Texto copiado. Abra o ChatGPT para colar.");}
                    }).create();
            track(confirm);confirm.show();
        });
        researchLinks.addView(open,new LinearLayout.LayoutParams(-1,dp(48)));
        researchLinks.setVisibility(android.view.View.VISIBLE);
    }

    private boolean learningEnabled() {
        return profileReadable && learningPrefs.getBoolean("learn_topics",true);
    }

    private void recordStudyQuestion(String question) {
        if(!learningEnabled())return;
        JarvisStudyProfile updated=JarvisStudyProfile.decode(profile.encode());
        if(updated.observe(question)) {
            try { memory.saveProfile(updated.encode()); profile=updated; }
            catch(Exception failed){profileReadable=false;}
        }
    }

    private void learningDialog() {
        stop();
        LinearLayout form=new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18),dp(10),dp(18),dp(10));
        Switch enabled=new Switch(host);
        enabled.setText("Aprender temas das perguntas");
        enabled.setChecked(learningEnabled());
        enabled.setEnabled(profileReadable);
        enabled.setOnCheckedChangeListener((b,on)->learningPrefs.edit().putBoolean("learn_topics",on).apply());
        form.addView(enabled);
        TextView details=new TextView(host);
        details.setText(profileReadable?"Neste aparelho, guardo o tema reconhecido e o número de perguntas. Diga “retomar meus estudos” para revisar o mais frequente.\n\n"+profile.list():"A memória de temas está indisponível.");
        form.addView(details);
        ScrollView scroll=new ScrollView(host);
        scroll.addView(form);
        AlertDialog box=new AlertDialog.Builder(host).setTitle("Aprendizado do Jarvis").setView(scroll)
                .setPositiveButton("Fechar",null).setNeutralButton("Apagar temas",(x,i)->{
                    AlertDialog confirm=new AlertDialog.Builder(host).setTitle("Apagar os temas aprendidos?")
                            .setMessage("Suas lições ensinadas manualmente serão preservadas.")
                            .setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(d,j)->{
                                try { memory.saveProfile("");profile=new JarvisStudyProfile();profileReadable=true;status.setText("Temas apagados."); }
                                catch(Exception e){status.setText("Não foi possível apagar os temas.");}
                            }).create();
                    track(confirm);confirm.show();
                }).create();
        track(box);box.show();
    }

    private boolean localMode() { return JarvisApi.LOCAL.equals(api.provider()); }

    private void refreshMode() {
        boolean local = localMode();
        String name = JarvisApi.providerName(api.provider());
        brainBadge.setText(JarvisApi.isQwen(api.provider()) ? name + " · LOCAL" : local ? "JARVIS · CONVERSA E PESQUISA" : name + " · ONLINE");
        memoryInfo.setVisibility(local ? android.view.View.VISIBLE : android.view.View.GONE);
        memoryInfo.setText(lessons.size() + " memórias ensinadas");
        localActions.setVisibility(local ? android.view.View.VISIBLE : android.view.View.GONE);
        status.setText(JarvisApi.isQwen(api.provider()) ? name + " · baixe o modelo em Cérebro e converse offline." : online() ? "Pergunte por texto ou voz. Você também pode escolher uma fonte." : OFFLINE_MESSAGE);
        input.setHint("Pergunte ou diga “ativar Wi-Fi”…");
        researchButton.setText("Pesquisar");
    }

    private static final String OFFLINE_MESSAGE = "Sem internet. Você pode abrir um aplicativo ou dizer “ativar Wi-Fi” para abrir o ajuste do Android.";
    private boolean online() {
        android.net.ConnectivityManager network = host.getSystemService(android.net.ConnectivityManager.class);
        android.net.NetworkCapabilities caps = network == null ? null : network.getNetworkCapabilities(network.getActiveNetwork());
        return caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private void showCommandGuide(){
        stop();
        showResponse(generation,"",JarvisDeviceIntent.commands(),"Comandos locais do Android",true);
    }

    private void researchDialog(){
        if(closed)return;
        stop();
        LinearLayout form=new LinearLayout(host);form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20),dp(6),dp(20),dp(10));
        TextView desc=new TextView(host);
        desc.setText("A pesquisa envia somente o assunto informado à fonte selecionada. Não envia chaves, contatos, memórias, nem o histórico do Jarvis. Confira as fontes antes de concluir.");
        desc.setTextSize(13);form.addView(desc);
        EditText term=new EditText(host);
        term.setSingleLine(true);
        term.setHint("Assunto da pesquisa");
        term.setFilters(new InputFilter[]{new InputFilter.LengthFilter(180)});
        String current=input.getText().toString().trim();
        if(current.isEmpty())current=lastTopic;
        if(!current.isEmpty())term.setText(JarvisResearchIntent.of(current).topic);
        term.setSaveEnabled(false);
        form.addView(term,new LinearLayout.LayoutParams(-1,-2));
        Spinner sources=new Spinner(host);
        String[] labels={"Wikipédia em português","NASA · astronomia","Crossref · artigos científicos","IBGE · municípios","Wikipédia + Crossref"};
        ArrayAdapter<String> adapter=new ArrayAdapter<>(host,android.R.layout.simple_spinner_dropdown_item,labels);
        sources.setAdapter(adapter);form.addView(sources,new LinearLayout.LayoutParams(-1,dp(48)));
        ScrollView scroll=new ScrollView(host);scroll.addView(form);
        AlertDialog d=new AlertDialog.Builder(host).setTitle("Pesquisa do Jarvis")
                .setView(scroll).setNegativeButton("Fechar",null).setPositiveButton("Consultar fonte",null).create();
        track(d);d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String query=term.getText().toString().trim();
            if(!JarvisResearchIntent.canSend(query)){term.setError("Digite um assunto, sem informações pessoais ou chaves.");return;}
            String[] prefixes={"Wikipédia sobre ","NASA sobre ","artigos científicos sobre ","IBGE sobre ","em várias fontes sobre "};
            JarvisResearchIntent req=JarvisResearchIntent.of(prefixes[sources.getSelectedItemPosition()]+query);
            d.dismiss();
            startResearch(req,query);
        });
    }

    private void startResearch(JarvisResearchIntent req,String original){
        if(closed||busy)return;
        if(!online()){status.setText(OFFLINE_MESSAGE);return;}
        if(!JarvisResearchIntent.canSend(req.topic)){
            showResponse(generation,original,"Use o nome de um assunto de estudo, sem informações pessoais ou credenciais.","Pesquisa · consulta não enviada",true);
            return;
        }
        dialogue.clear();
        lastStudy=null;
        long tick=android.os.SystemClock.elapsedRealtime();
        if(lastLookupAt!=0 && tick-lastLookupAt<1200){
            status.setText("Aguarde um instante antes de pesquisar outra vez.");return;
        }
        lastLookupAt=tick;
        stop();
        busy=true;send.setEnabled(false);answer.setText("");clearResearchLinks();
        sourceLabel.setVisibility(android.view.View.GONE);
        robot.state(2);status.setText("Consultando fonte pública…");

        lastStudy=null;
        final int ticket=generation;
        localWorker.execute(()->{
            try {
                JarvisResearch.Report report=research.search(req);
                host.runOnUiThread(()->{
                    if(closed||generation!=ticket)return;
                    showResponse(ticket,original,report.answer,report.source,true);
                    if(!report.links.isEmpty()){lastTopic=req.topic;previousReport=report;}
                    presentLinks(report.links);
                });
            } catch(Exception unavailable){
                host.runOnUiThread(()->showResponse(ticket,original,
                    "A fonte não respondeu agora. Confira a conexão, tente outro termo ou selecione outra fonte em Pesquisar.",
                    "Pesquisa · indisponível",true));
            }
        });
    }

    private void presentLinks(List<String> links){
        for(int i=0;i<links.size()&&i<4;i++){
            final String address=links.get(i);
            Uri uri=Uri.parse(address);
            String domain=uri.getHost();
            if(!"https".equals(uri.getScheme())||domain==null||
                    !(domain.equals("pt.wikipedia.org")||domain.equals("images.nasa.gov")||domain.equals("doi.org")||domain.equals("servicodados.ibge.gov.br")))continue;
            TextView link=button("Abrir fonte "+(i+1)+"  ·  "+domain,()->{
                if(!closed){
                    try{host.startActivity(new Intent(Intent.ACTION_VIEW,uri));}
                    catch(android.content.ActivityNotFoundException|SecurityException gone){status.setText("Não encontrei um navegador disponível.");}
                }
            });
            researchLinks.addView(link,new LinearLayout.LayoutParams(-1,dp(44)));
        }
        researchLinks.setVisibility(researchLinks.getChildCount()>0?android.view.View.VISIBLE:android.view.View.GONE);
    }

    private void clearResearchLinks(){
        researchLinks.removeAllViews();
        researchLinks.setVisibility(android.view.View.GONE);
    }

    private void executeDeviceCommand(JarvisDeviceIntent request,String question){
        stop();
        if(!host.jarvisCanAct()){
            showResponse(generation,question,"Comando disponível apenas com o aparelho desbloqueado.","Android · local",true);
            return;
        }
        final JarvisDeviceTools.Outcome result;
        try{result=JarvisDeviceTools.evaluate(host,request);}
        catch(RuntimeException failed){
            showResponse(generation,question,"Esta função não está disponível neste aparelho.","Android · local",true);return;
        }
        if(result.choices.size()>1){
            String[] labels=new String[Math.min(result.choices.size(),20)];
            for(int i=0;i<labels.length;i++)labels[i]=result.choices.get(i).label;
            AlertDialog d=new AlertDialog.Builder(host).setTitle("Qual aplicativo abrir?")
                    .setItems(labels,(x,i)->openChosen(result.choices.get(i)))
                    .setNegativeButton("Cancelar",null).create();
            track(d);d.show();
            return;
        }
        if(result.choices.size()==1){openChosen(result.choices.get(0));return;}
        if(result.intent!=null){
            boolean opened=host.jarvisOpenScreen(result.intent,send);
            if(opened){close();return;}
            showResponse(generation,question,"Não foi possível abrir essa tela do Android.","Android · local",true);return;
        }
        showResponse(generation,question,result.text,"Android · local",true);
    }
    private void openChosen(AppCatalog.Entry entry){
        if(closed)return;
        if(host.jarvisOpenApp(entry,send)){close();return;}
        showResponse(generation,input.getText().toString(),"Não foi possível abrir "+entry.label+". Confira se ainda está instalado.","Android · local",true);
    }

    private List<Voice> portugueseVoices() {
        ArrayList<Voice> available = new ArrayList<>();
        if (voice == null) return available;
        try {
            Set<Voice> voices = voice.getVoices();
            if (voices == null) return available;
            for (Voice item : voices) {
                if ("pt".equals(item.getLocale().getLanguage()) && !item.isNetworkConnectionRequired()
                        && (item.getFeatures()==null || !item.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)))
                    available.add(item);
            }
            available.sort(java.util.Comparator.comparing((Voice v) -> !"BR".equals(v.getLocale().getCountry()))
                    .thenComparing(java.util.Comparator.comparingInt(Voice::getQuality).reversed())
                    .thenComparing(Voice::getName));
        } catch (RuntimeException unavailable) { available.clear(); }
        return available;
    }

    private void selectVoice() {
        voiceReady = false;
        if (voice == null) return;
        try {
            List<Voice> available = portugueseVoices();
            if (!available.isEmpty()) {
                Voice selected = available.get(0);
                String preferred = learningPrefs.getString("voice_name", "");
                for (Voice candidate : available) if (candidate.getName().equals(preferred)) selected = candidate;
                voiceReady = voice.setVoice(selected) == TextToSpeech.SUCCESS;
            } else if (!localMode()) {
                voiceReady = voice.setLanguage(PORTUGUESE) >= 0;
            }
            boolean cinematic = learningPrefs.getBoolean("cinematic_voice", true);
            voice.setPitch(cinematic ? .78f : 1f);
            voice.setSpeechRate(cinematic ? .90f : 1f);
        } catch (RuntimeException unavailable) { voiceReady = false; }
    }

    private void voiceDialog() {
        stop();
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20),dp(8),dp(20),dp(8));
        form.addView(button("Ativação por “E aí, Jarvis”",host::showVoiceSetup));
        Switch profile = new Switch(host);
        profile.setText("Jarvis cinematográfico");
        profile.setChecked(learningPrefs.getBoolean("cinematic_voice",true));
        form.addView(profile);
        TextView note = new TextView(host);
        note.setText("Voz sintética em português, com tom mais grave e ritmo calmo. Escolha uma voz do aparelho e ouça a prévia.");
        form.addView(note);
        form.addView(button("Jarvis · Fish Audio",()->{if(keyDialog!=null)keyDialog.dismiss();fishSettings();}));
        List<Voice> available = portugueseVoices();
        ArrayList<String> names = new ArrayList<>();
        names.add("Seleção automática");
        int current=0;
        for (Voice v : available) {
            names.add(v.getLocale().toLanguageTag()+" · "+v.getName());
            if(v.getName().equals(learningPrefs.getString("voice_name",""))) current=names.size()-1;
        }
        Spinner choices = new Spinner(host);
        choices.setAdapter(new ArrayAdapter<String>(host,android.R.layout.simple_spinner_dropdown_item,names));
        choices.setSelection(current);
        form.addView(choices);
        Runnable apply=()->{
            int index=choices.getSelectedItemPosition();
            learningPrefs.edit().putBoolean("cinematic_voice",profile.isChecked())
                    .putString("voice_name",index>0 ? available.get(index-1).getName() : "").apply();
            selectVoice();
        };
        AlertDialog d=new AlertDialog.Builder(host).setTitle("Voz do Jarvis")
                .setView(form).setPositiveButton("Concluir",(x,i)->apply.run())
                .setNeutralButton("Ouvir prévia",null).create();
        track(d);d.show();
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
            apply.run();
            if (!voiceReady || voice.speak("Sistemas prontos. Estou à disposição. Qual será o nosso próximo projeto?",
                    TextToSpeech.QUEUE_FLUSH,null,String.valueOf(generation))==TextToSpeech.ERROR)
                note.setText("A voz está indisponível. Confira se há uma voz em português instalada nas configurações de conversão de texto em voz do Android.");
        });
    }

    /** O texto do modelo local só vai ao Fish Audio se a pessoa deixar esta opção ligada. */
    private boolean fishWithLocal(){return learningPrefs.getBoolean("fish_with_local",true);}

    private void stopFish(){
        fishTicket++;
        if(fishPlayer!=null){fishPlayer.release();fishPlayer=null;}
        if(fishFile!=null){fishFile.delete();fishFile=null;}
    }

    private void fishSettings(){
        stop();
        LinearLayout form=new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20),dp(8),dp(20),dp(8));
        TextView info=new TextView(host);
        info.setText("Voz Jarvis do Fish Audio. Cada resposta do Jarvis (até cerca de 1.400 caracteres, sem links) é enviada automaticamente ao serviço para gerar o áudio; respostas com chaves ou senhas não são enviadas. Usa o modelo gratuito para desenvolvedores; sem troca automática para um modelo pago. Use com autorização do responsável.");
        form.addView(info);
        Switch withLocal=new Switch(host);
        withLocal.setText("Usar também com os modelos locais");
        withLocal.setChecked(fishWithLocal());
        withLocal.setPadding(0,dp(10),0,dp(6));
        form.addView(withLocal);
        TextView localNote=new TextView(host);
        localNote.setText("O modelo local continua gerando a resposta no aparelho. Ligado, só o texto da resposta é enviado ao Fish Audio para virar voz. Desligado, ou sem internet, a voz do Android fala.");
        localNote.setTextSize(12);
        form.addView(localNote);
        EditText key=new EditText(host);
        key.setSingleLine(true);
        key.setSaveEnabled(false);
        key.setImportantForAutofill(EditText.IMPORTANT_FOR_AUTOFILL_NO);
        key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setHint(fish.configured()?"Chave salva (opcional atualizar)":"Chave Fish Audio");
        form.addView(key);
        AlertDialog box=new AlertDialog.Builder(host).setTitle("Jarvis · Fish Audio").setView(form)
                .setNegativeButton("Fechar",null).setNeutralButton("Remover chave",null)
                .setPositiveButton("Salvar e ouvir teste",null).create();
        track(box);box.show();
        box.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            learningPrefs.edit().putBoolean("fish_with_local",withLocal.isChecked()).apply();
            String token=key.getText().toString().trim();
            if(token.isEmpty()&&!fish.configured()){key.setError("Informe a chave autorizada.");return;}
            if(!token.isEmpty()&&(token.length()<8||token.length()>512||token.matches(".*\\s.*"))){key.setError("Confira a chave.");return;}
            try{if(!token.isEmpty())fish.save(token);}
            catch(Exception error){key.setError("Não foi possível guardar a chave.");return;}
            key.getText().clear();
            box.dismiss();
            playFish(FISH_PREVIEW);
        });
        box.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{fish.remove();stopFish();box.dismiss();});
    }

    private void playFish(String content){playFish(content,null);}

    /** Fala a resposta inteira (até 3 trechos) com a voz do Fish Audio, sem botão. */
    private void speakFish(String response,int ticket){
        java.util.List<String> parts=JarvisSpeechText.chunks(response,480,3);
        if(parts.isEmpty())return;
        playFishPart(parts,0,ticket);
    }

    private void playFishPart(java.util.List<String> parts,int index,int ticket){
        if(closed||generation!=ticket||index>=parts.size())return;
        playFish(parts.get(index),index+1<parts.size()?()->playFishPart(parts,index+1,ticket):null);
    }

    private void playFish(String content,Runnable after){
        if(closed||!fish.configured())return;
        if(!online()){status.setText("Fish Audio precisa de internet. A voz do aparelho está disponível quando instalada.");return;}
        if(content.trim().isEmpty()||looksLikeSecret(content)){status.setText("Selecione um texto sem chaves.");return;}
        if(voice!=null)voice.stop();
        stopFish();
        final int ticket=fishTicket;
        robot.state(2);status.setText("Gerando voz Jarvis…");
        audioWorker.execute(()->{
            try{
                byte[] audio=fish.synthesize(content);
                host.runOnUiThread(()->{
                    if(closed||ticket!=fishTicket)return;
                    try{
                        fishFile=java.io.File.createTempFile("jarvis-speech-",".mp3",host.getCacheDir());
                        try(java.io.FileOutputStream out=new java.io.FileOutputStream(fishFile)){out.write(audio);}
                        fishPlayer=new android.media.MediaPlayer();
                        fishPlayer.setDataSource(fishFile.getAbsolutePath());
                        fishPlayer.setOnPreparedListener(player->{
                            if(closed||ticket!=fishTicket)return;
                            robot.state(3);status.setText("Falando · Fish Audio");player.start();
                        });
                        fishPlayer.setOnCompletionListener(player->{
                            stopFish();
                            if(after!=null){after.run();return;}
                            robot.state(0);status.setText("Pronto para a próxima pergunta");
                        });
                        fishPlayer.setOnErrorListener((player,what,extra)->{fishFailed(ticket,content);return true;});
                        fishPlayer.prepareAsync();
                    }catch(Exception e){fishFailed(ticket,content);}
                });
            }catch(Exception error){host.runOnUiThread(()->fishFailed(ticket,content));}
        });
    }

    private void fishFailed(int ticket,String content){
        if(closed||ticket!=fishTicket)return;
        stopFish();robot.state(0);
        status.setText("Fish Audio indisponível. Confira a conexão, a chave e o acesso ao plano gratuito.");
        if(voiceReady)voice.speak(content,TextToSpeech.QUEUE_FLUSH,null,String.valueOf(generation));
    }

    private void configure() {
        stop();
        final String[] selected = {api.provider()};
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(4), dp(20), dp(12));
        RadioGroup choices = new RadioGroup(host);
        choices.setOrientation(RadioGroup.VERTICAL);
        final String[] ids = {JarvisApi.LOCAL, JarvisApi.QWEN, JarvisApi.QWEN_SMALL, JarvisApi.SMOL, JarvisApi.QWEN3, JarvisApi.GPT_OSS, JarvisApi.QWEN_CLOUD, JarvisApi.GEMINI, JarvisApi.OPENAI};
        final int[] viewIds = new int[ids.length];
        for (int i = 0; i < ids.length; i++) {
            RadioButton item = new RadioButton(host);
            viewIds[i] = android.view.View.generateViewId();
            item.setId(viewIds[i]);
            item.setMinHeight(dp(46));
            item.setText(i == 0 ? "Conversa e pesquisa · sem chave" : JarvisApi.isQwen(ids[i]) ? JarvisApi.providerName(ids[i]) + " · local" : JarvisApi.providerName(ids[i])
                    + (JarvisApi.isCloud(ids[i]) ? " · nuvem / pesos abertos" : "")
                    + (api.configured(ids[i]) ? " · chave salva" : " · chave necessária"));
            choices.addView(item);
        }
        form.addView(choices, new LinearLayout.LayoutParams(-1, -2));
        EditText field = new EditText(host);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setSaveEnabled(false);
        field.setImportantForAutofill(EditText.IMPORTANT_FOR_AUTOFILL_NO);
        form.addView(field, new LinearLayout.LayoutParams(-1, -2));
        TextView notice = new TextView(host);
        notice.setTextSize(13);
        notice.setPadding(0, dp(8), 0, 0);
        form.addView(notice, new LinearLayout.LayoutParams(-1, -2));
        JarvisModelDownload modelDownload = new JarvisModelDownload(host, JarvisQwenModel.LARGE);
        JarvisModelDownload smallDownload = new JarvisModelDownload(host, JarvisQwenModel.SMALL);
        JarvisModelDownload smolDownload = new JarvisModelDownload(host, JarvisQwenModel.SMOL);
        JarvisModelDownload qwen3Download = new JarvisModelDownload(host, JarvisQwenModel.QWEN3);
        form.addView(smolDownload, new LinearLayout.LayoutParams(-1, -2));
        form.addView(qwen3Download, new LinearLayout.LayoutParams(-1, -2));
        form.addView(smallDownload, new LinearLayout.LayoutParams(-1, -2));
        form.addView(modelDownload, new LinearLayout.LayoutParams(-1, -2));
        Runnable refresh = () -> {
            String name = JarvisApi.providerName(selected[0]);
            boolean offline = JarvisApi.withoutKey(selected[0]);
            boolean qwen = JarvisApi.isQwen(selected[0]);
            field.getText().clear();
            field.setError(null);
            field.setVisibility(offline ? android.view.View.GONE : android.view.View.VISIBLE);
            field.setHint(api.configured(selected[0]) ? "Nova chave (opcional)" : JarvisApi.isCloud(selected[0]) ? "Token Hugging Face" : "Chave da API " + name);
            smallDownload.setVisibility(JarvisApi.QWEN_SMALL.equals(selected[0]) ? android.view.View.VISIBLE : android.view.View.GONE);
            modelDownload.setVisibility(JarvisApi.QWEN.equals(selected[0]) ? android.view.View.VISIBLE : android.view.View.GONE);
            smolDownload.setVisibility(JarvisApi.SMOL.equals(selected[0]) ? android.view.View.VISIBLE : android.view.View.GONE);
            qwen3Download.setVisibility(JarvisApi.QWEN3.equals(selected[0]) ? android.view.View.VISIBLE : android.view.View.GONE);
            if (qwen) {
                notice.setText("Baixe " + name + " Q4_K_M abaixo. Motor local, sem chave de API ou Termux." + (JarvisApi.SMOL.equals(selected[0]) ? " Modelo experimental, principalmente em inglês." : ""));
                if (JarvisApi.SMOL.equals(selected[0])) smolDownload.refresh();
                else if (JarvisApi.QWEN3.equals(selected[0])) qwen3Download.refresh();
                else if (JarvisApi.QWEN_SMALL.equals(selected[0])) smallDownload.refresh();
                else modelDownload.refresh();
            }
            else if (offline) notice.setText("Oficina guiada para começar a programar em Python ou JavaScript. A pesquisa em sites só começa quando você pede. Para outros pedidos, você pode revisar o texto e continuar no ChatGPT. Sem internet, abra apps e ajustes do Android.");
            else if (JarvisApi.isCloud(selected[0])) notice.setText(name + " · inferência remota, sem download de pesos. O texto e o contexto recente são enviados ao Hugging Face e ao provedor de inferência. A conta e o provedor precisam permitir seu uso. Consulte os limites e não autorize gastos sem o responsável. Os dois modelos compartilham o token criptografado."
                    + (api.configured(selected[0]) ? " Deixe o campo vazio para manter o token salvo." : ""));
            else notice.setText("Opcional: o texto é enviado ao serviço " + name
                    + ". Pode consumir créditos. Use somente se atender aos requisitos de idade e aos termos do serviço."
                    + (api.configured(selected[0]) ? " Deixe a chave em branco para usar a que já está salva." : ""));
        };
        choices.setOnCheckedChangeListener((group, checked) -> {
            for (int i=0;i<ids.length;i++) if (checked==viewIds[i]) selected[0]=ids[i];
            refresh.run();
        });
        for (int i=0;i<ids.length;i++) if (ids[i].equals(selected[0])) choices.check(viewIds[i]);
        refresh.run();
        ScrollView formScroll = new ScrollView(host);
        formScroll.addView(form);
        AlertDialog d = new AlertDialog.Builder(host).setTitle("Cérebro do Jarvis")
                .setView(formScroll).setNegativeButton("Cancelar", null)
                .setNeutralButton("Remover chave", null).setPositiveButton("Ativar", null).create();
        keyDialog = d;
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.setOnDismissListener(v -> { field.getText().clear(); if (keyDialog == d) keyDialog = null; });
        d.show();
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            if (JarvisApi.withoutKey(selected[0]) || !api.configured(selected[0])) {
                notice.setText("Não há chave de API para remover neste modo.");
                return;
            }
            api.remove(selected[0]);
            if (selected[0].equals(api.provider()) || (JarvisApi.isCloud(selected[0]) && JarvisApi.isCloud(api.provider()))) api.setProvider(JarvisApi.LOCAL);
            resetConversation();
            refreshMode();
            d.dismiss();
        });
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            boolean offline = JarvisApi.withoutKey(selected[0]);
            String key = field.getText().toString().trim();
            if (!offline && (!key.isEmpty() || !api.configured(selected[0]))) {
                boolean google = JarvisApi.GEMINI.equals(selected[0]);
                boolean valid = JarvisApi.isCloud(selected[0]) ? JarvisCloudModel.validToken(key) : google ? key.length() >= 20 : key.startsWith("sk-") && key.length() >= 12;
                if (!valid || key.matches(".*\\s.*")) {
                    field.setError("Confira a chave " + JarvisApi.providerName(selected[0]));
                    return;
                }
                try { api.save(selected[0], key); }
                catch (Exception unavailable) { field.setError("Não foi possível guardar a chave neste aparelho."); return; }
            }
            api.setProvider(selected[0]);
            resetConversation();
            refreshMode();
            d.dismiss();
        });
    }

    private void resetConversation() {
        stop();
        history.clear();
        dialogue.clear();
        recentTurns.clear();
        clearResearchLinks();
        brain = new JarvisLocalBrain(lessons);
        lastQuestion = "";
        lastTopic = "";
        previousReport=null;
        lastStudy = null;
        answer.setText("");
        input.setText("");
        sourceLabel.setText("");
        sourceLabel.setVisibility(android.view.View.GONE);
        selectVoice();
    }

    private void teach(JarvisLocalBrain.Lesson editing) {
        if (!localMode() || closed) return;
        stop();
        if (!memoryReadable) {
            status.setText("A memória criptografada está indisponível. Os assuntos locais continuam funcionando.");
            return;
        }
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20),dp(6),dp(20),dp(12));
        TextView desc = new TextView(host);
        desc.setText("Ensine uma pergunta e a resposta correta. A memória fica no aparelho. Não guarde senhas, chaves ou informações pessoais.");
        desc.setTextSize(14);
        form.addView(desc);
        EditText q=new EditText(host);
        q.setHint("Pergunta");
        q.setFilters(new InputFilter[]{new InputFilter.LengthFilter(400)});
        q.setText(editing==null?lastQuestion:editing.question);
        q.setSaveEnabled(false);
        form.addView(q,new LinearLayout.LayoutParams(-1,-2));
        EditText a=new EditText(host);
        a.setHint("Resposta que o Jarvis deve aprender");
        a.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        a.setGravity(Gravity.TOP);
        a.setMinLines(3);
        a.setMaxLines(6);
        a.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1400)});
        a.setSaveEnabled(false);
        if(editing!=null) a.setText(editing.answer);
        form.addView(a,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(host);
        scroll.addView(form);
        AlertDialog d=new AlertDialog.Builder(host).setTitle(editing==null?"Ensinar Jarvis":"Editar memória")
                .setView(scroll).setNegativeButton("Cancelar",null).setPositiveButton("Aprender",null).create();
        keyDialog=d;
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.setOnDismissListener(v->{q.getText().clear();a.getText().clear();if(keyDialog==d)keyDialog=null;});
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String question=q.getText().toString().trim(), response=a.getText().toString().trim();
            String canonical=JarvisLocalBrain.canonical(question);
            if(canonical.isEmpty()){q.setError("Digite uma pergunta válida.");return;}
            if(response.isEmpty()){a.setError("Digite uma resposta.");return;}
            if (looksLikeSecret(question) || looksLikeSecret(response)) { a.setError("Não salve chaves de API na memória."); return; }
            List<JarvisLocalBrain.Lesson> updated=new ArrayList<>(lessons);
            if(editing!=null)updated.remove(editing);
            updated.removeIf(item->JarvisLocalBrain.canonical(item.question).equals(canonical));
            if(updated.size()>=JarvisLocalBrain.MAX_LESSONS){a.setError("Memória cheia. Remova uma pergunta antes de ensinar outra.");return;}
            updated.add(new JarvisLocalBrain.Lesson(question,response));
            if(saveMemory(updated)){
                status.setText("Aprendi! Pergunte novamente para testar.");
                d.dismiss();
            }else a.setError("Não foi possível salvar a memória.");
        });
    }

    private boolean looksLikeSecret(String text) {
        return JarvisCloudModel.containsToken(text) || text.matches("(?s).*(sk-[A-Za-z0-9_-]{18,}|AIza[A-Za-z0-9_-]{25,}|gsk_[A-Za-z0-9_-]{20,}|ghp_[A-Za-z0-9]{20,}).*");
    }

    private boolean saveMemory(List<JarvisLocalBrain.Lesson> updated) {
        try {
            memory.write(updated);
            lessons=new ArrayList<>(updated);
            brain=new JarvisLocalBrain(lessons);
            refreshMode();
            return true;
        } catch (Exception failed) {
            status.setText("Não consegui salvar a memória neste aparelho.");
            return false;
        }
    }

    private void showMemories() {
        if (!localMode() || closed) return;
        stop();
        if (!memoryReadable) {
            status.setText("A memória criptografada está indisponível; nenhum dado foi apagado.");
            return;
        }
        if (lessons.isEmpty()) {
            AlertDialog d = new AlertDialog.Builder(host).setTitle("Memória local")
                    .setMessage("Nenhuma pergunta ensinada ainda. Você pode guardar até "+JarvisLocalBrain.MAX_LESSONS+" perguntas e respostas.")
                    .setNegativeButton("Fechar",null).setPositiveButton("Ensinar",(x,y)->teach(null)).create();
            track(d); d.show(); return;
        }
        List<JarvisLocalBrain.Lesson> snapshot=new ArrayList<>(lessons);
        String[] labels=new String[snapshot.size()];
        for(int i=0;i<labels.length;i++)labels[i]=snapshot.get(i).question;
        AlertDialog d=new AlertDialog.Builder(host).setTitle("Memória local · "+labels.length+"/"+JarvisLocalBrain.MAX_LESSONS)
                .setItems(labels,(x,i)->manageLesson(snapshot.get(i)))
                .setNegativeButton("Fechar",null).setPositiveButton("Ensinar mais",(x,y)->teach(null)).create();
        track(d);d.show();
    }

    private void manageLesson(JarvisLocalBrain.Lesson lesson) {
        AlertDialog d=new AlertDialog.Builder(host).setTitle(lesson.question)
                .setMessage(lesson.answer).setNegativeButton("Voltar",(x,y)->showMemories())
                .setNeutralButton("Excluir",(x,y)->confirmDelete(lesson))
                .setPositiveButton("Editar",(x,y)->teach(lesson)).create();
        track(d);d.show();
    }

    private void confirmDelete(JarvisLocalBrain.Lesson lesson) {
        AlertDialog d=new AlertDialog.Builder(host).setTitle("Excluir memória?")
                .setMessage("A resposta que você ensinou será removida deste aparelho.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Excluir",(x,y)->{
                    List<JarvisLocalBrain.Lesson> updated=new ArrayList<>(lessons);
                    updated.remove(lesson);
                    if(saveMemory(updated))status.setText("Memória excluída.");
                }).create();
        track(d);d.show();
    }

    private void track(AlertDialog d) {
        keyDialog=d;
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.getWindow().setBackgroundDrawable(AuraPalette.solid(host, 0xf2202734, 28));
        d.setOnDismissListener(v->{if(keyDialog==d)keyDialog=null;});
    }

    private void microphone() {
        if (busy) return;
        if (listening) {
            recognition.stopListening();
            return;
        }
        if (host.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            host.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MICROPHONE);
            return;
        }
        permission(true);
    }

    void permission(boolean granted) {
        if (closed) return;
        if (!granted) {
            status.setText("Microfone desativado. Você ainda pode digitar.");
            return;
        }
        boolean local = android.os.Build.VERSION.SDK_INT >= 31
                && SpeechRecognizer.isOnDeviceRecognitionAvailable(host);
        if (!online() && !local) {
            status.setText("Reconhecimento de voz offline indisponível. Digite para continuar sem internet.");
            return;
        }
        if (!local && !SpeechRecognizer.isRecognitionAvailable(host)) {
            status.setText("Reconhecimento indisponível. Digite sua pergunta.");
            return;
        }
        stop();
        try {
            recognition = local ? SpeechRecognizer.createOnDeviceSpeechRecognizer(host)
                    : SpeechRecognizer.createSpeechRecognizer(host);
            int ticket = generation;
            recognition.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle info) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rms) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {
                    if (ticket == generation) status.setText("Transcrevendo…");
                }
                @Override public void onError(int error) {
                    if (ticket != generation) return;
                    stop();
                    status.setText("Não consegui transcrever. Tente de novo ou digite.");
                }
                @Override public void onResults(Bundle info) {
                    if (ticket != generation) return;
                    ArrayList<String> results = info.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    stop();
                    if (results == null || results.isEmpty()) {
                        status.setText("Não reconheci a fala. Tente de novo ou digite.");
                        return;
                    }
                    input.setText(results.get(0));
                    submit();
                }
                @Override public void onPartialResults(Bundle info) {}
                @Override public void onEvent(int type, Bundle info) {}
            });
            Intent request = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR");
            recognition.startListening(request);
            listening = true;
            robot.state(1);
            mic.setText("Parar");
            status.setText(local ? "Ouvindo no aparelho…" : "Ouvindo pelo serviço de voz do Android…");
        } catch (RuntimeException unavailable) {
            stop();
            status.setText("Não foi possível iniciar o microfone. Você pode digitar.");
        }
    }

    private void submit() {
        String question = input.getText().toString().trim();
        if (question.isEmpty() || busy) return;
        JarvisDeviceIntent command=JarvisDeviceIntent.read(question);
        if(!online() && !JarvisApi.isQwen(api.provider()) && (command==null || !command.availableOffline())){
            stop(); clearResearchLinks(); answer.setText(""); sourceLabel.setVisibility(android.view.View.GONE); status.setText(OFFLINE_MESSAGE);return;
        }
        if(command!=null){
            executeDeviceCommand(command,question);
            return;
        }
        JarvisResearchIntent requested=JarvisResearchIntent.explicit(question);
        if(requested!=null){
            startResearch(requested,question);return;
        }
        String follow=JarvisLocalBrain.normalize(question);
        if(follow.matches("resuma|resuma isso|resuma o resultado|resuma a pesquisa|faca um resumo") && previousReport!=null){
            String excerpt=previousReport.answer.replaceAll("https?://[^\\s]+","").trim();
            int entry=excerpt.indexOf("[1]");
            if(entry>=0)excerpt=excerpt.substring(entry+3).trim();
            int next=excerpt.indexOf("[2]");
            if(next>=0)excerpt=excerpt.substring(0,next).trim();
            int credit=excerpt.indexOf("Trechos adaptados");
            if(credit>=0)excerpt=excerpt.substring(0,credit).trim();
            String[] sentences=excerpt.split("(?<=[.!?])\\s+",3);
            String summary=sentences[0]+(sentences.length>1?" "+sentences[1]:"");
            showResponse(generation,question,summary,previousReport.source+" · trecho do primeiro resultado",true);
            presentLinks(previousReport.links);return;
        }
        if(follow.matches("e (?:na|no) (?:nasa|wikipedia|ibge|crossref)")){
            if(lastTopic.isEmpty()){status.setText("Qual assunto você quer pesquisar nessa fonte?");return;}
            startResearch(JarvisResearchIntent.of(follow.substring(2)+" sobre "+lastTopic),question);return;
        }
        final String provider = api.provider();
        final boolean offline = JarvisApi.LOCAL.equals(provider);
        if (!api.configured(provider)) {
            status.setText("Selecione Conversa e pesquisa em Cérebro para continuar sem chave.");
            return;
        }
        stop();
        if (looksLikeSecret(question)) {
            status.setText("Não cole senhas ou chaves de API em perguntas.");
            return;
        }
        previousReport=null;
        if(follow.matches("retomar meus estudos|continuar meus estudos|o que (?:eu )?(?:mais pergunto|mais estudei)|revisar meus estudos")){
            String reply=learningEnabled()?profile.review():"O aprendizado está pausado ou indisponível. Confira em Aprender.";
            if(learningEnabled() && !profile.favorite().isEmpty())lastStudy=JarvisLearningCatalog.lookup(profile.favorite());
            showResponse(generation,question,reply,"Aprendizado neste aparelho",true);
            return;
        }
        recordStudyQuestion(question);
        if (offline) {
            String guided=dialogue.reply(question);
            if (guided!=null) {
                lastStudy=null;
                showResponse(generation,question,guided,"Jarvis · conversa guiada",true);
                return;
            }
            if (lastStudy!=null && JarvisLearningCatalog.isFollowup(question) && !lastStudy.example.isEmpty()) {
                showResponse(generation,question,lastStudy.example,"Jarvis · exemplo de estudo",true);
                return;
            }
        }
        lastStudy=null;
        busy = true;
        send.setEnabled(false);
        answer.setText("");
        clearResearchLinks();
        sourceLabel.setVisibility(android.view.View.GONE);
        robot.state(2);
        status.setText(offline ? "Preparando a resposta…" : "Pensando com " + JarvisApi.providerName(provider) + "…");
        lastQuestion = offline ? question : "";

        int ticket = generation;
        final JarvisLocalBrain localBrain = brain;
        ArrayList<JSONObject> context = new ArrayList<>(history);
        (offline ? localWorker : worker).execute(() -> {
            try {
                if (offline) {
                    JarvisLocalBrain.Result result=localBrain.reply(JarvisSpokenMath.translate(question));
                    boolean utility=result.source.startsWith("Calculadora") || result.source.startsWith("Memória ensinada")
                            || result.source.startsWith("Resumo extrativo") || result.source.startsWith("Ferramenta") || result.source.startsWith("Relógio");
                    host.runOnUiThread(()->{
                        if(closed||generation!=ticket)return;
                        if(!online()){stop();status.setText(OFFLINE_MESSAGE);return;}
                        if(utility){showResponse(ticket,question,result.text,result.source,true);return;}
                        JarvisLocalBrain.Result direct=JarvisAnswer.choose(question,result);
                        if(direct!=null){
                            lastStudy=direct;
                            showResponse(ticket,question,direct.text,direct.source,true);
                            return;
                        }
                        offerOpenConversation(question);
                    });
                    return;
                }
                JSONArray conversation = new JSONArray().put(message("system",
                        "Você é o Jarvis do AURA OS. Responda em português brasileiro, com clareza. Interprete o objetivo antes de responder. Um convite como “vamos programar” inicia uma colaboração: pergunte o que a pessoa quer criar e use as escolhas anteriores. Quando o pedido já estiver claro, entregue o código ou a resposta diretamente. Use o contexto para entender perguntas de continuação, explique com um exemplo quando útil e peça o detalhe que falta em perguntas ambíguas. Se faltar informação, responda a parte que puder, identifique a dúvida concreta e peça só o dado necessário. Diferencie uma hipótese de um fato confirmado. Quando houver mais de uma interpretação plausível, diga qual usou. Não invente fontes nem diga que executou comandos no celular. Este assistente pode ser usado por adolescentes: mantenha as respostas apropriadas para a idade e seguras."));
                int first = JarvisApi.isQwen(provider) ? Math.max(0, context.size()-4) : JarvisApi.isCloud(provider) ? Math.max(0, context.size()-JarvisCloudModel.HISTORY_MESSAGES) : 0;
                for (int i = first; i < context.size(); i++) conversation.put(context.get(i));
                conversation.put(message("user", question));
                String response = api.reply(provider, conversation);
                host.runOnUiThread(() -> showResponse(ticket, question, response, "Resposta de " + JarvisApi.providerName(provider), false));
            } catch (Exception failure) {
                host.runOnUiThread(() -> {
                    if (closed || generation != ticket) return;
                    stop();
                    status.setText(offline ? "Não consegui processar a pergunta. Tente reformular."
                            : failure instanceof JarvisApi.ApiError ? failure.getMessage()
                            : "Não consegui conectar. Confira a internet e a chave da API.");
                });
            }
        });
    }

    private void showResponse(int ticket, String question, String response, String source, boolean offline) {
        if (closed || generation != ticket) return;
        if(offline && !source.equals("Trecho fornecido por você") && !source.equals("Aprendizado neste aparelho") && !source.equals("Jarvis · conversa livre") && !source.startsWith("Android") && !source.startsWith("Memória ensinada")) rememberTurn(question,response);
        if (!offline) try {
            history.add(message("user", question));
            history.add(message("assistant", response));
            while (history.size() > 16) {
                history.remove(0);
                history.remove(0);
            }
        } catch (org.json.JSONException ignored) {}
        busy = false;
        send.setEnabled(true);
        robot.state(0);
        clearResearchLinks();
        answer.setText(response);
        sourceLabel.setText(source);
        sourceLabel.setVisibility(android.view.View.VISIBLE);
        if (question.equals(input.getText().toString().trim())) input.setText("");
        status.setText(voiceReady ? "Resposta pronta" : offline ? "Resposta pronta • voz offline indisponível" : "Resposta pronta. Voz em português indisponível.");
        if(fish.configured()&&online()&&!looksLikeSecret(response)&&(!JarvisApi.isQwen(api.provider())||fishWithLocal()))speakFish(response,ticket);
        else if (voiceReady) voice.speak(response, TextToSpeech.QUEUE_FLUSH, null, String.valueOf(ticket));
    }

    private static JSONObject message(String role, String text) throws org.json.JSONException {
        return new JSONObject().put("role", role).put("content", text);
    }

    private TextView text(String label, int size) {
        TextView view = new TextView(host);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(AuraPalette.INK);
        return view;
    }

    private TextView button(String label, Runnable action) {
        TextView view = text(label, 14);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(46));
        view.setPadding(dp(12), 0, dp(12), 0);
        view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        view.setBackground(PanelMaterial.action(host,22));
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
        return view;
    }

    /** Cápsula pequena para o cabeçalho, no estilo dos botões do iOS. */
    private TextView chip(String label, Runnable action) {
        TextView view = text(label, 13);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(48));
        view.setPadding(dp(13), 0, dp(13), 0);
        view.setTextColor(0xffd7ebff);
        view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        view.setBackground(PanelMaterial.action(host,24));
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
        return view;
    }

    private LinearLayout.LayoutParams chipParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(48));
        params.leftMargin = dp(6);
        return params;
    }

    /** Botões lado a lado com espaço entre eles. */
    private LinearLayout.LayoutParams gap(int heightDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(heightDp), 1);
        params.setMargins(dp(3), dp(4), dp(3), dp(2));
        return params;
    }

    private int dp(int value) { return Math.round(host.getResources().getDisplayMetrics().density * value); }
}
