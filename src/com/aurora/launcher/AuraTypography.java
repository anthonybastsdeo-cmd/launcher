package com.aurora.launcher;

import android.graphics.Typeface;
import android.widget.TextView;

/** Typography uses the installed Android font and consistent semantic roles. */
final class AuraTypography {
    private AuraTypography(){}
    static void apply(TextView view,float size,boolean emphasis){
        view.setTextSize(size);
        view.setTypeface(Typeface.create(emphasis?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        view.setLetterSpacing(size>=28?-.025f:size>=20?-.014f:size<=12?.012f:0f);
        view.setLineSpacing(0,size>=24?1.04f:1.13f);
    }
    static void title(TextView view,float size){
        apply(view,size,true);
        if(size>=30)view.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
    }
}
