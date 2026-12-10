package com.aurora.launcher;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
/** Bounded local expression parser and unit conversion; no eval or network. */
final class SpotlightMath {
    private static final Pattern UNIT=Pattern.compile("^(-?[0-9]+(?:[.,][0-9]+)?)\\s*([a-z°]+)\\s+(?:em|para)\\s+([a-z°]+)$");
    private static final Pattern EXPR=Pattern.compile("[0-9.,+\\-*/()×÷%\\s]+");
    static String answer(String raw){
        if(raw==null||raw.length()>160)return null;
        String q=raw.toLowerCase(Locale.ROOT).trim();
        Matcher unit=UNIT.matcher(q);
        if(unit.matches())try{
            double n=Double.parseDouble(unit.group(1).replace(',','.'));
            String from=unit.group(2),to=unit.group(3);Double a=factor(from),b=factor(to);double out;
            if(from.equals("°c")&&to.equals("°f"))out=n*1.8+32;
            else if(from.equals("°f")&&to.equals("°c"))out=(n-32)/1.8;
            else if(group(from)!=0&&group(from)==group(to)&&a!=null&&b!=null)out=n*a/b;
            else return null;
            return formatted(out,to);
        }catch(RuntimeException invalid){return null;}
        if(!EXPR.matcher(q).matches()||!q.matches(".*[+\\-*/×÷%()].*"))return null;
        try{
            Parser parser=new Parser(q.replace(',','.').replace('×','*').replace('÷','/'));
            double n=parser.sum(0);parser.space();
            if(parser.pos!=parser.s.length()||!parser.operated)return null;
            return formatted(n,"");
        }catch(ArithmeticException invalid){return "Divisão por zero";}
        catch(RuntimeException invalid){return null;}
    }
    private static String formatted(double n,String suffix){
        if(!Double.isFinite(n)||Math.abs(n)>1e15)return "Resultado fora do limite";
        NumberFormat f=NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR"));f.setMaximumFractionDigits(8);
        return f.format(n)+(suffix.isEmpty()?"":" "+suffix);
    }
    private static int group(String s){
        switch(s){case "mm":case "cm":case "m":case "km":return 1;case "mg":case "g":case "kg":return 2;
            case "s":case "min":case "h":case "dia":case "dias":return 3;
            case "b":case "kb":case "mb":case "gb":case "tb":return 4;
            case "ml":case "l":return 5;case "°c":case "°f":return 6;default:return 0;}
    }
    private static Double factor(String s){
        switch(s){case "mm":case "mg":case "ml":return .001;case "cm":return .01;case "km":case "kg":case "kb":return 1000d;
            case "min":return 60d;case "h":return 3600d;case "dia":case "dias":return 86400d;
            case "mb":return 1e6;case "gb":return 1e9;case "tb":return 1e12;
            case "m":case "g":case "s":case "b":case "l":case "°c":case "°f":return 1d;default:return null;}
    }
    private static final class Parser{
        final String s;int pos;boolean operated;
        Parser(String s){this.s=s;}
        void space(){while(pos<s.length()&&Character.isWhitespace(s.charAt(pos)))pos++;}
        boolean eat(char c){space();if(pos<s.length()&&s.charAt(pos)==c){pos++;return true;}return false;}
        void bound(int depth){if(depth>20)throw new IllegalArgumentException();}
        double sum(int depth){bound(depth);double n=product(depth);
            while(true){if(eat('+')){operated=true;n+=product(depth);}else if(eat('-')){operated=true;n-=product(depth);}else return n;}}
        double product(int depth){bound(depth);double n=term(depth);
            while(true){if(eat('*')){operated=true;n*=term(depth);}else if(eat('/')){operated=true;double d=term(depth);if(d==0)throw new ArithmeticException();n/=d;}else return n;}}
        double term(int depth){bound(depth);if(eat('+'))return term(depth+1);if(eat('-'))return -term(depth+1);
            double n;
            if(eat('(')){n=sum(depth+1);if(!eat(')'))throw new IllegalArgumentException();}
            else{space();int start=pos;while(pos<s.length()&&(Character.isDigit(s.charAt(pos))||s.charAt(pos)=='.'))pos++;
                if(start==pos)throw new IllegalArgumentException();n=Double.parseDouble(s.substring(start,pos));}
            if(eat('%')){operated=true;n/=100;}
            return n;}
    }
}
