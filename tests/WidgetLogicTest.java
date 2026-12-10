package com.aurora.launcher;

public class WidgetLogicTest {
    static void eq(Object a,Object b){if(!java.util.Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
    public static void main(String[] x){
        // bateria: cor e texto por estado
        eq(BatteryState.color(80,true),0xff71d7ab);
        eq(BatteryState.color(10,false),0xffee877f);
        eq(BatteryState.color(25,false),0xffffc266);
        eq(BatteryState.color(60,false),0xfff2f6ff);
        eq(BatteryState.text(100,true,true),"Carga completa");
        eq(BatteryState.text(50,true,false),"Carregando");
        eq(BatteryState.text(10,false,false),"Bateria baixa");
        eq(BatteryState.text(50,false,false),"Em uso");
        // pilha: sentido e decisão de concluir ou reverter
        eq(StackMath.direction(-10),1);
        eq(StackMath.direction(10),-1);
        eq(StackMath.direction(0),0);
        eq(StackMath.commit(-20,100,0,500),false);       // pouco arraste: reverte
        eq(StackMath.commit(-40,100,0,500),true);        // passou de um terço: conclui
        eq(StackMath.commit(-10,100,-900,500),true);     // gesto rápido no mesmo sentido
        eq(StackMath.commit(-10,100,900,500),false);     // rápido no sentido oposto: reverte
        eq(StackMath.commit(0,100,-900,500),false);      // sem arraste
        // o cartão que entra chega a 0 quando o dedo percorre a altura toda
        eq(StackMath.incomingTranslation(-100,100),0f);
        eq(StackMath.incomingTranslation(-50,100),50f);
        eq(StackMath.incomingTranslation(50,100),-50f);
        // voltar com o dedo antes de soltar leva o cartão de volta ao ponto inicial
        eq(StackMath.incomingTranslation(-1,100),99f);
        System.out.println("WidgetLogicTest ok");
    }
}
