package com.aurora.launcher;
public final class SpectrumTest {
    static int n;
    static void check(boolean ok){if(!ok)throw new AssertionError("Spectrum "+n);n++;}
    static void expect(String input,String expected){check(expected.equals(SpotlightMath.answer(input)));}
    public static void main(String[] args){
        check(SpectrumRoles.builtin("builtin:classic16"));check(SpectrumRoles.builtin("builtin:crystal27"));
        check(!SpectrumRoles.builtin("builtin:unknown"));check(!SpectrumRoles.builtin(""));
        check("camera".equals(SpectrumRoles.role("com.sec.android.app.camera")));
        check("files".equals(SpectrumRoles.role("com.sec.android.app.myfiles")));
        check("message".equals(SpectrumRoles.role("com.google.android.apps.messaging")));
        check(SpectrumRoles.role("com.example.camera")==null);
        check(SpectrumRoles.role("com.whatsapp")==null);check(SpectrumRoles.role("com.android.settings.fake")==null);
        check(SpectrumRoles.count()>=50);
        expect("2 + 3 * 4","14");
        expect("(2+3)*4","20");
        expect("5 × (1+2)","15");
        expect("2,5 + 0,5","3");
        expect("200 * 15%","30");
        expect("2* -3","-6");
        expect("12 / 0","Divisão por zero");
        expect("2 km em m","2.000 m");
        expect("1000 mg em g","1 g");
        expect("2 h em min","120 min");
        expect("1 gb em mb","1.000 mb");
        expect("2 l em ml","2.000 ml");
        expect("0 °c em °f","32 °f");
        expect("212 °f em °c","100 °c");
        expect("1 °c em °c","1 °c");
        check(SpotlightMath.answer("com câmera")==null);
        check(SpotlightMath.answer("10")==null);
        check(SpotlightMath.answer("1 +")==null);
        check(SpotlightMath.answer("2 km em kg")==null);
        check(SpotlightMath.answer("1 + (2") == null);
        for(int i=0;i<1000;i++){
            int a=i%13,b=i%17,c=i%19;
            expect("("+a+"+"+b+")*"+c,new java.text.DecimalFormat("0").format((a+b)*c));
        }
        System.out.println(n+" verificações do catálogo e cálculo local aprovadas. "+SpectrumRoles.count()+" pacotes mapeados.");
    }
}
