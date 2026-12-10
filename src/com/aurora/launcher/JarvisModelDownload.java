package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.os.StatFs;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/** Model download controls for the Cérebro dialog; Android owns the background transfer. */
final class JarvisModelDownload extends LinearLayout {
    private final JarvisQwenModel model;
    private final String LABEL;
    private final String ID;
    private final String CHECKED_ID;
    private final String CHECK_RESULT;
    private static final int VERIFIED = 1, INVALID = 2, CHECK_ERROR = 3;
    private static final long NONE = -1;
    private static final java.util.Set<Long> checkingIds = new java.util.HashSet<>();

    private final Activity host;
    private final DownloadManager downloads;
    private final SharedPreferences prefs;
    private final Button download, cancel;
    private final TextView status;
    private final ProgressBar progress;
    private final CheckBox mobile;
    private long errorUntil;
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (isShown() && SystemClock.uptimeMillis() >= errorUntil) refresh();
            postDelayed(this, 1500);
        }
    };

    JarvisModelDownload(Activity host, JarvisQwenModel model) {
        super(host);
        this.host = host;
        this.model = model;
        LABEL = "Baixar modelo " + model.name() + " Instruct (Q4_K_M)";
        ID = model.idKey(); CHECKED_ID = model.checkedKey(); CHECK_RESULT = model.resultKey();
        Context application = host.getApplicationContext();
        downloads = application.getSystemService(DownloadManager.class);
        prefs = application.getSharedPreferences("jarvis_models", Context.MODE_PRIVATE);
        setOrientation(VERTICAL);
        setPadding(0, dp(12), 0, dp(8));
        setBackground(Glass.surface(host, 18, 0xff344657, 75));
        TextView title = new TextView(host);
        title.setText("Modelo local • " + model.sizeLabel());
        title.setTextColor(AuraPalette.INK);
        title.setTextSize(15);
        title.setPadding(dp(12), 0, dp(12), dp(4));
        addView(title);
        download = new Button(host);
        download.setText(LABEL);
        download.setAllCaps(false);
        download.setMinHeight(dp(52));
        download.setOnClickListener(v -> begin());
        addView(download, new LayoutParams(-1, -2));
        mobile = new CheckBox(host);
        mobile.setText("Permitir download com dados móveis");
        mobile.setTextColor(AuraPalette.INK);
        mobile.setChecked(false);
        addView(mobile);
        status = new TextView(host);
        status.setTextSize(13);
        status.setTextColor(AuraPalette.MUTED);
        status.setPadding(dp(12), dp(4), dp(12), dp(4));
        addView(status);
        progress = new ProgressBar(host, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(AuraPalette.ACCENT));
        LayoutParams barSize = new LayoutParams(-1, dp(10));
        barSize.setMargins(dp(12), dp(4), dp(12), dp(4));
        addView(progress, barSize);
        cancel = new Button(host);
        cancel.setAllCaps(false);
        addView(cancel, new LayoutParams(-1, -2));
        refresh();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(poll);
        post(poll);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(poll);
        super.onDetachedFromWindow();
    }

    void refresh() {
        download.setText(LABEL);
        download.setOnClickListener(v -> begin());
        download.setEnabled(true);
        cancel.setVisibility(GONE);
        progress.setVisibility(GONE);
        progress.setIndeterminate(false);
        mobile.setVisibility(VISIBLE);
        if (downloads == null) {
            mobile.setVisibility(GONE);
            status.setText("O navegador baixará o arquivo oficial. Acompanhe pela lista de downloads.");
            return;
        }
        long id = prefs.getLong(ID, NONE);
        if (id == NONE) {
            status.setText("Modelo salvo no armazenamento do Jarvis. Por padrão, aguarda uma rede sem cobrança por dados.");
            return;
        }
        try (Cursor result = downloads.query(new DownloadManager.Query().setFilterById(id))) {
            if (result == null) {
                download.setEnabled(false);
                status.setText("Gerenciador de downloads temporariamente indisponível.");
                return;
            }
            if (!result.moveToFirst()) {
                prefs.edit().remove(ID).apply();
                status.setText("Nenhum download ativo. Você pode baixar o modelo novamente.");
                return;
            }
            int state = result.getInt(result.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            int reason = result.getInt(result.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
            if (state == DownloadManager.STATUS_SUCCESSFUL) {
                completed(id);
            } else if (state == DownloadManager.STATUS_FAILED) {
                status.setText(failure(reason));
                // The provider retains failed records. Retry, retaining any unrelated existing file.
            } else {
                long bytes = Math.max(0, result.getLong(
                        result.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)));
                int percent = (int) Math.min(100, bytes * 100 / model.size);
                download.setEnabled(false);
                mobile.setVisibility(GONE);
                progress.setVisibility(VISIBLE);
                progress.setProgress(percent);
                String stage = state == DownloadManager.STATUS_RUNNING ? "Baixando" :
                        state == DownloadManager.STATUS_PAUSED ? "Pausado, aguardando conexão" : "Na fila";
                status.setText(String.format(new Locale("pt", "BR"),
                        "%s • %d%%\n%.1f de %.1f MB", stage, percent,
                        bytes / 1000000.0, model.size / 1000000.0));
                cancel.setVisibility(VISIBLE);
                cancel.setText("Cancelar download");
                cancel.setOnClickListener(v -> confirmRemoval(id, false));
            }
        } catch (RuntimeException unavailable) {
            download.setEnabled(false);
            status.setText("Não foi possível consultar o download. Tentando novamente…");
        }
    }

    private void begin() {
        errorUntil = 0;
        if (downloads == null) {
            try {
                host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(model.url)));
            } catch (RuntimeException unavailable) {
                reportError("Nenhum navegador disponível para baixar o modelo.");
            }
            return;
        }
        try {
            long previous = prefs.getLong(ID, NONE);
            if (previous != NONE) {
                try (Cursor result = downloads.query(new DownloadManager.Query().setFilterById(previous))) {
                    if (result == null) {
                        reportError("Não foi possível consultar o download anterior.");
                        return;
                    }
                    if (result.moveToFirst() && result.getInt(result.getColumnIndexOrThrow(
                            DownloadManager.COLUMN_STATUS)) != DownloadManager.STATUS_FAILED) {
                        refresh();
                        return;
                    }
                }
            }
            try {
                long free = new StatFs(Environment.getExternalStorageDirectory().getAbsolutePath()).getAvailableBytes();
                if (free < model.size + 20 * 1024 * 1024L) {
                    reportError("Espaço insuficiente. Libere espaço para " + model.sizeLabel() + " e tente novamente.");
                    return;
                }
            } catch (RuntimeException unavailable) {
                // Android's download provider independently handles available storage.
            }
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(model.url))
                    .setTitle(model.name() + " Instruct (Q4_K_M)")
                    .setDescription("Modelo local do Jarvis • " + model.sizeLabel())
                    .setMimeType("application/octet-stream")
                    .setAllowedOverMetered(mobile.isChecked())
                    .setAllowedOverRoaming(false)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(host, Environment.DIRECTORY_DOWNLOADS, model.fileName);
            long id = downloads.enqueue(request);
            prefs.edit().putLong(ID, id).remove(CHECKED_ID).remove(CHECK_RESULT).apply();
            refresh();
        } catch (RuntimeException failure) {
            reportError("Não foi possível iniciar o download. Confira a conexão e os Downloads do Android.");
        }
    }

    private void completed(long id) {
        download.setEnabled(false);
        mobile.setVisibility(GONE);
        progress.setVisibility(VISIBLE);
        progress.setProgress(100);
        int result = prefs.getLong(CHECKED_ID, NONE) == id ? prefs.getInt(CHECK_RESULT, 0) : 0;
        if (result == VERIFIED) {
            // A verified file can be moved or deleted outside the launcher.
            try (ParcelFileDescriptor file = downloads.openDownloadedFile(id)) {
                if (file.getStatSize() >= 0 && file.getStatSize() != model.size) {
                    result = INVALID;
                }
            } catch (IOException | RuntimeException unavailable) {
                result = CHECK_ERROR;
            }
            if (result != VERIFIED) prefs.edit().putInt(CHECK_RESULT, result).apply();
        }
        if (result == VERIFIED) {
            download.setText("Modelo baixado: " + model.name());
            status.setText("Arquivo íntegro (SHA-256)\n" + model.fileName
                    + "\nSelecione Ativar e envie uma pergunta. O motor será iniciado automaticamente.");
        } else if (result == INVALID || result == CHECK_ERROR) {
            status.setText(result == INVALID ? "O arquivo não confere com o modelo oficial." :
                    "Não foi possível ler o arquivo para verificar sua integridade.");
            download.setEnabled(true);
            download.setText("Verificar arquivo novamente");
            download.setOnClickListener(v -> {
                prefs.edit().remove(CHECKED_ID).remove(CHECK_RESULT).apply();
                refresh();
            });
            cancel.setVisibility(VISIBLE);
            cancel.setText("Excluir download");
            cancel.setOnClickListener(v -> confirmRemoval(id, true));
        } else {
            progress.setIndeterminate(true);
            download.setText("Verificando modelo…");
            status.setText("Download concluído. Conferindo a integridade de " + model.sizeLabel() + "…");
            verifyInBackground(downloads, prefs, id);
        }
    }

    private void verifyInBackground(DownloadManager downloads, SharedPreferences prefs, long id) {
        synchronized (JarvisModelDownload.class) {
            if (!checkingIds.add(id)) return;
        }
        new Thread(() -> {
            int outcome = CHECK_ERROR;
            try (InputStream stream = new ParcelFileDescriptor.AutoCloseInputStream(downloads.openDownloadedFile(id))) {
                outcome = JarvisQwenModel.matches(stream, model.size, model.sha) ? VERIFIED : INVALID;
            } catch (IOException | RuntimeException unavailable) {
                // Preserve the file and let the user retry the integrity check.
            } finally {
                synchronized (JarvisModelDownload.class) {
                    if (prefs.getLong(ID, NONE) == id) {
                        prefs.edit().putLong(CHECKED_ID, id).putInt(CHECK_RESULT, outcome).apply();
                    }
                    checkingIds.remove(id);
                }
            }
        }, "jarvis-qwen-verify").start();
    }

    private void confirmRemoval(long id, boolean completedFile) {
        new AlertDialog.Builder(host)
                .setTitle(completedFile ? "Excluir download do modelo?" : "Cancelar download do modelo?")
                .setMessage(completedFile ? "O arquivo baixado será excluído." : "A parte já baixada será descartada.")
                .setNegativeButton("Voltar", null)
                .setPositiveButton(completedFile ? "Excluir" : "Cancelar download", (dialog, which) -> {
                    if (prefs.getLong(ID, NONE) != id) return;
                    try (Cursor cursor = downloads.query(new DownloadManager.Query().setFilterById(id))) {
                        if (cursor == null) return;
                        if (cursor.moveToFirst()) {
                            int state = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                            if (state == DownloadManager.STATUS_SUCCESSFUL && (!completedFile ||
                                    prefs.getLong(CHECKED_ID, NONE) != id ||
                                    prefs.getInt(CHECK_RESULT, 0) == VERIFIED)) {
                                refresh();
                                return;
                            }
                            downloads.remove(id);
                        }
                        prefs.edit().remove(ID).remove(CHECKED_ID).remove(CHECK_RESULT).apply();
                        refresh();
                    } catch (RuntimeException unavailable) {
                        reportError("Não foi possível cancelar o download.");
                    }
                }).show();
    }

    private String failure(int reason) {
        if (reason == DownloadManager.ERROR_INSUFFICIENT_SPACE) return "Espaço insuficiente. Libere espaço e tente novamente.";
        if (reason == DownloadManager.ERROR_FILE_ALREADY_EXISTS)
            return "Já existe um modelo no armazenamento do Jarvis. Confira o download anterior.";
        if (reason == DownloadManager.ERROR_DEVICE_NOT_FOUND) return "Armazenamento indisponível. Confira e tente novamente.";
        return "Falha no download (" + reason + "). Verifique a conexão e toque para tentar novamente.";
    }

    private void reportError(String message) {
        errorUntil = SystemClock.uptimeMillis() + 10000;
        status.setText(message);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
