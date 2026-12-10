package com.aurora.launcher;
import java.util.Collections;
public class JarvisSimulation {
    public static void main(String[] args) {
        String[][] cases={
            {"Vamos programar","Python ou JavaScript"}, {"Python","quiz ou um contador"},
            {"contador","range("},{"explique","última volta"},
            {"O que é crase?","preposição"},{"Mal ou mau?","contrário de bom"},
            {"Mas ou mais?","oposição"},{"Concordância verbal","núcleo do sujeito"},
            {"O que é um buraco negro?","horizonte de eventos"},{"O que é tabela periódica?","elementos"},
            {"Pesquise na NASA sobre Marte","PESQUISA"},{"Crie uma história sobre crase","PEDIR APOIO"},
            {"O que é fotossíntese?","energia luminosa"},{"Calcule 8 vezes 7","56"}};
        for(int mode=0;mode<3;mode++){
            JarvisDialogue dialogue=new JarvisDialogue();
            JarvisLocalBrain brain=new JarvisLocalBrain(Collections.emptyList());
            int score=0;
            for(String[] c:cases){
                String q=c[0],answer;
                if(JarvisResearchIntent.explicit(q)!=null||mode==0)answer="PESQUISA";
                else if((answer=dialogue.reply(q))==null){
                    JarvisLocalBrain.Result r=brain.reply(JarvisSpokenMath.translate(q));
                    if(r.source.startsWith("Calculadora"))answer=r.text;
                    else if(mode==1 && JarvisDialogue.factual(q))answer="PESQUISA";
                    else{
                        JarvisLocalBrain.Result selected=mode==2?JarvisAnswer.choose(q,r):null;
                        answer=selected==null?"PEDIR APOIO":selected.text;
                    }
                }
                if(answer.contains(c[1]))score++;
                else System.out.println("  Falha: "+q);
            }
            System.out.println(new String[]{"Busca por padrão","Guia com busca factual","Guia com resposta direta"}[mode]+": "+score+"/"+cases.length);
        }
    }
}
