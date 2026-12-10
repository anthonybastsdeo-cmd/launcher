package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class DockApps {
    private static final String[] DEFAULT_NAMES = {"Telefone", "Mensagens", "Câmera", "Navegador"};

    private final Activity activity;
    private final SharedPreferences preferences;

    DockApps(Activity activity, SharedPreferences preferences) {
        this.activity = activity;
        this.preferences = preferences;
    }

    AppCatalog.Entry resolve(int slot, List<AppCatalog.Entry> all) {
        if (!validSlot(slot) || all == null) {
            return null;
        }
        String choice = preferences.getString(key(slot), null);
        if (choice != null) {
            for (AppCatalog.Entry entry : all) {
                if (choice.equals(entry.component.flattenToString())) {
                    return entry;
                }
            }
        }
        return null;
    }

    void pin(AppCatalog.Entry entry, Runnable changed) {
        new AlertDialog.Builder(activity).setTitle("Fixar no Dock")
                .setItems(new String[]{"Posição 1", "Posição 2", "Posição 3", "Posição 4"}, (d, slot) -> {
                    preferences.edit().putString(key(slot), entry.component.flattenToString()).apply();
                    changed.run();
                }).show();
    }

    void edit(int slot, List<AppCatalog.Entry> all, Runnable changed) {
        if (!validSlot(slot)) {
            return;
        }
        String slotKey = key(slot);
        String current = preferences.getString(slotKey, null);
        Map<String, String> apps = new LinkedHashMap<>();
        if (all != null) {
            for (AppCatalog.Entry entry : all) {
                apps.putIfAbsent(entry.component.flattenToString(), entry.label);
            }
        }

        AlertDialog.Builder chooser = new AlertDialog.Builder(activity)
                .setTitle("Dock · " + DEFAULT_NAMES[slot])
                .setNegativeButton("Cancelar", null);
        if (current != null) {
            chooser.setNeutralButton("Restaurar padrão", (dialog, which) -> {
                preferences.edit().remove(slotKey).apply();
                changed.run();
            });
        }
        if (apps.isEmpty()) {
            chooser.setMessage("Nenhum app disponível no momento.");
        } else {
            List<String> components = new ArrayList<>(apps.keySet());
            String[] labels = apps.values().toArray(new String[0]);
            chooser.setSingleChoiceItems(labels, components.indexOf(current), (dialog, which) -> {
                String selected = components.get(which);
                if (!selected.equals(current)) {
                    preferences.edit().putString(slotKey, selected).apply();
                    changed.run();
                }
                dialog.dismiss();
            });
        }
        chooser.show();
    }

    private static boolean validSlot(int slot) {
        return slot >= 0 && slot < DEFAULT_NAMES.length;
    }

    private static String key(int slot) {
        return "dockShortcut" + slot;
    }
}
