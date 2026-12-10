package com.aurora.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;

final class EditSheet {
    private final Activity host;
    private final PanelMotion dialog;
    private final LinearLayout list;
    private final ScrollView scroll;

    EditSheet(Activity host, String title) {
        this(host, title, null, PanelMotion.reduced(host));
    }

    EditSheet(Activity host, String title, View anchor, boolean reducedMotion) {
        this.host = host;
        dialog = new PanelMotion(host);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        scroll = new ScrollView(host);
        scroll.setBackground(PanelMaterial.surface(host,32));
        scroll.setClipToOutline(true);
        list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16),0,dp(16),dp(18));
        scroll.addView(list);
        View grip = PanelMotion.grip(host, 0xffa9c2d8);
        list.addView(grip, new LinearLayout.LayoutParams(-1, dp(32)));
        TextView heading = label(title,24,0xfff6f8ff);
        heading.setPadding(dp(7),0,0,dp(9));
        list.addView(heading);
        heading.setLetterSpacing(-.025f);
        dialog.setContentView(scroll);
        dialog.setMotion(scroll, anchor, list, grip, reducedMotion, true);
    }
    EditSheet item(String icon, String title, Runnable click) {
        LinearLayout row = new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14),dp(4),dp(12),dp(4));
        row.setBackground(PanelMaterial.action(host,14));
        row.addView(new Glyph(host,icon,0xff9ddcff),new LinearLayout.LayoutParams(dp(28),dp(28)));
        TextView name = label(title,16,0xfff1f7ff);
        name.setPadding(dp(13),0,0,0);
        row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        row.setMinimumHeight(dp(54));
        row.setContentDescription(title);
        row.setFocusable(true);
        row.setOnClickListener(v -> dialog.dismissAfter(click));
        Press.apply(row);
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,-2);
        size.topMargin=dp(2);
        list.addView(row,size);
        return this;
    }
    void show() {
        Window window = dialog.getWindow();
        if(window==null)return;
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        int width=Math.min(host.getResources().getDisplayMetrics().widthPixels-dp(16),dp(520));
        int limit=(int)(host.getResources().getDisplayMetrics().heightPixels*.86f);
        scroll.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(limit,View.MeasureSpec.AT_MOST));
        window.setLayout(width,scroll.getMeasuredHeight());
        dialog.show();
    }
    private TextView label(String value,float size,int color) {
        TextView text = new TextView(host);
        text.setText(value);AuraTypography.apply(text,size,true);text.setTextColor(color);
        return text;
    }
    private int dp(int v){ return Math.round(v*host.getResources().getDisplayMetrics().density); }
}
