package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.CalendarContract;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class HomeWidgets {
    private static final int INK = AuraPalette.INK;
    private static final int MUTED = AuraPalette.MUTED;
    private static final int COPPER = AuraPalette.ACCENT;
    private static final int MATERIAL = 0xff344657;
    private static final String NOTE = "homeQuickNote";
    private static final Locale PT = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM 'de' uuuu", PT);
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' uuuu", PT);

    private HomeWidgets() {}

    static View calendar(Activity activity, int glassStrength) {
        return new MonthGrid(activity, glassStrength,false);
    }

    static View week(Activity activity,int strength){
        return new MonthGrid(activity,strength,true);
    }

    static View note(Activity activity, SharedPreferences prefs, int glassStrength, Runnable changed) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(activity, 15), dp(activity, 12), dp(activity, 15), dp(activity, 13));
        card.setBackground(Glass.button(activity, 22, MATERIAL, glassStrength));
        card.setFocusable(true);
        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(text(activity, "Nota rápida", 16, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(text(activity, "Editar", 13, COPPER, true));
        card.addView(header);
        String saved = prefs.getString(NOTE, "");
        TextView body = text(activity, saved.isEmpty() ? "Toque para escrever" : saved, 14, MUTED, false);
        body.setMaxLines(3);
        body.setEllipsize(TextUtils.TruncateAt.END);
        body.setPadding(0, dp(activity, 5), 0, 0);
        card.addView(body);
        card.setOnClickListener(v -> editNote(activity, prefs, changed));
        return card;
    }

    private static void editNote(Activity activity, SharedPreferences prefs, Runnable changed) {
        EditText field = new EditText(activity);
        field.setHint("Escreva uma nota");
        field.setContentDescription("Texto da nota rápida");
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setGravity(Gravity.TOP | Gravity.START);
        field.setMinLines(3);
        field.setMaxLines(7);
        field.setText(prefs.getString(NOTE, ""));
        field.setSelection(field.length());
        LinearLayout inset = new LinearLayout(activity);
        inset.setPadding(dp(activity, 22), dp(activity, 5), dp(activity, 22), 0);
        inset.addView(field, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(activity).setTitle("Nota rápida").setView(inset)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (dialog, which) -> {
                    String value = field.getText().toString().trim();
                    prefs.edit().putString(NOTE, value).apply();
                    changed.run();
                }).show();
    }

    private static final class MonthGrid extends LinearLayout {
        private final Activity activity;
        private LocalDate displayed;
        private final BroadcastReceiver dateChange = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                updateIfNeeded();
            }
        };

        private final boolean weekOnly;
        MonthGrid(Activity activity, int strength, boolean weekOnly) {
            super(activity);
            this.activity = activity;
            this.weekOnly = weekOnly;
            setOrientation(VERTICAL);
            setPadding(dp(activity, 12), dp(activity, 11), dp(activity, 12), dp(activity, 9));
            setBackground(Glass.surface(activity, 22, MATERIAL, strength));
            updateIfNeeded();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            IntentFilter filter = new IntentFilter(Intent.ACTION_DATE_CHANGED);
            filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            filter.addAction(Intent.ACTION_TIME_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) {
                activity.registerReceiver(dateChange, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                activity.registerReceiver(dateChange, filter);
            }
            updateIfNeeded();
        }

        @Override protected void onDetachedFromWindow() {
            activity.unregisterReceiver(dateChange);
            super.onDetachedFromWindow();
        }

        private void updateIfNeeded() {
            LocalDate today = LocalDate.now();
            if (today.equals(displayed)) return;
            displayed = today;
            removeAllViews();
            String name = today.format(MONTH);
            String monthTitle = Character.toUpperCase(name.charAt(0)) + name.substring(1);
            if (weekOnly) {
                // Semana: o número do dia é o destaque; o dia da semana vem pequeno, em cor de acento.
                LinearLayout header = new LinearLayout(activity);
                header.setGravity(Gravity.CENTER_VERTICAL);
                TextView number = text(activity, Integer.toString(today.getDayOfMonth()), 38, INK, true);
                number.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
                number.setIncludeFontPadding(false);
                header.addView(number, new LinearLayout.LayoutParams(-2, -2));
                LinearLayout words = new LinearLayout(activity);
                words.setOrientation(VERTICAL);
                words.setPadding(dp(activity, 12), 0, 0, 0);
                String weekday = today.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, PT);
                TextView weekdayView = text(activity, weekday.toUpperCase(PT), 13, 0xffff9f9a, true);
                weekdayView.setLetterSpacing(.08f);
                words.addView(weekdayView);
                words.addView(text(activity, monthTitle, 14, MUTED, false));
                header.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
                header.setContentDescription(today.format(FULL_DATE));
                addView(header);
            } else {
                TextView title = text(activity, monthTitle, 17, INK, true);
                title.setPadding(dp(activity, 3), 0, 0, dp(activity, 3));
                if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
                addView(title);
            }

            LinearLayout headings = new LinearLayout(activity);
            String[] days = {"Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"};
            for (String nameOfDay : days) {
                TextView label = text(activity, nameOfDay, 12, MUTED, true);
                label.setGravity(Gravity.CENTER);
                label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                headings.addView(label, equalCell(weekOnly ? 20 : 25));
            }
            addView(headings);

            LocalDate first = today.withDayOfMonth(1);
            int firstColumn = first.getDayOfWeek().getValue() % 7;
            int monthLength = today.lengthOfMonth();
            int occupied = firstColumn + monthLength;
            int weekStart=(firstColumn+today.getDayOfMonth()-1)/7*7;
            for (int start = weekOnly?weekStart:0; start < (weekOnly?weekStart+7:occupied); start += 7) {
                LinearLayout week = new LinearLayout(activity);
                for (int column = 0; column < 7; column++) {
                    int day = start + column - firstColumn + 1;
                    View cell = day < 1 || day > monthLength ? new View(activity)
                            : dayButton(first.withDayOfMonth(day), today.getDayOfMonth() == day);
                    week.addView(cell, equalCell(weekOnly ? 30 : 35));
                }
                addView(week);
            }
        }

        private View dayButton(LocalDate date, boolean current) {
            TextView day = text(activity, Integer.toString(date.getDayOfMonth()), 14, current ? 0xff301e20 : INK, current);
            day.setGravity(Gravity.CENTER);
            day.setContentDescription((current ? "Hoje, " : "") + date.format(FULL_DATE) + ". Abrir na agenda");
            day.setFocusable(true);
            if (current) {
                GradientDrawable active = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0xffffe3cc, COPPER});
                active.setCornerRadius(dp(activity, 18));
                day.setBackground(active);
            } else {
                android.util.TypedValue value = new android.util.TypedValue();
                if (activity.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, value, true)) {
                    day.setBackgroundResource(value.resourceId);
                }
            }
            day.setOnClickListener(v -> openDay(date));
            return day;
        }

        private void openDay(LocalDate date) {
            long timestamp = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            Uri moment = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
                    .appendPath(Long.toString(timestamp)).build();
            try {
                activity.startActivity(new Intent(Intent.ACTION_VIEW, moment).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                Toast.makeText(activity, "Nenhum app de agenda disponível para abrir essa data.",
                        Toast.LENGTH_SHORT).show();
            }
        }

        private LinearLayout.LayoutParams equalCell(int heightDp) {
            return new LinearLayout.LayoutParams(0, dp(activity, heightDp), 1);
        }
    }

    private static TextView text(Activity activity, String value, int size, int color, boolean medium) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return view;
    }

    private static int dp(Activity activity, int value) {
        return Math.round(activity.getResources().getDisplayMetrics().density * value);
    }
}
